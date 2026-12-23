package dev.wardlantern;

import com.mojang.blaze3d.vertex.*;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.fml.loading.FMLPaths;
import net.minecraft.client.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Registry;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.platform.InputConstants;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static dev.wardlantern.WardLantern.*;
import static dev.wardlantern.FunEffects.Option.*;
import static dev.wardlantern.WardScreen.label;

@net.neoforged.fml.common.Mod(value="wardlantern", dist=net.neoforged.api.distmarker.Dist.CLIENT)
public final class WardClient {

    private static final ScopedValue<Boolean> PASSIVE_SYNC = ScopedValue.newInstance();

    public static void passiveSlotSync(Runnable action) {
        ScopedValue.where(PASSIVE_SYNC, true).run(action);
    }

    public static boolean isPassiveSlotSync() { return PASSIVE_SYNC.isBound(); }

    static WardClient instance;
    static Policy policy;
    private static long sequence;
    static RequestRules.Action action(int value) {
        return new RequestRules.Action(policy.session(), ++sequence, value);
    }
    private int brokenUntil;
    private final HudPulse hudPulse = new HudPulse();
    private HudPulse.Mode hudMode = HudPulse.Mode.AUTO;
    private View meterView;
    void cycleHud() { hudMode = HudPulse.Mode.values()[(hudMode.ordinal()+1)%HudPulse.Mode.values().length]; save(); }
    Component hudLabel() { return label("hud", label("hud."+hudMode.name())); }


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
                + "\n# Disable if another first-person renderer supplies hands.\ngrip=" + grip + "\n" + "integrityHud="+hudMode+"\n" + fun.serialize();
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
        for (var entry : shells.entrySet()) {
            var field = entry.getValue();
            if (field.closing >= 0 || entry.getKey().entity == 0) continue;
            if (world.getEntity(entry.getKey().entity) instanceof net.minecraft.world.entity.player.Player p &&
                    item == (field.belt ? p.getItemBySlot(EquipmentSlot.BODY) : field.arm == p.getMainArm() ? p.getMainHandItem() : p.getOffhandItem())) return true;
        }
        return false;
    }

    private void carriedMeter(GuiGraphicsExtractor gui) {
        var p = Minecraft.getInstance().player;
        if (p == null || hudMode == HudPulse.Mode.OFF || !p.isAlive()) return;
        var field = shells.get(new Source(p.getId(), Vec3.ZERO));
        var v = meterView;
        float alpha = hudPulse.alpha(tick);
        boolean always = hudMode == HudPulse.Mode.ALWAYS && field != null && field.closing < 0;
        if (v != null && v.entity() == 0) {
            double reach = v.radius()+2;
            if (center(p.position()).distanceToSqr(v.origin()) > reach*reach) alpha=0;
        }
        if (alpha <= 0 && !always) return;
        if (alpha > 0 && v == null) return;
        boolean timed = alpha > 0;
        if (!timed) alpha=1;
        int total = timed ? v.strength() : field.maximum;
        int count = timed ? v.integrity() : field.remaining;
        if (total < 1 || total > 64) return;
        count=Math.clamp(count,0,total);
        boolean broken=count==0;
        int x=gui.guiWidth()/2-40, y=gui.guiHeight()-80;
        boolean infinite = false;
        if (timed && v.entity()==0 && Minecraft.getInstance().level.getBlockEntity(BlockPos.containing(v.origin())) instanceof Stand stand)
            infinite=stand.creativeOnly();
        else if (p.isCreative() && (!timed || v.cue()!=Cue.METER.ordinal())) {
            boolean onBelt=timed ? v.belt() : field.belt;
            var arm=timed ? v.arm() : field.arm;
            var held=onBelt ? p.getItemBySlot(EquipmentSlot.BODY)
                    : arm==p.getMainArm() ? p.getMainHandItem() : p.getOffhandItem();
            infinite=creativeLamp(held);
        }
        if (infinite) {
            gui.text(Minecraft.getInstance().font,Component.literal("∞"),x+38,y-4,HudPulse.tint(0xffa4fbfd,alpha));
            return;
        }
        int color=count*3<=total?0xffff8c81:0xffc2a0ff;
        gui.fill(x-2,y-2,x+82,y+6,HudPulse.tint(broken?0xff7c252e:0xe3191424,alpha));
        for(int i=0;i<total;i++){
            int left=x+i*82/total, right=x+(i+1)*82/total-(total>16?1:2);
            gui.fill(left,y,right,y+4,HudPulse.tint(i<count?color:0xff49394e,alpha));
            if(i<count)gui.fill(left,y,right,y+1,HudPulse.tint(0xfff2eaff,alpha));
        }
        if (broken) for(int i=-4;i<=4;i++){
            gui.fill(x+40+i,y+1+i,x+42+i,y+3+i,HudPulse.tint(0xffffae97,alpha));
            gui.fill(x+40+i,y+1-i,x+42+i,y+3-i,HudPulse.tint(0xffffae97,alpha));
        }
    }

    private void inspect(GuiGraphicsExtractor gui) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.gui.screen() != null) return;
        carriedMeter(gui);
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != BlockHitResult.Type.BLOCK ||
                !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof Stand stand) ||
                stand.syncedFuel < 0 || stand.syncedIntegrity < 0) return;
        var lamp = (Lamp)stand.getBlockState().getBlock().asItem();
        int x = gui.guiWidth() / 2 - 76;
        int y = 8;
        gui.fill(x, y, x + 152, y + 39, 0xd6151121);
        gui.fill(x, y, x + 2, y + 39, 0xffcbb1ff);
        gui.text(mc.font, lamp.getBlock().getName(), x + 7, y + 4, 0xfff1deff);
        if (stand.creativeOnly()) {
            gui.text(mc.font,Component.literal("Fuel ∞    Integrity ∞"), x+7,y+19,0xffa4fbfd); return;
        }
        meter(gui, "Fuel", x + 7, y + 15, stand.syncedFuel, CAPACITY, 0xffebb458);
        meter(gui, "Ward Integrity", x + 7, y + 26, stand.syncedIntegrity, lamp.strength, 0xffba90ff);
    }

    private void meter(GuiGraphicsExtractor gui, String label, int x, int y, int value, int max, int tint) {
        gui.text(Minecraft.getInstance().font, label, x, y, 0xffffffff);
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

    public WardClient(IEventBus modBus, ModContainer container) {
        instance=this;
        modBus.addListener((RegisterKeyMappingsEvent event)->{
            event.register(configure); event.register(model); event.register(toggle); event.register(display);
        });
        modBus.addListener((RegisterEvent event)->{
            if(event.getRegistry()==BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE){
                Registry.register(BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE,id("volume"),LanternModel.VOLUME.type());
                Registry.register(BuiltInClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE,id("lit"),LanternModel.LIT.type());
            }
        });
        modBus.addListener((RegisterHudLayersEvent event)->event.registerAbove(VanillaHudLayers.HOTBAR,id("inspect"),this::inspect));
        modBus.addListener(this::network);
        container.registerExtensionPoint(IConfigScreenFactory.class,(IConfigScreenFactory)(c,parent)->new WardScreen(parent));
        onInitializeClient();
    }
    private final KeyMapping configure=new KeyMapping("key.wardlantern.settings",InputConstants.KEY_K,KeyMapping.Category.GAMEPLAY);
    private final KeyMapping model=new KeyMapping("key.wardlantern.model",InputConstants.KEY_V,KeyMapping.Category.GAMEPLAY);
    private final KeyMapping toggle=new KeyMapping("key.wardlantern.toggle",InputConstants.KEY_G,KeyMapping.Category.GAMEPLAY);
    private final KeyMapping display=new KeyMapping("key.wardlantern.display",InputConstants.KEY_H,KeyMapping.Category.GAMEPLAY);
    private void network(RegisterClientPayloadHandlersEvent event) {
        event.register(Policy.TYPE,(v,ctx)->{
            if(policy==null||policy.session()!=v.session()) sequence=0;
            policy=v;
            for(var shell:shells.values()) shell.shape=v.cube()?Zone.Shape.CUBE:Zone.Shape.DOME;
            if(Minecraft.getInstance().gui.screen() instanceof WardScreen screen) screen.updatePolicy();
        });
        event.register(View.TYPE,(v,ctx)->receive(v));
    }
    private void onInitializeClient() {
        var props = Settings.read("client", options());
        fun.load(props);
        hudMode = HudPulse.Mode.parse(props.getProperty("integrityHud","AUTO").strip());
        try { mode = Mode.valueOf(props.getProperty("dome", "ADAPTIVE").strip()); }
        catch (IllegalArgumentException ignored) { mode = Mode.ADAPTIVE; }
        outline = Boolean.parseBoolean(props.getProperty("groundOutline", "true").strip());
        grip = Boolean.parseBoolean(props.getProperty("grip", "true").strip());
        volume = props.getProperty("item", "SPRITE").strip().equals("MODEL");
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event)->{shells.clear();policy=null;brokenUntil=0;hudPulse.reset();meterView=null;});
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event)->{
            var mc=Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.isPaused()) return;
            if (lastLevel != mc.level) {
                shells.clear();
                fun.reset();
                hudPulse.reset();meterView=null;
                lastLevel = mc.level;
            }
            tick++;
            shells.values().removeIf(s -> tick - s.seen > 16 || s.closing >= 0 && tick - s.closing >= CLOSE);
            shells.values().forEach(s -> s.waves.removeIf(w -> tick - w.start >= 13));
            while (configure.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new WardScreen(null));
            while (toggle.consumeClick()) if (policy != null && mc.getConnection() != null && NetworkRegistry.hasChannel((net.neoforged.neoforge.common.extensions.ICommonPacketListener)mc.getConnection(),Toggle.TYPE.id()))
                ClientPacketDistributor.sendToServer(new Toggle(action(mc.player.getInventory().getSelectedSlot())));
            while (model.consumeClick()) {
                switchItem();
                mc.player.sendOverlayMessage(Component.literal(volume ? "Ward Lantern · 3D" : "Ward Lantern · 2D"));
            }
            while (display.consumeClick()) {
                cycle();
                mc.player.sendOverlayMessage(Component.translatable("wardlantern.mode." + mode.name()));
            }
        });
        NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent event)->submit(event));
    }

    boolean inkEnabled() { return mode != Mode.OFF && fun.on(FunEffects.Option.FRAMES); }

    private void receive(View v) {
        Source key = new Source(v.entity(), v.entity()==0 ? v.origin() : Vec3.ZERO);
        Shell s = shells.get(key);
        if(v.cue()<0 || v.cue()>=Cue.values().length) return;
        Cue cue = Cue.values()[v.cue()];
        var player = Minecraft.getInstance().player;
        if (player!=null) {
            double reach=v.radius()+2;
            boolean relevant=v.entity()==player.getId() || v.entity()==0 && center(player.position()).distanceToSqr(v.origin())<=reach*reach;
            boolean improved=cue==Cue.SYNC && s!=null && s.closing<0 && v.integrity()>s.remaining;
            if(relevant && (cue==Cue.HIT||cue==Cue.BREAK||cue==Cue.REFILL||cue==Cue.METER||improved)){
                meterView=v;hudPulse.show(tick);
            }
        }
        if(cue==Cue.METER) return;
        if (player != null && player.getId() == v.entity()) {
            if (cue == Cue.BREAK) brokenUntil = tick + 26;
            if (cue == Cue.OPEN) brokenUntil = 0;
        }
        if (cue == Cue.REMOVE) {
            shells.remove(key);
            return;
        }
        if ((cue == Cue.HIT || cue == Cue.BREAK) && inkEnabled() && v.protectedViewer() && Minecraft.getInstance().gui.screen()==null) {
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
    private static Vec3 endpoint(ClientLevel world, Source key, Shell shell, Vec3 origin,
                                 CameraRenderState camera, float partial) {
        if (key.entity == 0) {
            var state = world.getBlockState(BlockPos.containing(origin));
            if (!(state.getBlock() instanceof WardBlock) || !(state.getBlock().asItem() instanceof Lamp lamp)
                    || lamp.strength != shell.maximum) return null;
            return new Vec3(0, state.getValue(WardBlock.HANGING) ? -.02 : -.18, 0);
        }
        if (!(world.getEntity(key.entity) instanceof Player p) || !p.isAlive()) return null;
        var held = shell.belt ? p.getItemBySlot(EquipmentSlot.BODY) : shell.arm == p.getMainArm() ? p.getMainHandItem() : p.getOffhandItem();
        if (!(held.getItem() instanceof Lamp lamp) || lamp.strength != shell.maximum) return null;
        if (shell.belt) return center(p.getPosition(partial)).subtract(origin).add(0, -.16, 0);
        int side = shell.arm == HumanoidArm.RIGHT ? 1 : -1;
        if (camera.isFirstPerson && Minecraft.getInstance().getCameraEntity() == p) {
            var offset = new org.joml.Vector3f(.47f * side, -.29f, -.75f).rotate(camera.orientation);
            return camera.pos.subtract(origin).add(offset.x, offset.y, offset.z);
        }
        Vec3 hand = new Vec3(-.39 * side, -.22, .23)
                .yRot((float)-Math.toRadians(p.getPreciseBodyRotation(partial)));
        return center(p.getPosition(partial)).subtract(origin).add(hand);
    }

    private void submit(SubmitCustomGeometryEvent ctx) {
        var world = Minecraft.getInstance().level;
        if (world == null || lastLevel != world || (mode == Mode.OFF && !outline)) return;
        var state = ctx.getLevelRenderState();
        float time = tick + state.worldPartialTicks;
        for (var entry : shells.entrySet()) {
            var key = entry.getKey();
            var carrier = key.entity == 0 ? null : world.getEntity(key.entity);
            if (key.entity != 0 && carrier == null) continue;
            var shell = entry.getValue();
            Vec3 pos = shell.stopped != null ? shell.stopped : carrier == null ? key.origin : center(carrier.getPosition(state.worldPartialTicks));
            Vec3 relative = pos.subtract(state.cameraRenderState.pos);
            if (relative.lengthSqr() > 64 * 64) continue;
            Zone zone = new Zone(shell.shape, pos, shell.radius);
            float age = time - shell.start;
            // Keep the entire animation in the live server volume. A normal
            // shutdown leaves a fading afterimage at the last protected point.
            Cue end = shell.end;
            float phase = Math.clamp((time - shell.closing) / CLOSE, 0, 1);
            float fade = end == Cue.CLOSE ? 1 - ease(phase) : 1;
            var ground = outline && (end == null || end == Cue.CLOSE) && relative.lengthSqr() <= 32 * 32
                    ? shell.ground.sample(world, zone, tick) : List.<GroundOutline.Edge>of();
            if (mode == Mode.OFF && ground.isEmpty()) continue;
            Vec3 target = end == Cue.CLOSE
                    ? endpoint(world, key, shell, pos, state.cameraRenderState, state.worldPartialTicks) : null;
            if (end == Cue.CLOSE && target == null) continue;
            var poses = ctx.getPoseStack();
            poses.pushPose();
            poses.translate(relative.x, relative.y, relative.z);
            Mode display = mode;
            var waves = List.copyOf(shell.waves);
            boolean facets = shell.stylized && fun.on(BREAK);
            boolean heavy = fun.on(HEAVY);
            float small = shell.layer(0,time), branching = shell.layer(1,time), fractured = shell.layer(2,time);
            boolean low = shell.low;
            float flash = time - shell.refill >= FLASH ? 0 : (float)Math.sin(Math.PI * (time - shell.refill) / FLASH);
            ctx.getSubmitNodeCollector().submitCustomGeometry(poses, RenderTypes.linesTranslucentNoDepthWrite(),
                    (pose, out) -> {
                        Wire wire = new Wire(pose, out, zone);
                        wire.opacity = fade;
                        wire.trace(ground, age);
                        if (display == Mode.OFF) return;
                        if (end != null) {
                            wire.opacity = 1;
                            if (end == Cue.CLOSE) wire.recall(phase, target);
                            else if (facets) wire.shatter(phase);
                            else wire.dissolve(end, phase);
                            return;
                        }
                        wire.impacts(time, low, waves, heavy);
                        if (age < TRACE) return;
                        float rise = (age - TRACE) / RISE;
                        if (rise < 1) wire.ripple(rise, carrier == null ? -.5 : -1);
                        wire.opacity *= ease(rise * 2);
                        wire.draw(display, age, flash);
                        if (small > 0) wire.cracks(display, small, branching, fractured);
                    });
            poses.popPose();
        }
    }

    private static float ease(float t) {
        float f = Math.clamp(t, 0, 1);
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
                double f = Math.clamp((time - wave.start) / 13, 0, 1);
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
            out.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(color)
                    .setNormal(pose, (float)n.x, (float)n.y, (float)n.z).setLineWidth(width);
        }
    }
}
