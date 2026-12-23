package dev.wardlantern;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static dev.wardlantern.WardLantern.*;
import static dev.wardlantern.FunEffects.Option.*;
import static dev.wardlantern.WardScreen.label;

public final class WardClient  {
    private static final ThreadLocal<Boolean> PASSIVE_SYNC = ThreadLocal.withInitial(()->false);

    public static void passiveSlotSync(Runnable action) {
        boolean old=PASSIVE_SYNC.get();PASSIVE_SYNC.set(true);try{action.run();}finally{PASSIVE_SYNC.set(old);}
    }

    public static boolean isPassiveSlotSync() { return PASSIVE_SYNC.get(); }

    static WardClient instance;
    static Policy policy;
    private static long sequence;
    static RequestRules.Action action(int value) {
        return new RequestRules.Action(policy.session(), ++sequence, value);
    }
    private int brokenUntil;
    private record HandModel(net.minecraft.world.entity.LivingEntity owner, HumanoidArm arm) {}
    private static final ThreadLocal<HandModel> renderHand = new ThreadLocal<>();
    public static void beginHand(net.minecraft.world.entity.LivingEntity owner, HumanoidArm arm) { renderHand.set(new HandModel(owner,arm)); }
    public static void endHand() { renderHand.remove(); }
    private enum HudMode { AUTO, ALWAYS, OFF }
    private HudMode hudMode=HudMode.AUTO;
    private record Reading(net.minecraft.world.item.Item item,int fuel,int integrity,int maximum) {}
    private record Notice(Vec3 origin,int remaining,int maximum,boolean broken,int at) {}
    private Notice notice;
    private Reading mainReading,offReading;
    private int selectedReading=-1;
    private final Map<BlockPos,Reading> nearbyReadings=new HashMap<>();
    private static final int NOTICE_HOLD=40, NOTICE_FADE=12;
    void switchHud(){hudMode=HudMode.values()[(hudMode.ordinal()+1)%HudMode.values().length];save();}
    Component hudLabel(){return label("hud",label("hud."+hudMode.name()));}
    private void resetHud(){notice=null;mainReading=null;offReading=null;selectedReading=-1;nearbyReadings.clear();}
    private void report(Vec3 origin,int remaining,int maximum,boolean broken){
        if(maximum<=0)return;
        var p=Minecraft.getInstance().player;
        if(p==null)return;
        if(notice!=null&&tick-notice.at()<NOTICE_HOLD+NOTICE_FADE&&origin!=null){
            if(notice.origin()==null)return;
            if(notice.origin().distanceToSqr(p.position())<origin.distanceToSqr(p.position()))return;
        }
        notice=new Notice(origin,remaining,maximum,broken,tick);
    }
    private Reading reading(ItemStack item){return item.getItem() instanceof Lamp l&&!l.creativeOnly()?new Reading(l,fuel(item),integrity(item),l.strength):null;}
    private void compare(Reading old,Reading next,Vec3 origin){
        if(old!=null&&next!=null&&old.item()==next.item()&&(next.fuel()>old.fuel()||next.integrity()>old.integrity()))
            report(origin,next.integrity(),next.maximum(),false);
    }
    private void scanReadings(Minecraft mc){
        var p=mc.player;int slot=p.getInventory().selected;
        Reading main=reading(p.getMainHandItem()),off=reading(p.getOffhandItem());
        if(selectedReading==slot)compare(mainReading,main,null);
        compare(offReading,off,null);mainReading=main;offReading=off;selectedReading=slot;
        // Scan only already-loaded neighboring chunks, every ten ticks. No block scan or chunk loading.
        if(tick%10!=0)return;
        Map<BlockPos,Reading> now=new HashMap<>();
        var cp=p.chunkPosition();
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var chunk=mc.level.getChunkSource().getChunk(cp.x+dx,cp.z+dz,net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
            if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof Stand stand && !stand.creativeOnly() && stand.syncedFuel>=0&&stand.syncedIntegrity>=0&&stand.getBlockState().getBlock().asItem() instanceof Lamp lamp){
                Vec3 origin=stand.origin();double r=lamp.radius+2;
                if(origin.distanceToSqr(p.position())>r*r)continue;
                var next=new Reading(lamp,stand.syncedFuel,stand.syncedIntegrity,lamp.strength);
                compare(nearbyReadings.get(stand.getBlockPos()),next,origin);
                now.put(stand.getBlockPos(),next);
            }
        }
        nearbyReadings.clear();nearbyReadings.putAll(now);
    }


    void cycle() {
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        save();
    }
    void switchItem() {
        volume = !volume;
        save();
    }
    void switchOutline() {
        outline = !outline;
        save();
    }
    final FunEffects fun = new FunEffects();
    void switchEffect(FunEffects.Option option) {
        fun.toggle(option);
        save();
    }
    void switchGrip() {
        grip = !grip;
        save();
    }
    Component outlineLabel() { return label("outline", WardScreen.state(outline)); }
    Component itemLabel() { return label("item", label(volume ? "model" : "sprite")); }
    Component displayLabel() { return label("mode", label("mode." + mode.name())); }

    enum Mode { ADAPTIVE, FULL, OUTLINE, DOTS, OFF }
    private final Path config = FMLPaths.CONFIGDIR.get().resolve("wardlantern-client.properties");
    private boolean outline = true;
    private Mode mode = Mode.ADAPTIVE;
    public static boolean volume;
    public static boolean grip = true;
    private static final Map<Source, Shell> shells = new HashMap<>();

    private String options() {
        return "# Ward display options are ADAPTIVE, FULL, OUTLINE, DOTS and OFF.\ndome=" + mode
                + "\ngroundOutline=" + outline
                + "\n# Use SPRITE or MODEL.\nitem=" + (volume ? "MODEL" : "SPRITE")
                + "\n# AUTO displays temporary integrity after changes. ALWAYS or OFF.\nintegrityHud="+hudMode+"\n# Disable if another first-person renderer supplies hands.\ngrip=" + grip + "\n" + fun.serialize();
    }

    private void save() {
        try { Files.writeString(config, options()); }
        catch (IOException e) {
            System.getLogger("wardlantern").log(System.Logger.Level.WARNING, "Could not save display settings", e);
        }
    }

    // FirstPersonHandsAndItems can still render the previous stack between a slot
    // packet and its next tick. Resolve that hand by owner and side. Inventory
    // icons and optional dynamic lights still require the actual equipped stack.
    static boolean handLit(net.minecraft.world.entity.LivingEntity owner, HumanoidArm arm, ItemStack model) {
        if (owner == null) return false;
        Shell field = shells.get(new Source(owner.getId(), Vec3.ZERO));
        if (field == null || field.closing >= 0 || field.belt || field.arm != arm) return false;
        var held = arm == owner.getMainArm() ? owner.getMainHandItem() : owner.getOffhandItem();
        return held.is(model.getItem());
    }

    public static boolean lit(ItemStack item) {
        var world = Minecraft.getInstance().level;
        if (world == null || item.isEmpty()) return false;
        HandModel hand=renderHand.get();
        if(hand!=null)return handLit(hand.owner(),hand.arm(),item);
        for (var entry : shells.entrySet()) {
            var field = entry.getValue();
            if (field.closing >= 0 || entry.getKey().entity == 0) continue;
            if (world.getEntity(entry.getKey().entity) instanceof net.minecraft.world.entity.player.Player p &&
                    item == (field.arm == p.getMainArm() ? p.getMainHandItem() : p.getOffhandItem())) return true;
        }
        return false;
    }

    private static int alpha(int argb,float fade){return ((int)((argb>>>24)*fade)<<24)|(argb&0xffffff);}
    private void carriedMeter(GuiGraphics gui) {
        var p = Minecraft.getInstance().player;
        if (p == null || hudMode==HudMode.OFF) return;
        var field = shells.get(new Source(p.getId(), Vec3.ZERO));
        boolean broken=false;
        int total=0,count=0;float fade=1;
        if(hudMode==HudMode.ALWAYS&&field!=null&&field.closing<0){total=field.maximum;count=field.remaining;}
        else if(notice!=null){int age=tick-notice.at();if(age>=NOTICE_HOLD+NOTICE_FADE)return;
            if(notice.origin()!=null&&p.position().distanceToSqr(notice.origin())>49)return;
            total=notice.maximum();count=notice.remaining();broken=notice.broken();fade=age<=NOTICE_HOLD?1:(NOTICE_HOLD+NOTICE_FADE-age)/(float)NOTICE_FADE;
        }
        if(total<=0)return;
        int x = gui.guiWidth() / 2 - 40;
        int y = gui.guiHeight() - 80;
        int color = count * 3 <= total ? 0xffff8c81 : 0xffc2a0ff;
        gui.fill(x - 2, y - 2, x + 82, y + 6, alpha(broken ? 0xff7c252e : 0xe3191424,fade));
        for (int i = 0; i < total; i++) {
            int left = x + i * 82 / total;
            int right = x + (i + 1) * 82 / total - (total > 16 ? 1 : 2);
            gui.fill(left, y, right, y + 4, alpha(i < count ? color : 0xff49394e,fade));
            if (i < count) gui.fill(left, y, right, y + 1, alpha(0xfff2eaff,fade));
        }
        if (broken) for (int i = -4; i <= 4; i++) {
            gui.fill(x + 40 + i, y + 1 + i, x + 42 + i, y + 3 + i, alpha(0xffffae97,fade));
            gui.fill(x + 40 + i, y + 1 - i, x + 42 + i, y + 3 - i, alpha(0xffffae97,fade));
        }
    }

    private void inspect(GuiGraphics gui) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.screen != null) return;
        carriedMeter(gui);
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != BlockHitResult.Type.BLOCK ||
                !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof Stand stand) ||
                stand.syncedFuel < 0 || stand.syncedIntegrity < 0) return;
        var lamp = (Lamp)stand.getBlockState().getBlock().asItem();
        int x = gui.guiWidth() / 2 - 76;
        int y = 8;
        gui.fill(x, y, x + 152, y + 39, 0xd6151121);
        gui.fill(x, y, x + 2, y + 39, 0xffcbb1ff);
        gui.drawString(mc.font, lamp.getBlock().getName(), x + 7, y + 4, 0xfff1deff);
        if (stand.creativeOnly()) {
            gui.drawString(mc.font,Component.literal("Fuel ∞    Integrity ∞"), x+7,y+19,0xffa4fbfd); return;
        }
        meter(gui, "Fuel", x + 7, y + 15, stand.syncedFuel, CAPACITY, 0xffebb458);
        meter(gui, "Ward Integrity", x + 7, y + 26, stand.syncedIntegrity, lamp.strength, 0xffba90ff);
    }

    private void meter(GuiGraphics gui, String label, int x, int y, int value, int max, int tint) {
        gui.drawString(Minecraft.getInstance().font, label, x, y, 0xffffffff);
        x += 78;
        gui.fill(x, y + 1, x + 60, y + 7, 0xff413949);
        if (value > 0) gui.fill(x, y + 1, x + Math.max(1, Math.round(60f * value / max)), y + 7, tint);
    }

    private static final int TRACE = 8, RISE = 9, CLOSE = 11, FLASH = 11;
    private int tick;
    private record Source(int entity, Vec3 origin) {}
    private net.minecraft.client.multiplayer.ClientLevel lastLevel;
    private record Wave(Vec3 normal, int start, boolean heavy) {}
    private static final class Shell {
        final int radius, start;
        Zone.Shape shape;
        final GroundOutline ground = new GroundOutline();
        boolean low, belt, stylized;
        int remaining, maximum;
        int damage;
        final float[] depth = new float[3];
        int changed;
        float layer(int index, float time) {
            float goal = damage > index ? 1 : 0;
            return depth[index] + (goal-depth[index])*ease((time-changed)/7);
        }
        void updateDamage(int next, int tick) {
            if (next == damage) return;
            for (int i=0; i<3; i++) depth[i] = layer(i, tick);
            damage = next;
            changed = tick;
        }
        Cue end;
        Vec3 stopped;
        int seen, closing = -1, refill = -FLASH;
        HumanoidArm arm;
        final List<Wave> waves = new ArrayList<>();
        Shell(int r, int t) { radius = r; start = t; }
    }

    private static final KeyMapping configure = new KeyMapping("key.wardlantern.settings", org.lwjgl.glfw.GLFW.GLFW_KEY_K, "key.categories.gameplay");
    private static final KeyMapping toggle = new KeyMapping("key.wardlantern.toggle", org.lwjgl.glfw.GLFW.GLFW_KEY_G, "key.categories.gameplay");
    private static final KeyMapping model = new KeyMapping("key.wardlantern.model", org.lwjgl.glfw.GLFW.GLFW_KEY_V, "key.categories.gameplay");
    private static final KeyMapping display = new KeyMapping("key.wardlantern.display", org.lwjgl.glfw.GLFW.GLFW_KEY_H, "key.categories.gameplay");
    static void init(IEventBus mod,IEventBus game){
        instance=new WardClient();
        var props=Settings.read("client",instance.options());
        instance.fun.load(props);
        try{instance.hudMode=HudMode.valueOf(props.getProperty("integrityHud","AUTO").strip());}catch(IllegalArgumentException ignored){instance.hudMode=HudMode.AUTO;}
        try{instance.mode=Mode.valueOf(props.getProperty("dome","ADAPTIVE").strip());}catch(IllegalArgumentException ignored){instance.mode=Mode.ADAPTIVE;}
        instance.outline=Boolean.parseBoolean(props.getProperty("groundOutline","true").strip());
        grip=Boolean.parseBoolean(props.getProperty("grip","true").strip());
        volume=props.getProperty("item","SPRITE").strip().equals("MODEL");
        mod.addListener(instance::registerKeys);
        mod.addListener(instance::setup);
        game.addListener(instance::tick);
        game.addListener(instance::submit);
        game.addListener(instance::hud);
        game.addListener(instance::beforeHud);
        mod.addListener(instance::reload);
        game.addListener(instance::leave);
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                ()->new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc,parent)->new WardScreen(parent)));
    }
    private void registerKeys(RegisterKeyMappingsEvent e){e.register(configure);e.register(toggle);e.register(model);e.register(display);}
    private void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            for(Lamp lamp:List.of(BASE,GOLD,DIAMOND,NETHERITE,CREATIVE)){
                ItemProperties.register(lamp,id("volume"),(s,l,e,seed)->volume?1:0);
                ItemProperties.register(lamp,id("lit"),(s,l,e,seed)->lit(s)?1:0);
            }
        });
    }
    static void receivePolicy(Policy v){
        if(policy==null||policy.session()!=v.session())sequence=0;
        policy=v;
        for(var shell:shells.values())shell.shape=v.cube()?Zone.Shape.CUBE:Zone.Shape.DOME;
        if(Minecraft.getInstance().screen instanceof WardScreen screen)screen.updatePolicy();
    }
    static void receive(View v){if(instance!=null&&v.cue()>=0&&v.cue()<Cue.values().length)instance.receiveView(v);}
    private void leave(ClientPlayerNetworkEvent.LoggingOut e){shells.clear();policy=null;brokenUntil=0;resetHud();InkImpact.reset();}
    private void tick(TickEvent.ClientTickEvent e){
        Minecraft mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END||mc.level==null||mc.player==null||mc.isPaused())return;
        if(lastLevel!=mc.level){shells.clear();fun.reset();resetHud();lastLevel=mc.level;}
        tick++;
        scanReadings(mc);
        shells.values().removeIf(s->tick-s.seen>16||s.closing>=0&&tick-s.closing>=CLOSE);
        shells.values().forEach(s->s.waves.removeIf(w->tick-w.start>=13));
        while(configure.consumeClick())if(mc.screen==null)mc.setScreen(new WardScreen(null));
        while(toggle.consumeClick())if(policy!=null)request(0,action(mc.player.getInventory().selected));
        while(model.consumeClick()){switchItem();mc.player.displayClientMessage(Component.literal(volume?"Ward Lantern · 3D":"Ward Lantern · 2D"),true);}
        while(display.consumeClick()){cycle();mc.player.displayClientMessage(Component.translatable("wardlantern.mode."+mode.name()),true);}
    }
    private void hud(RenderGuiEvent.Post event){inspect(event.getGuiGraphics());}
    private void beforeHud(RenderGuiEvent.Pre event){InkImpact.render();}
    private void reload(RegisterClientReloadListenersEvent e){e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)manager->InkImpact.reset());}
    boolean inkEnabled() { return mode != Mode.OFF && fun.on(FunEffects.Option.FRAMES); }

    private void receiveView(View v) {
        Source key = new Source(v.entity(), v.entity()==0 ? v.origin() : Vec3.ZERO);
        Shell s = shells.get(key);
        Cue cue = Cue.values()[v.cue()];
        var player = Minecraft.getInstance().player;
        if(player!=null&&(player.getId()==v.entity()||v.entity()==0&&player.position().distanceToSqr(v.origin())<=Math.pow(v.radius()+2,2))&&
                (cue==Cue.HIT||cue==Cue.BREAK||cue==Cue.REFILL||cue==Cue.SYNC&&s!=null&&v.integrity()>s.remaining))
            report(v.entity()==0?v.origin():null,v.integrity(),v.strength(),cue==Cue.BREAK);
        if (player != null && player.getId() == v.entity()) {
            if (cue == Cue.BREAK) brokenUntil = tick + 26;
            if (cue == Cue.OPEN) brokenUntil = 0;
        }
        if (cue == Cue.REMOVE) {
            shells.remove(key);
            return;
        }
        if ((cue == Cue.HIT || cue == Cue.BREAK) && inkEnabled() && v.protectedViewer() && Minecraft.getInstance().screen==null) {
            Vec3 point = v.origin().add(new Zone(v.cube()?Zone.Shape.CUBE:Zone.Shape.DOME, v.origin(), v.radius()).surface(v.normal()));
            long now=System.nanoTime();
            if (InkImpact.inView(point) && fun.frame(now,true,true,cue==Cue.BREAK)) InkImpact.mark(point,Minecraft.getInstance().level,now);
        }
        if (cue == Cue.CLOSE || cue == Cue.BREAK || cue == Cue.EMPTY) {
            if (s != null && s.closing < 0) {
                s.arm = v.arm();
                s.closing = s.seen = tick;
                s.end = cue;
                s.stylized = cue == Cue.BREAK && fun.breach(tick, mode != Mode.OFF);
                var world = Minecraft.getInstance().level;
                if (cue == Cue.CLOSE && world != null && key.entity != 0 && world.getEntity(key.entity) != null)
                    s.stopped = center(world.getEntity(key.entity).position());
                s.waves.clear();
            }
            return;
        }
        if (s == null || s.closing >= 0 || s.radius != v.radius() || cue == Cue.OPEN) {
            s = new Shell(v.radius(), cue == Cue.OPEN ? tick : tick - 30);
            shells.put(key, s);
        }
        s.belt = v.belt();
        s.shape = v.cube() ? Zone.Shape.CUBE : Zone.Shape.DOME;
        s.arm = v.arm();
        if (cue == Cue.REFILL) s.refill = tick;
        s.remaining = v.integrity();
        s.maximum = v.strength();
        s.updateDamage(Fractures.stage(s.remaining, s.maximum), tick);
        s.low = v.integrity() * 3 <= v.strength();
        s.seen = tick;
        if (cue == Cue.HIT && s.waves.size() < 12) {
            boolean accent = fun.impact(tick, mode != Mode.OFF);
            s.waves.add(new Wave(v.normal(), tick, accent));
        }
    }

    // Resolve only the visual endpoint. The server already retired this field.
    private static Vec3 endpoint(ClientLevel world,Source key,Shell shell,Vec3 pos,float partial){
        if(key.entity==0)return Vec3.ZERO;
        var entity=world.getEntity(key.entity);
        if(entity==null)return Vec3.ZERO;
        Vec3 hand=entity.getEyePosition(partial).add(entity.getViewVector(partial).scale(.7)).add(0,-.55,0);
        return hand.subtract(pos);
    }
    private void submit(RenderLevelStageEvent event){
        // Forge 47.4.32 GameRenderer's AFTER_LEVEL event supplies the projection
        // PoseStack, not the camera-rotated view PoseStack passed to LevelRenderer.
        // AFTER_PARTICLES receives the same camera/view stack as vanilla entities;
        // it also runs before Fabulous transparency composition. Apply the camera
        // translation once and use this exact view for projected impact points.
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();var world=mc.level;
        if(world==null)return;
        InkImpact.capture(event.getCamera(),event.getPoseStack().last().pose(),event.getProjectionMatrix());
        float partial=event.getPartialTick(),time=tick+partial;
        var poses=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var out=buffers.getBuffer(RenderType.lines());
        for(var entry:shells.entrySet()){
            Source key=entry.getKey();Shell shell=entry.getValue();
            var carrier=key.entity==0?null:world.getEntity(key.entity);
            if(key.entity!=0&&carrier==null)continue;
            Vec3 pos=shell.stopped!=null?shell.stopped:carrier==null?key.origin:center(carrier.getPosition(partial));
            Vec3 relative=pos.subtract(event.getCamera().getPosition());
            if(relative.lengthSqr()>64*64)continue;
            Zone zone=new Zone(shell.shape,pos,shell.radius);
            float age=time-shell.start;
            Cue end=shell.end;
            float phase=Compat.clamp((time-shell.closing)/CLOSE,0,1);
            float fade=end==Cue.CLOSE?1-ease(phase):1;
            var ground=outline&&(end==null||end==Cue.CLOSE)&&relative.lengthSqr()<=32*32?shell.ground.sample(world,zone,tick):List.<GroundOutline.Edge>of();
            if(mode==Mode.OFF&&ground.isEmpty())continue;
            Vec3 target=end==Cue.CLOSE?endpoint(world,key,shell,pos,partial):null;
            poses.pushPose();poses.translate(relative.x,relative.y,relative.z);
            Wire wire=new Wire(poses.last(),out,zone);wire.opacity=fade;wire.trace(ground,age);
            if(mode!=Mode.OFF){
                if(end!=null){
                    wire.opacity=1;
                    if(end==Cue.CLOSE)wire.recall(phase,target);
                    else if(shell.stylized&&fun.on(BREAK))wire.shatter(phase);
                    else wire.dissolve(end,phase);
                }else {
                    wire.impacts(time,shell.low,List.copyOf(shell.waves),fun.on(HEAVY));
                    if(age>=TRACE){
                        float rise=(age-TRACE)/RISE;
                        if(rise<1)wire.ripple(rise,carrier==null?-.5:-1);
                        wire.opacity*=ease(rise*2);
                        float flash=time-shell.refill>=FLASH?0:(float)Math.sin(Math.PI*(time-shell.refill)/FLASH);
                        wire.draw(mode,age,flash);
                        float small=shell.layer(0,time);
                        if(small>0)wire.cracks(mode,small,shell.layer(1,time),shell.layer(2,time));
                    }
                }
            }
            poses.popPose();
        }
        buffers.endBatch(RenderType.lines());
    }

    private static float ease(float t) {
        float f = Compat.clamp(t, 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static final class Wire {
        final PoseStack.Pose pose;
        final VertexConsumer out;
        final Zone zone;
        final int radius;
        Wire(PoseStack.Pose pose, VertexConsumer out, Zone zone) {
            this.pose = pose;
            this.out = out;
            this.zone = zone;
            this.radius = zone.radius();
        }
        private static final double TAU = Math.PI * 2;
        private static final Vec3 UP = new Vec3(0,1,0);

        float opacity = 1;

        void trace(List<GroundOutline.Edge> edges, float age) {
            double front = age / TRACE;
            for (var edge : edges) {
                Vec3 a = edge.a(), b = edge.b();
                line(a, b, 0x749be4ff, 2f);
                // Progress follows the unclipped perimeter (+X towards +Z,
                // clockwise from above). Steps and gaps never restart the stroke.
                if (front >= 1 || front <= edge.start() || front - .22 >= edge.end()) continue;
                double length = edge.end() - edge.start();
                double lo = Math.max(0, (front - .22 - edge.start()) / length);
                double hi = Math.min(1, (front - edge.start()) / length);
                int alpha = (int)(235 * Math.min(1, (1 - front) * 14));
                line(a.lerp(b, lo), a.lerp(b, hi), alpha << 24 | 0xb9dbff, 3.8f);
            }
        }

        void ripple(float t, double base) {
            double y = base + (radius - base) * t;
            int color = (int)(232 * Math.min(1, (1 - t) * 5)) << 24 | 0x998fff;
            if (zone.shape() == Zone.Shape.DOME) latitude(y, color, 3.6f);
            else for (int i = 0; i < 4; i++)
                line(corner(i, y), corner(i + 1, y), color, 3.6f);
        }

        Vec3 corner(int i, double h) {
            return new Vec3((i & 2) == 0 ? radius : -radius, h, ((i + 1) & 2) == 0 ? -radius : radius);
        }

        // 0.4.2's 36 lilac strokes, now starting on the surface and
        // shortening as they converge on the block or the visible hand.
        void recall(float phase, Vec3 target) {
            double f = ease(phase);
            int color = (int)(255 * (1 - phase * phase)) << 24 | 0xd8bcff;
            for (int i = 0; i < 36; ++i) {
                double a = i * 2.39996;
                Vec3 n = new Vec3(Math.cos(a), (i % 11 - 3) * .084, Math.sin(a)).normalize();
                Vec3 p = zone.surface(n).lerp(target, f);
                Vec3 stroke = target.subtract(p).normalize().scale(.29).add(n.cross(UP).scale(.10));
                line(p, p.add(stroke.scale(1 - f)), color, 2.6f);
            }
        }

        // Break and exhaustion retire the continuous edge immediately.
        void dissolve(Cue end, float phase) {
            boolean broken = end == Cue.BREAK;
            boolean empty = end == Cue.EMPTY;
            double f = ease(phase);
            double distance = radius * (broken ? 1 + .34 * f : .93 - .19 * f);
            int count = broken ? 88 : 18;
            int alpha = (int)((empty ? 130 : 255) * (1 - phase));
            for (int i = 0; i < count; ++i) {
                double a = i * 2.39996;
                double y = (i % 11 - 3) * .084;
                Vec3 n = new Vec3(Math.cos(a), y, Math.sin(a)).normalize();
                Vec3 p = zone.surface(n).scale(distance / radius).add(0, empty ? -.6 * f : 0, 0);
                Vec3 tangent = n.cross(UP).scale(.10 * (1 - f));
                int color = (broken ? (i % 2 == 0 ? 0xffe6ff : 0xc476ff) : 0xd8bcff) | alpha << 24;
                if (broken) {
                    Vec3 tip = p.add(n.scale(.23 + .035 * (i % 7))).add(0, .13, 0);
                    line(p, tip, color, 3.8f);
                    line(tip, p.add(tangent), color, 2.3f);
                } else line(p, p.add(tangent).add(n.scale(-.08)), color, 2.6f);
            }
        }

        void draw(Mode display, float age, float flash) {
            int rgb = 0xbd92ff;
            double reveal = 1 - ease((age - TRACE - RISE + 3) / 6);
            if (display == Mode.OUTLINE || display == Mode.DOTS) {
                guides(display == Mode.DOTS, flash);
            } else if (zone.shape() == Zone.Shape.CUBE) {
                cube(display, reveal, flash, rgb);
            } else {
                int alpha = (int)Math.max(display == Mode.FULL ? 97 : 0, 205 * reveal);
                if (alpha > 0) {
                    int mesh = rgb | alpha << 24;
                    for (int j = -2; j <= 3; j++) latitude(Math.sin(j * TAU / 16) * radius, mesh, 1.8f);
                    for (int k = 0; k < 12; k++) arc(k * TAU / 12, -TAU / 4, TAU / 4, 32, mesh, 1.8f);
                }
                double seam = -.32;
                latitude(seam, rgb | 0xe0000000, 2.4f);
                if (flash > 0) latitude(seam + .32 * flash, 0xe9daff | ((int)(240 * flash) << 24), 3.2f);
                for (int k = 0; k < 24; k++) {
                    double lon = k * TAU / 24;
                    double extent = k % 3 == 0 ? .55 : .13;
                    arc(lon, Math.asin((seam - extent) / radius), Math.asin((seam + extent) / radius),
                            6, 0xc6d4adff, 2.3f);
                }
            }
        }

        void impacts(float time, boolean low, List<Wave> waves, boolean heavy) {
            for (var wave : waves) {
                double f = Compat.clamp((time - wave.start) / 13, 0, 1);
                Vec3 n = wave.normal;
                Vec3 u = n.cross(Math.abs(n.y) < 0.95 ? UP : new Vec3(1,0,0)).normalize();
                Vec3 v = n.cross(u);
                double angle = (0.18 + 1.4 * f) / radius;
                circle(n.scale(radius * Math.cos(angle)), u, v, radius * Math.sin(angle),
                        0xffe4ff | ((int)(255 * (1 - f)) << 24), 4.5f, 36);
                float age = time - wave.start;
                if (heavy && wave.heavy && age < 9) shock(n, u, v, age / 9);
                if (low) {
                    int tint = 0xff937d | ((int)((190 + 60 * Math.cos(24 * f)) * (1 - f)) << 24);
                    for (int ray = 0; ray < 7; ray++) {
                        double a = ray * TAU / 7;
                        Vec3 axis = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                        Vec3 p = zone.surface(n);
                        for (int i = 1; i < 5; i++) {
                            Vec3 q = zone.surface(n.scale(radius).add(axis.scale(.27 * i))
                                    .add(n.cross(axis).scale(i % 2 == 0 ? .07 : -.07)));
                            line(p, q, tint, 3.5f);
                            p = q;
                        }
                    }
                }
            }
        }
        // Project each point onto the same sphere or cube that received the hit.
        Vec3 radial(Vec3 n, Vec3 u, Vec3 v, double angle, double length) {
            return zone.surface(n.scale(radius).add(u.scale(Math.cos(angle)*length))
                    .add(v.scale(Math.sin(angle)*length)));
        }

        void cracks(Mode mode, float small, float branching, float fractured) {
            boolean sparse = mode == Mode.OUTLINE || mode == Mode.DOTS;
            for (var edge : Fractures.mesh(zone.shape())) {
                if (sparse && !edge.accent()) continue;
                float level = edge.stage()==1 ? small : edge.stage()==2 ? branching : fractured;
                if (level <= 0) continue;
                Vec3 from = edge.a().scale(radius);
                Vec3 to = edge.b().scale(radius);
                int alpha = (int)((sparse ? 121 : edge.branch() ? 142 : 187)*level);
                line(from, to, alpha << 24 | (edge.branch() ? 0xb980ff : 0xd4a3ff), edge.branch() ? 1.65f : 2.3f);
            }
        }

        void shock(Vec3 n, Vec3 u, Vec3 v, float phase) {
            double d = .19 + 1.48 * (1 - (1-phase)*(1-phase));
            int alpha = (int)(240 * (1-phase*phase)) << 24;
            for (int j=0; j<12; ++j) {
                double a = j * TAU/12 + phase*.16;
                Vec3 p = radial(n,u,v,a,d);
                for (int k=1; k<=4; ++k) {
                    var q = radial(n,u,v,a+k*TAU/60,d);
                    line(p,q,alpha | 0x3972bc,7);
                    line(p,q,alpha | 0x78fff3,3.8f);
                    p = q;
                }
                double r = d + .09 + .12 * (j%3);
                line(radial(n,u,v,a,r), radial(n,u,v,a+.04,r+.44*(1-phase)),alpha|0x96fff8,4);
            }
        }

        // The breach event has no hit normal. Split the whole retiring surface
        // into outlined facets, leaving the ordinary CLOSE and EMPTY paths alone.
        void shatter(float phase) {
            double t = ease(phase);
            int alpha = (int)(255 * (1-phase*phase)) << 24;
            for (int i=0; i<56; i++) {
                double a = i * 2.39996;
                Vec3 n = new Vec3(Math.cos(a), (i%11-3)*.125, Math.sin(a)).normalize();
                Vec3 p = zone.surface(n).add(n.scale(t*(.4 + (i%4)*.16))).add(0,-.55*t*t,0);
                Vec3 side = n.cross(UP).normalize();
                Vec3 axis = side.cross(n).scale(.32 + .28*t).add(side.scale(.12*Math.sin(a+4*t)))
                        .add(n.scale(.14+t*.2)).scale(1-phase*.65);
                Vec3 wing = side.scale(.16*(1-phase));
                Vec3 tip = p.add(axis);
                Vec3 left = p.add(wing), right = p.subtract(wing);
                Vec3 base = p.subtract(axis.scale(.4));
                int tint = alpha | (i%3 == 0 ? 0xffb95e : 0xff62bd);
                line(base,left,tint,4);
                line(base,right,tint,4);
                line(tip,left,alpha|0xfff1ff,3.5f);
                line(tip,right,tint,4);
                line(tip,base,alpha|0xe8a3ff,2);
            }
        }

        void guides(boolean dots, float flash) {
            int color = flash > 0 ? 0xfafff7ff : dots ? 0xf3d2afff : 0xbcbf99ff;
            if (zone.shape() == Zone.Shape.DOME) {
                if (!dots) {
                    latitude(0, color, 1.8f);
                    for (int k = 0; k < 2; k++) arc(k * TAU / 4, 0, TAU / 2, 48, color, 1.8f);
                    return;
                }
                for (int i = 0; i < 24; i++) {
                    double a = TAU * i / 24;
                    dot(new Vec3(Math.cos(a), 0, Math.sin(a)).scale(radius), color);
                }
                for (int k = 0; k < 4; k++) for (int i = 1; i < 6; i++) {
                    double a = TAU * i / 24, lon = k * TAU / 4;
                    dot(new Vec3(Math.cos(lon) * Math.cos(a), Math.sin(a),
                            Math.sin(lon) * Math.cos(a)).scale(radius), color);
                }
                dot(UP.scale(radius), color);
                return;
            }
            // Three square rings, four uprights, and a cross on each cap.
            for (int i = 0; i < 4; i++) {
                for (int h = -radius; h <= radius; h += radius)
                    guide(corner(i, h), corner(i + 1, h), dots, color);
                guide(corner(i, -radius), corner(i, radius), dots, color);
                if (i < 2) for (int h : new int[]{-radius, radius}) {
                    Vec3 p = corner(i, h).lerp(corner(i + 1, h), .5);
                    guide(p, new Vec3(-p.x, h, -p.z), dots, color);
                }
            }
        }

        void guide(Vec3 a, Vec3 b, boolean dots, int color) {
            if (!dots) line(a, b, color, 1.8f);
            else for (int i = 0; i < 4; i++) dot(a.lerp(b, i / 4.0), color);
        }

        void dot(Vec3 p, int color) {
            line(p.add(0, -.018, 0), p.add(0, .018, 0), color, 4f);
        }

        void cube(Mode display, double reveal, float flash, int rgb) {
            int alpha = (int)Math.max(display == Mode.FULL ? 97 : 0, 205 * reveal);
            for (int face = 0; face < 4; face++) {
                Vec3 a = corner(face, 0), b = corner(face + 1, 0);
                if (alpha > 0) {
                    int mesh = rgb | alpha << 24;
                    for (int i = -3; i <= 3; i++) {
                        double h = i * radius / 3.0;
                        line(a.add(0,h,0), b.add(0,h,0), mesh, 1.8f);
                        if (i == 3) continue;
                        Vec3 p = a.lerp(b, (i + 3) / 6.0);
                        line(p.add(0,-radius,0), p.add(0,radius,0), mesh, 1.8f);
                    }
                }
                double h = -.32;
                line(a.add(0,h,0), b.add(0,h,0), rgb | 0xe0000000, 2.4f);
                if (flash > 0) {
                    double y = h + .32 * flash;
                    line(a.add(0,y,0), b.add(0,y,0), 0xe9daff | ((int)(240 * flash) << 24), 3.2f);
                }
                for (int i = 0; i < 6; i++) {
                    Vec3 p = a.lerp(b, i / 6.0).add(0,h,0);
                    double d = i % 3 == 0 ? .55 : .13;
                    line(p.add(0,-d,0), p.add(0,d,0), 0xc6d4adff, 2.3f);
                }
            }
        }
        void latitude(double h, int color, float width) {
            circle(UP.scale(h), new Vec3(1,0,0), new Vec3(0,0,1),
                    zone.section(h), color, width, 80);
        }
        void arc(double lon, double start, double end, int steps, int color, float width) {
            Vec3 radial = new Vec3(Math.cos(lon), 0, Math.sin(lon));
            Vec3 prev = null;
            for (int i = 0; i <= steps; i++) {
                double a = start + (end - start) * i / steps;
                Vec3 point = radial.scale(radius * Math.cos(a)).add(0, radius * Math.sin(a), 0);
                if (prev != null) line(prev, point, color, width);
                prev = point;
            }
        }
        void circle(Vec3 center, Vec3 u, Vec3 v, double r, int color, float width, int steps) {
            Vec3 prev = center.add(u.scale(r));
            if (zone.shape() == Zone.Shape.CUBE) prev = zone.surface(prev);
            for (int i = 1; i <= steps; i++) {
                double a = TAU * i / steps;
                Vec3 point = center.add(u.scale(r * Math.cos(a))).add(v.scale(r * Math.sin(a)));
                if (zone.shape() == Zone.Shape.CUBE) point = zone.surface(point);
                line(prev, point, color, width);
                prev = point;
            }
        }
        void line(Vec3 a, Vec3 b, int color, float width) {
            if (opacity < 1) color = color & 0xffffff | (int)((color >>> 24) * opacity) << 24;
            if ((color >>> 24) == 0) return;
            Vec3 n = b.subtract(a).normalize();
            vertex(a, n, color, width);
            vertex(b, n, color, width);
        }
        void vertex(Vec3 p, Vec3 n, int color, float width) {
            out.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).color((color>>16)&255,(color>>8)&255,color&255,color>>>24).normal(pose.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
        }
    }
}
