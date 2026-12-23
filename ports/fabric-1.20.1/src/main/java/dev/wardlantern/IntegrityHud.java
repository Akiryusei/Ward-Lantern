package dev.wardlantern;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.WardLantern.*;
/** Client display only; never drives field state or request packets. */
final class IntegrityHud {
    enum Mode { AUTO, ALWAYS, OFF }
    Mode mode=Mode.AUTO;
    private record Sample(Item item,int fuel,int integrity,int maximum,boolean infinite,int count) {}
    private final Map<Object,Sample> samples=new HashMap<>();
    private int start=-1000, remaining, maximum;
    private double nearest=Double.POSITIVE_INFINITY;
    private boolean broken, infinite, always;
    void load(Properties p){try{mode=Mode.valueOf(p.getProperty("integrityHud","AUTO").strip());}catch(IllegalArgumentException ex){mode=Mode.AUTO;}}
    void clear(){samples.clear();start=-1000;always=false;}
    void always(int value,int total,boolean endless){always=true;remaining=value;maximum=total;infinite=endless;broken=false;}
    void event(int value,int total,boolean endless,boolean breach,int tick,double distance){if(total<=0 || (start==tick && distance>nearest))return;start=tick;nearest=distance;remaining=value;maximum=total;broken=breach||value<=0;infinite=endless;}
    private static Sample held(net.minecraft.world.item.ItemStack stack){return stack.getItem() instanceof Lamp l?new Sample(l,fuel(stack),integrity(stack),l.strength,creativeLamp(stack),stack.getCount()):null;}
    private boolean changed(Object key,Sample now){var old=samples.get(key);return old!=null && old.item()==now.item() && old.count()==now.count() && (old.integrity()!=now.integrity()||now.fuel()>old.fuel());}
    void sample(Player player,ClientLevel world,int tick){
        if(mode==Mode.OFF){samples.clear();return;}
        var next=new HashMap<Object,Sample>();
        Sample chosen=null;double best=Double.POSITIVE_INFINITY;
        Sample main=held(player.getMainHandItem()),off=held(player.getOffhandItem());
        if(main!=null){next.put("main",main);if(changed("main",main))chosen=main;}
        if(off!=null){next.put("off",off);if(chosen==null&&changed("off",off))chosen=off;}
        if(chosen!=null)best=-1;
        // Four to nine already loaded chunks only; never loads/generates an area for the HUD.
        int px=player.blockPosition().getX()>>4,pz=player.blockPosition().getZ()>>4;
        for(int x=px-1;x<=px+1;x++)for(int z=pz-1;z<=pz+1;z++){
            var chunk=world.getChunkSource().getChunk(x,z,ChunkStatus.FULL,false);if(chunk==null)continue;
            for(var entry:chunk.getBlockEntities().entrySet()){
                if(!(entry.getValue() instanceof Stand stand)||stand.syncedFuel<0||stand.syncedIntegrity<0||!(stand.getBlockState().getBlock().asItem() instanceof Lamp lamp))continue;
                double d=player.position().distanceToSqr(Vec3.atCenterOf(entry.getKey()));if(d>Math.pow(lamp.radius+2,2))continue;
                var sample=new Sample(lamp,stand.syncedFuel,stand.syncedIntegrity,lamp.strength,stand.creativeOnly(),1);
                next.put(entry.getKey().immutable(),sample);
                if(d<best&&changed(entry.getKey(),sample)){best=d;chosen=sample;}
            }
        }
        samples.clear();samples.putAll(next);
        if(chosen!=null)event(chosen.integrity(),chosen.maximum(),chosen.infinite(),chosen.integrity()==0,tick,best);
    }
    static float opacity(int age){return age<0||age>=52?0:age<=40?1:(52-age)/12f;}
    private static int tint(int argb,float a){return (Math.round((argb>>>24)*a)<<24)|(argb&0xffffff);}
    void render(GuiGraphics gui,int tick){
        boolean full=always;always=false;
        if(mode==Mode.OFF||maximum<=0)return;
        float a=full?1:opacity(tick-start);if(a<=0)return;
        int x=gui.guiWidth()/2-40,y=gui.guiHeight()-80;
        if(infinite){gui.drawString(Minecraft.getInstance().font,"∞",x+38,y-4,tint(0xffa4fbfd,a));return;}
        int color=remaining*3<=maximum?0xffff8c81:0xffc2a0ff;
        gui.fill(x-2,y-2,x+82,y+6,tint(broken?0xff7c252e:0xe3191424,a));
        for(int i=0;i<maximum;i++){
            int l=x+i*82/maximum,r=x+(i+1)*82/maximum-(maximum>16?1:2);
            gui.fill(l,y,r,y+4,tint(i<remaining?color:0xff49394e,a));
            if(i<remaining)gui.fill(l,y,r,y+1,tint(0xfff2eaff,a));
        }
        if(broken){for(int i=-4;i<=4;i++){
            gui.fill(x+40+i,y+1+i,x+42+i,y+3+i,tint(0xffffae97,a));
            gui.fill(x+40+i,y+1-i,x+42+i,y+3-i,tint(0xffffae97,a));
        }}
    }
}
