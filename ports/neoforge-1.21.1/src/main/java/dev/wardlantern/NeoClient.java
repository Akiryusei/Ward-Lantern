package dev.wardlantern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.Files;
import java.util.*;

import static dev.wardlantern.WardLantern.*;

/** Version-specific immediate-mode world/HUD adapter for Minecraft 1.21.1. */
public final class NeoClient {
    private static final String CAT="key.categories.gameplay";
    static final KeyMapping TOGGLE=new KeyMapping("key.wardlantern.toggle",InputConstants.KEY_G,CAT);
    static final KeyMapping DISPLAY=new KeyMapping("key.wardlantern.display",InputConstants.KEY_H,CAT);
    static final KeyMapping CONFIG=new KeyMapping("key.wardlantern.config",InputConstants.KEY_K,CAT);
    enum Mode { ADAPTIVE, FULL, OUTLINE, DOTS, OFF }
    private static Mode mode=Mode.ADAPTIVE;
    private static boolean ground=true;
    static final FunEffects fun=new FunEffects();
    static boolean inkEnabled(){return mode!=Mode.OFF&&fun.on(FunEffects.Option.FRAMES);}
    private static Policy policy;
    private static long sequence;
    private static int tick;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private record Source(int entity,Vec3 fixed){}
    private static final class Shell {
        View view; int seen,born,close=-1; final GroundOutline outline=new GroundOutline();
        Shell(View v){view=v;seen=born=tick;}
    }
    private static final Map<Source,Shell> shells=new HashMap<>();
    static void receivePolicy(Policy p){
        if(policy==null||policy.session()!=p.session())sequence=0;
        policy=p;
    }
    static void receive(View v){
        Source key=new Source(v.entity(),v.entity()==0?v.origin():Vec3.ZERO);
        if(v.cue()<0||v.cue()>=Cue.values().length||v.radius()<1||v.radius()>5)return;
        Cue cue=Cue.values()[v.cue()];
        if((cue==Cue.HIT||cue==Cue.BREAK)&&inkEnabled()&&v.protectedViewer()&&Minecraft.getInstance().screen==null){
            Vec3 point=v.origin().add(new Zone(v.cube()?Zone.Shape.CUBE:Zone.Shape.DOME,v.origin(),v.radius()).surface(v.normal()));
            long now=System.nanoTime();
            if(InkImpact.inView(point)&&fun.frame(now,true,true,cue==Cue.BREAK))InkImpact.mark(point,Minecraft.getInstance().level,now);
        }
        if(cue==Cue.REMOVE){shells.remove(key);return;}
        Shell shell=shells.get(key);
        if(cue==Cue.BREAK||cue==Cue.CLOSE||cue==Cue.EMPTY){
            if(shell!=null){shell.view=v;shell.close=tick;shell.seen=tick;}return;
        }
        if(shell==null||cue==Cue.OPEN||shell.close>=0){shell=new Shell(v);shells.put(key,shell);}
        shell.view=v;shell.seen=tick;
    }
    private static void load(){
        var props=Settings.read("client",options());
        try{mode=Mode.valueOf(props.getProperty("dome","ADAPTIVE"));}catch(IllegalArgumentException ex){mode=Mode.ADAPTIVE;}
        ground=Boolean.parseBoolean(props.getProperty("groundOutline","true"));fun.load(props);
    }
    private static String options(){return "dome="+mode+"\ngroundOutline="+ground+"\n"+fun.serialize();}
    private static void save(){
        try{Files.writeString(FMLPaths.CONFIGDIR.get().resolve("wardlantern-client.properties"),options());}catch(java.io.IOException ex){}
    }
    private static RequestRules.Action action(int value){return new RequestRules.Action(policy.session(),++sequence,value);}
    private static void cycle(){mode=Mode.values()[(mode.ordinal()+1)%Mode.values().length];save();}
    @EventBusSubscriber(modid="wardlantern",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
            event.register(TOGGLE);event.register(DISPLAY);event.register(CONFIG);load();
        }
    }
    @EventBusSubscriber(modid="wardlantern",value=Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent public static void tick(ClientTickEvent.Post event){
            Minecraft mc=Minecraft.getInstance();
            if(mc.level!=world){world=mc.level;shells.clear();policy=null;sequence=0;fun.reset();InkImpact.reset();
                if(world!=null&&mc.getConnection()!=null)PacketDistributor.sendToServer(new ReadPolicy(true));
            }
            if(world==null||mc.player==null||mc.isPaused())return;
            ++tick;shells.values().removeIf(s->tick-s.seen>18||s.close>=0&&tick-s.close>=8);
            while(CONFIG.consumeClick())if(mc.screen==null)mc.setScreen(new ConfigScreen());
            while(TOGGLE.consumeClick())if(policy!=null)PacketDistributor.sendToServer(new Toggle(action(mc.player.getInventory().selected)));
            while(DISPLAY.consumeClick()){cycle();mc.player.displayClientMessage(Component.translatable("wardlantern.mode."+mode.name()),true);}
        }
        @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
            Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
            GuiGraphics g=event.getGuiGraphics();
            Shell carried=shells.get(new Source(mc.player.getId(),Vec3.ZERO));
            if(carried!=null&&carried.close<0){
                View v=carried.view;int x=g.guiWidth()/2-32,y=g.guiHeight()-53;
                g.fill(x-1,y-1,x+65,y+5,0xa0000000);
                g.fill(x,y,x+64,y+4,0xff43334c);
                g.fill(x,y,x+(int)(64f*Math.max(0,v.integrity())/Math.max(1,v.strength())),y+4,0xffb49aff);
                if(mc.player.getMainHandItem().is(CREATIVE)||mc.player.getOffhandItem().is(CREATIVE))
                    g.drawCenteredString(mc.font,"∞",g.guiWidth()/2,y-9,0xffb49aff);
            }
            if(mc.hitResult instanceof BlockHitResult hit&&mc.level.getBlockEntity(hit.getBlockPos()) instanceof Stand stand){
                int y=g.guiHeight()/2+12;
                g.drawCenteredString(mc.font,"Fuel "+(stand.creativeOnly()?"∞":Math.max(0,stand.syncedFuel))+"    Integrity "+(stand.creativeOnly()?"∞":Math.max(0,stand.syncedIntegrity)),g.guiWidth()/2,y,0xffd5bdff);
            }
        }
        @SubscribeEvent public static void render(RenderLevelStageEvent event){
            if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||world==null)return;
            Minecraft mc=Minecraft.getInstance();
            Vec3 camera=event.getCamera().getPosition();
            PoseStack poses=event.getPoseStack();
            if(poses==null)return;
            var buffers=mc.renderBuffers().bufferSource();var v= buffers.getBuffer(RenderType.lines());
            float pt=event.getPartialTick().getGameTimeDeltaPartialTick(false);
            for(var entry:shells.entrySet()){
                Shell shell=entry.getValue();View data=shell.view;
                Vec3 origin=entry.getKey().fixed();
                if(data.entity()!=0){var entity=world.getEntity(data.entity());if(entity==null)continue;origin=center(entity.getPosition(pt));}
                if(origin.distanceToSqr(camera)>64*64)continue;
                int radius=data.radius();
                float fade=shell.close>=0?Math.clamp(1f-(tick-shell.close+pt)/8f,0f,1f):Math.clamp((tick-shell.born+pt)/6f,.2f,1f);
                var shape=data.cube()?Zone.Shape.CUBE:Zone.Shape.DOME;
                Zone zone=new Zone(shape,origin,radius);
                Vec3 off=origin.subtract(camera);
                int alpha=(int)(fade*(mode==Mode.FULL?170:105));
                if(mode!=Mode.OFF){
                    if(shape==Zone.Shape.CUBE) cube(v,poses,off,radius*fade,alpha);
                    else round(v,poses,off,radius*fade,alpha);
                    int stage=Fractures.stage(data.integrity(),data.strength());
                    for(var e:Fractures.mesh(shape))if(e.stage()<=stage)line(v,poses,off.add(e.a().scale(radius)),off.add(e.b().scale(radius)),217,184,255,(int)(fade*165));
                }
                if(ground&&shell.close<0)for(var edge:shell.outline.sample(world,zone,tick))
                    line(v,poses,off.add(edge.a()),off.add(edge.b()),116,224,255,190);
            }
            buffers.endBatch(RenderType.lines());
        }
    }
    private static void line(VertexConsumer out,PoseStack poses,Vec3 a,Vec3 b,int red,int green,int blue,int alpha){
        Vec3 n=b.subtract(a).normalize();
        if(n.lengthSqr()<1e-8||alpha<1)return;
        var pose=poses.last();
        out.addVertex(pose.pose(),(float)a.x,(float)a.y,(float)a.z).setColor(red,green,blue,alpha).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
        out.addVertex(pose.pose(),(float)b.x,(float)b.y,(float)b.z).setColor(red,green,blue,alpha).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
    private static void ring(VertexConsumer v,PoseStack p,Vec3 c,double rr,double y,int alpha,boolean dotted){
        var prev=c.add(rr,y,0);
        for(int i=1;i<=48;i++){double a=i*Math.TAU/48;Vec3 next=c.add(rr*Math.cos(a),y,rr*Math.sin(a));
            if(!dotted||i%4==0)line(v,p,prev,next,176,145,250,alpha);prev=next;}
    }
    private static void round(VertexConsumer v,PoseStack p,Vec3 c,double r,int alpha){
        boolean dotted=mode==Mode.DOTS;
        ring(v,p,c,r,0,alpha,dotted);
        int rings=mode==Mode.FULL?5:mode==Mode.OUTLINE?1:2;
        for(int i=1;i<=rings;i++){double a=i*Math.PI/(2*(rings+1));ring(v,p,c,Math.cos(a)*r,Math.sin(a)*r,alpha,dotted);}
        for(int axis=0;axis<(mode==Mode.FULL?8:4);axis++){double yaw=axis*Math.TAU/(mode==Mode.FULL?8:4);
            var prior=c.add(r*Math.cos(yaw),0,r*Math.sin(yaw));
            for(int j=1;j<=16;j++){double a=j*Math.PI/32,rr=r*Math.cos(a);Vec3 next=c.add(rr*Math.cos(yaw),r*Math.sin(a),rr*Math.sin(yaw));
                if(!dotted||j%3==0)line(v,p,prior,next,176,145,250,alpha);prior=next;}
        }
    }
    private static void cube(VertexConsumer v,PoseStack p,Vec3 c,double r,int alpha){
        for(int a=-1;a<=1;a+=2)for(int b=-1;b<=1;b+=2){
            line(v,p,c.add(a*r,-r,b*r),c.add(a*r,r,b*r),176,145,250,alpha);
            line(v,p,c.add(-r,a*r,b*r),c.add(r,a*r,b*r),176,145,250,alpha);
            line(v,p,c.add(a*r,b*r,-r),c.add(a*r,b*r,r),176,145,250,alpha);
        }
    }
    static final class ConfigScreen extends Screen{
        ConfigScreen(){super(Component.literal("Ward Lantern"));}
        protected void init(){
            int x=width/2-110,y=height/2-75;
            var display=Button.builder(Component.literal("Ward Display · "+mode),b->{cycle();b.setMessage(Component.literal("Ward Display · "+mode));}).bounds(x,y,220,20).build();
            display.setTooltip(Tooltip.create(Component.literal("Change local field lines. Default Adaptive; no effect on protection.")));addRenderableWidget(display);
            var outline=Button.builder(Component.literal("Ground Outline · "+ground),b->{ground=!ground;save();b.setMessage(Component.literal("Ground Outline · "+ground));}).bounds(x,y+24,220,20).build();
            outline.setTooltip(Tooltip.create(Component.literal("Show the actual ground boundary independently of field lines.")));addRenderableWidget(outline);
            if(policy!=null){
                var shape=Button.builder(Component.literal("Shape · "+(policy.cube()?"Cube":"Dome")),b->{PacketDistributor.sendToServer(new SetShape(action(policy.cube()?0:1)));Minecraft.getInstance().setScreen(new ConfigScreen());}).bounds(x,y+48,220,20).build();
                shape.active=policy.editable();shape.setTooltip(Tooltip.create(Component.literal("Authoritative server shape; editable by local world owner only.")));addRenderableWidget(shape);
                var recharge=Button.builder(Component.literal("Recharge · "+(policy.auto()?"Auto":"Manual")),b->{PacketDistributor.sendToServer(new SetRecharge(action(policy.auto()?0:1)));Minecraft.getInstance().setScreen(new ConfigScreen());}).bounds(x,y+72,220,20).build();
                recharge.active=policy.editable();recharge.setTooltip(Tooltip.create(Component.literal("AUTO refills depleted lamps. MANUAL requires an amethyst shard click.")));addRenderableWidget(recharge);
            }
            var ink=Button.builder(Component.literal("Impact Frames · "+fun.frames()),b->{fun.toggle(FunEffects.Option.FRAMES);save();b.setMessage(Component.literal("Impact Frames · "+fun.frames()));}).bounds(x,y+96,220,20).build();
            ink.setTooltip(Tooltip.create(Component.literal("Draw the actual visible scene on hits and breaches, breaches only, or never. Off by default.")));addRenderableWidget(ink);
            addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(x,y+120,220,20).build());
        }
        public void render(GuiGraphics g,int mx,int my,float partial){renderBackground(g,mx,my,partial);super.render(g,mx,my,partial);g.drawCenteredString(font,title,width/2,height/2-97,0xffffff);}
        public boolean isPauseScreen(){return false;}
    }
}
