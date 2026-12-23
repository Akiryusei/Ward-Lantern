package dev.wardlantern;

import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.wardlantern.WardLantern.*;

final class Wards {
    private static TagKey<EntityType<?>> tag(String name) { return TagKey.create(Registries.ENTITY_TYPE, id(name)); }
    static final TagKey<EntityType<?>> ADD = tag("repel"), EXEMPT = tag("exempt"),
            LIGHT = tag("light"), HEAVY = tag("heavy"), CRUSHING = tag("crushing");
    // This Fabric build stores a real ItemStack in BODY on the server.
    // Client-only belts, hotbar visuals and other equipment mods grant nothing.
    private static final boolean BELT = FabricLoader.getInstance().getModContainer("travelers_lantern")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("0.4.34+26.4.1-fabric"))
            .orElse(false);

    private static ItemStack beltItem(ServerPlayer player) {
        return BELT ? player.getItemBySlot(EquipmentSlot.BODY) : ItemStack.EMPTY;
    }

    static final int COOLDOWN = 30;
    private final Map<ServerPlayer, Field> active = new HashMap<>();
    // Shared across overlapping sources and hand changes, expires even if the source disappears.
    private final Map<UUID, Integer> lastHit = new HashMap<>();
    private final Map<UUID, Long> nextToggle = new HashMap<>();
    final List<Field> live = new ArrayList<>();
    boolean adjusting;
    private final RequestRules.Limit notices = new RequestRules.Limit(10);
    private final RequestRules.Limit reads = new RequestRules.Limit(5);

    boolean allowRead(ServerPlayer p) { return reads.allow(p.getUUID(), clock); }
    private boolean allowNotice(ServerPlayer p) { return notices.allow(p.getUUID(), clock); }
    private int clock;

    static void overlay(ServerPlayer p, Component message) { p.displayClientMessage(message, true); }

    boolean waiting(ServerPlayer p, ItemStack stack) {
        long now = p.serverLevel().getGameTime();
        long remaining = Math.max(nextToggle.getOrDefault(p.getUUID(), 0L), stack.getOrDefault(NEXT, 0L)) - now;
        if (remaining <= 0) return false;
        if (allowNotice(p)) {
            overlay(p, Component.literal(String.format(Locale.ROOT, "Ward ready in %.1fs",
                    Math.ceil(remaining / 2.0) / 10)));
        }
        return true;
    }

    void accepted(ServerPlayer p, ItemStack stack) {
        long next = p.serverLevel().getGameTime() + 20;
        nextToggle.put(p.getUUID(), next);
        stack.set(NEXT, next);
    }

    void recharged(ServerPlayer p, ItemStack stack) {
        var field = active.get(p);
        if (field != null && field.stack == stack) field.send(Cue.REFILL, Vec3.ZERO);
        else meter(p,null,stack,true);
        sound(p.serverLevel(), center(p.position()), Cue.REFILL);
    }

    // HUD-only server-confirmed status for inactive lamps. Does not create fields.
    static void meter(ServerPlayer p, Stand stand, ItemStack stack, boolean refill) {
        if (!(stack.getItem() instanceof Lamp lamp)) return;
        if (p != null && p.getMainHandItem()!=stack && p.getOffhandItem()!=stack && beltItem(p)!=stack) return;
        Vec3 origin = stand == null ? Vec3.ZERO : stand.origin();
        View view = new View(p == null ? 0 : p.getId(), origin, lamp.radius, integrity(stack), lamp.strength,
                refill ? new Vec3(1,0,0) : Vec3.ZERO,
                HumanoidArm.RIGHT,Cue.METER.ordinal(),Settings.shape==Zone.Shape.CUBE,p!=null && beltItem(p)==stack,false);
        if (p != null) ServerPlayNetworking.send(p,view);
        else if (stand.getLevel() instanceof ServerLevel world)
            for(var watcher : PlayerLookup.around(world,origin,lamp.radius+2)) ServerPlayNetworking.send(watcher,view);
    }

    private ItemStack findShard(ServerPlayer player) {
        if (player.getOffhandItem().is(Items.AMETHYST_SHARD)) return player.getOffhandItem();
        for (int i = 0; i < 36; ++i) {
            var candidate = player.getInventory().getItem(i);
            if (candidate.is(Items.AMETHYST_SHARD)) return candidate;
        }
        return ItemStack.EMPTY;
    }


    void clear() { live.clear(); notices.clear(); reads.clear(); nextToggle.clear(); active.clear(); lastHit.clear(); }

    void stop(ServerPlayer p, Cue cue) {
        Field field = active.remove(p);
        if (field != null) field.finish(cue);
    }

    void placed(ServerPlayer p, ItemStack stack) {
        Field field = active.get(p);
        if (field != null && field.stack == stack) stop(p, Cue.REMOVE);
    }

    static boolean ready(ItemStack stack, ServerLevel world, ServerPlayer p) {
        if (creativeLamp(stack)) {
            if (creativeAuthorized(p)) return true;
            if (WARDS.allowNotice(p)) overlay(p, Component.literal("Creative Ward Lantern requires Creative mode"));
            return false;
        }
        long left = stack.getOrDefault(BROKEN, 0L) - world.getGameTime();
        if (left > 0) {
            if (WARDS.allowNotice(p)) overlay(p, Component.literal("Ward broken · Recovering for " + ((left + 19) / 20) + "s"));
            return false;
        }
        if (fuel(stack) == 0) {
            if (WARDS.allowNotice(p)) overlay(p, Component.literal("Add an amethyst shard"));
            return false;
        }
        if (integrity(stack) == 0) {
            stack.remove(BROKEN);
            stack.remove(WEAR);
            stack.remove(REGEN);
            stack.remove(REPAIR_TICK);
        }
        return true;
    }

    /** A loaded server world shares the overworld game clock across equipment
     * and block ticking. Stamp each repair before it is applied: placement,
     * inventory copies, and hand/belt transitions cannot earn two credits.
     * Returns true only for a visible integrity change.
     */
    static boolean repair(ServerLevel world, ItemStack stack, boolean active) {
        if (!(stack.getItem() instanceof Lamp lamp) || lamp.creativeOnly()) return false;
        int wear = stack.getOrDefault(WEAR, 0);
        boolean broken = stack.has(BROKEN);
        if (!broken && wear <= 0) return false;
        long tick = world.getServer().overworld().getGameTime();
        long last = stack.getOrDefault(REPAIR_TICK, Long.MIN_VALUE);
        if (!Repair.permitted(tick, last, false, 0)) return false;
        // The breach deadline is the legacy clock/lockout; no early healing.
        if (broken) {
            if (!Repair.permitted(world.getGameTime(), Long.MIN_VALUE, true, stack.getOrDefault(BROKEN, 0L))) return false;
            stack.remove(BROKEN);
            stack.remove(WEAR);
            stack.remove(REGEN);
            stack.remove(REPAIR_TICK);
            // Old ready() restored full integrity at lockout end; now display
            // that recovery too, without needing fuel or raising the ward.
            return true;
        }
        int remaining = stack.getOrDefault(REGEN, Settings.regenDelay);
        if (remaining <= 0) remaining = Settings.regenDelay;
        var result = Repair.tick(wear, remaining, Settings.regenInterval, active);
        if (result.wear() <= 0) {
            stack.remove(WEAR);
            stack.remove(REGEN);
            stack.remove(REPAIR_TICK);
        } else {
            if (result.wear() != wear) stack.set(WEAR, result.wear());
            stack.set(REGEN, result.remaining());
            stack.set(REPAIR_TICK, tick);
        }
        return wear != result.wear();
    }

    private void repairInventory(ServerPlayer p) {
        if (!eligible(p)) return;
        var field = active.get(p);
        ItemStack running = field != null && field.present(p.serverLevel()) ? field.stack : ItemStack.EMPTY;
        // Actual main inventory, off hand, and the optional real server BODY
        // slot. Do not repair inert chest items, item entities or offline saves.
        for (var item : p.getInventory().items)
            if (item != running && repair(p.serverLevel(), item, false)) meter(p,null,item,false);
        var offhand = p.getOffhandItem();
        if (offhand != running && repair(p.serverLevel(), offhand, false)) meter(p,null,offhand,false);
        var belt = beltItem(p);
        if (belt != running && repair(p.serverLevel(), belt, false)) meter(p,null,belt,false);
    }

    static boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator();
    }

    void toggle(ServerPlayer p) {
        var current = active.get(p);
        if (current != null) {
            if (!current.present(p.serverLevel())) {
                stop(p, Cue.REMOVE);
                return;
            }
            if (waiting(p, current.stack)) return;
            accepted(p, current.stack);
            stop(p, Cue.CLOSE);
            return;
        }
        if (!eligible(p)) return;
        var stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof Lamp)) stack = p.getOffhandItem();
        if (!(stack.getItem() instanceof Lamp)) stack = beltItem(p);
        if (!(stack.getItem() instanceof Lamp)) {
            if (allowNotice(p)) overlay(p, Component.literal(BELT ? "Hold or equip a Ward Lantern" : "Hold a Ward Lantern in either hand"));
            return;
        }
        if (waiting(p, stack) || !ready(stack, p.serverLevel(), p)) return;
        accepted(p, stack);
        Field field = new Field(p.serverLevel(), p, null, stack);
        active.put(p, field);
        field.start(true);
    }

    void inventoryClick(ServerPlayer player, boolean before) {
        Field field = active.get(player);
        if (field == null) return;
        if (!field.held()) stop(player, Cue.REMOVE);
        // Pickup may split the original stack into an empty slot and a copy.
        // Checkpoint before vanilla copies it, including partial fuel and repair.
        else if (before) field.saveProgress(field.stack);
    }

    void follow(ServerPlayer player) {
        Field field = active.get(player);
        if (field != null && field.present(player.serverLevel())) {
            field.sweepArrows();
            if (!field.ended) field.resolveOverlaps();
        }
    }

    void tick(MinecraftServer server) {
        ++clock;
        if (clock % 100 == 0) { notices.expire(clock); reads.expire(clock); }
        if (clock % 100 == 0) nextToggle.values().removeIf(t -> t <= server.overworld().getGameTime());
        if (clock % COOLDOWN == 0) lastHit.values().removeIf(t -> clock - t >= COOLDOWN);
        for (var p : List.copyOf(active.keySet())) {
            Field field = active.get(p);
            if (!field.present(p.serverLevel())) stop(p, Cue.REMOVE);
            else if (!field.advance()) active.remove(p);
        }
        for (var player : server.getPlayerList().getPlayers()) repairInventory(player);
    }

    static boolean target(Mob mob) {
        if (!mob.isAlive() || mob.getType().builtInRegistryHolder().is(EXEMPT) ||
                mob instanceof TamableAnimal pet && pet.isTame()) return false;
        return mob.getType().builtInRegistryHolder().is(ADD) || mob instanceof Enemy;
    }

    static int cost(Mob mob) {
        var type = mob.getType().builtInRegistryHolder();
        return type.is(CRUSHING) ? 6 : type.is(HEAVY) ? 4 : type.is(LIGHT) ? 1 : 2;
    }

    static void sound(ServerLevel world, Vec3 point, Cue cue) {
        SoundEvent event;
        float volume, pitch;
        switch (cue) {
            case OPEN -> { event = SoundEvents.BEACON_ACTIVATE; volume = .9f; pitch = 1.4f; }
            case HIT -> { event = SoundEvents.SHIELD_BLOCK; volume = .76f; pitch = 1.35f; }
            case REFILL -> { event = SoundEvents.AMETHYST_BLOCK_RESONATE; volume = 1f; pitch = 1.35f; }
            case CLOSE -> { event = SoundEvents.BEACON_DEACTIVATE; volume = .65f; pitch = 1.3f; }
            case EMPTY -> { event = SoundEvents.CANDLE_EXTINGUISH; volume = 1f; pitch = .85f; }
            case BREAK -> { event = SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("block.glass.break"));
                volume = 1f; pitch = .8f; }
            default -> { return; }
        }
        world.playSound(null, point.x, point.y, point.z, event, SoundSource.PLAYERS, volume, pitch);
    }

    final class Field {
        final ServerLevel level;
        final ServerPlayer player;
        final Stand stand;
        final ItemStack stack;
        final Lamp lamp;
        final boolean belt, infinite;
        final Map<Mob, Vec3> impulses = new HashMap<>();
        boolean ended;
        int elapsed, age;
        HumanoidArm lastArm;
        Vec3 previousCenter;

        Field(ServerLevel world, ServerPlayer player, Stand stand, ItemStack stack) {
            this.level = world;
            this.player = player;
            this.stand = stand;
            this.stack = stack;
            belt = player != null && stack == beltItem(player);
            lamp = (Lamp)stack.getItem();
            infinite = lamp.creativeOnly();
            if (infinite) return;
            elapsed = lamp.tier.decode(stack.getOrDefault(ELAPSED, 0));
        }

        boolean held() {
            if (stack.isEmpty()) return false;
            if (belt) return beltItem(player) == stack;
            return player.getMainHandItem() == stack || player.getOffhandItem() == stack;
        }

        HumanoidArm arm() {
            if (player == null) return HumanoidArm.RIGHT;
            return player.getMainHandItem() == stack ? player.getMainArm() : player.getMainArm().getOpposite();
        }

        Vec3 origin() { return player == null ? stand.origin() : center(player.position()); }
        List<Mob> nearby() {
            Vec3 c = origin();
            return level.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(lamp.radius + 3));
        }

        void send(Cue cue, Vec3 normal) {
            lastArm = arm();
            Vec3 c = origin();
            Zone volume = zone();
            for (var watcher : PlayerLookup.around(level, c, 64)) {
                boolean inside = (cue == Cue.HIT || cue == Cue.BREAK) && eligible(watcher) && volume.contains(center(watcher.position()));
                View view = new View(player == null ? 0 : player.getId(), player == null || cue == Cue.HIT || cue == Cue.BREAK ? c : Vec3.ZERO,
                    lamp.radius, stack.isEmpty() ? 0 : integrity(stack), lamp.strength, normal, lastArm, cue.ordinal(), Settings.shape == Zone.Shape.CUBE, belt, inside);
                ServerPlayNetworking.send(watcher, view);
            }
        }

        void saveProgress(ItemStack item) {
            if (infinite) return;
            if (elapsed == 0) item.remove(ELAPSED);
            else item.set(ELAPSED, lamp.tier.encode(elapsed));
        }

        void finish(Cue cue) {finish(cue,Vec3.ZERO);}
        void finish(Cue cue, Vec3 direction) {
            if (ended) return;
            ended = true;
            live.remove(this);
            impulses.clear();
            if (!stack.isEmpty()) saveProgress(stack);
            send(cue, direction);
            sound(level, origin(), cue);
        }

        boolean clearPath(Mob mob) {
            // Trace towards the source so its own lantern shape may be the final hit.
            Vec3 from = mob.getBoundingBox().getCenter();
            var hit = level.clip(new ClipContext(from, origin(), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, mob));
            return hit.getType() == HitResult.Type.MISS ||
                    stand != null && hit.getBlockPos().equals(stand.getBlockPos());
        }

        boolean cooling(Mob mob) {
            Integer last = lastHit.get(mob.getUUID());
            return last != null && clock - last < COOLDOWN;
        }

        boolean present(ServerLevel world) {
            if (ended || level != world) return false;
            if (player != null) return eligible(player) && player.serverLevel() == world && held()
                    && (!infinite || creativeAuthorized(player));
            return !stand.isRemoved() && world.shouldTickBlocksAt(stand.getBlockPos())
                    && (!infinite || stand.creativeOwnerValid(world));
        }

        Zone zone() { return new Zone(Settings.shape, origin(), lamp.radius); }
        boolean overlaps(AABB box) { return zone().overlaps(box); }

        void start(boolean opening) {
            previousCenter = origin();
            live.add(this);
            send(opening ? Cue.OPEN : Cue.SYNC, Vec3.ZERO);
            if (!opening) return;
            sound(level, origin(), Cue.OPEN);
            for (Mob mob : nearby()) {
                if (!target(mob) || !overlaps(mob.getBoundingBox())) continue;
                Barrier.separate(mob, zone());
                lastHit.put(mob.getUUID(), clock);
            }
        }

        // Cooldown suppresses billing and feedback. A live surface always blocks.
        boolean contact(Mob mob, Vec3 n) {
            if (cooling(mob) || !clearPath(mob)) return true;
            lastHit.put(mob.getUUID(), clock);
            if (!impact(n, cost(mob))) return false;
            impulses.put(mob, n);
            return true;
        }

        // Carrier movement can sweep the surface across a projectile between
        // projectile steps. Trace in the previous center's reference frame.
        void sweepArrows() {
            Vec3 from = previousCenter;
            Vec3 to = previousCenter = origin();
            if (player == null || from.equals(to) || from.distanceToSqr(to) > 16) return;
            Zone prior = new Zone(Settings.shape, from, lamp.radius);
            for (var shot : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,
                    new AABB(to, to).inflate(lamp.radius + 1))) {
                if (!Barrier.hostile(shot) || shot.getDeltaMovement().lengthSqr() < 1e-8) continue;
                Vec3 p = shot.position();
                double t = prior.entry(p, p.add(from.subtract(to)));
                if (t >= 1) continue;
                shot.discard();
                if (!impact(p.subtract(from.lerp(to, t)).normalize(), Barrier.projectileCost(shot))) return;
            }
        }

        boolean impact(Vec3 n, int amount) {
            if (infinite) {
                if (!present(level)) return false;
                send(Cue.HIT, n);
                sound(level, origin().add(zone().surface(n)), Cue.HIT);
                return true;
            }
            int left = Math.max(0, integrity(stack) - amount);
            stack.set(WEAR, lamp.strength - left);
            // The strike tick never contributes to repair, even if the item is
            // moved to inventory or a stand before the end of this server tick.
            stack.set(REPAIR_TICK, level.getServer().overworld().getGameTime());
            if (left == 0) stack.remove(REGEN);
            else stack.set(REGEN, Settings.regenDelay);
            saveProgress(stack);
            if (left == 0) {
                stack.set(BROKEN, level.getGameTime() + RECOVERY);
                finish(Cue.BREAK,n);
                if (player != null) active.remove(player, this);
                else stand.disable();
                return false;
            }
            if (stand != null) stand.sync();
            send(Cue.HIT, n);
            sound(level, origin().add(zone().surface(n)), Cue.HIT);
            return true;
        }

        boolean burn() {
            elapsed = 0;
            stack.set(CHARGE, fuel(stack) - 1);
            saveProgress(stack);
            if (stand != null) stand.sync();
            if (fuel(stack) > 0) return true;
            if (player != null && held() && Settings.recharge == Settings.Recharge.AUTO) {
                ItemStack other = findShard(player);
                if (other.is(Items.AMETHYST_SHARD)) {
                    other.shrink(1);
                    feed(stack);
                    recharged(player, stack);
                    return true;
                }
            }
            finish(Cue.EMPTY);
            return false;
        }

        void regenerate() {
            if (!repair(level, stack, true)) return;
            if (stand != null) stand.sync();
            send(Cue.SYNC, Vec3.ZERO);
        }

        boolean advance() {
            ++age;
            boolean due = !infinite && ++elapsed >= lamp.tier.period;
            if (due && !burn()) return false;
            if (player != null) sweepArrows();
            if (ended || !resolveOverlaps()) return false;
            if (!infinite) regenerate();
            if (age % 20 == 0) {
                saveProgress(stack);
                if (stand != null) stand.setChanged();
            }
            if (age % 10 == 0 || lastArm != arm()) send(Cue.SYNC, Vec3.ZERO);
            impulses.forEach((mob, n) -> {
                if (mob.isAlive() && !trapped.contains(mob.getUUID())) {
                    mob.setDeltaMovement(.78 * n.x, Math.clamp(n.y * .75 + .14, -.5, .58), .78 * n.z);
                    mob.hurtMarked = true;
                }
            });
            impulses.clear();
            return true;
        }

        boolean resolveOverlaps() {
            // Also handle a moving carrier, newly summoned mobs and position changes
            // that bypass Entity.move. A trapped, stationary mob costs nothing per tick.
            for (Mob mob : nearby()) {
                if (!target(mob) || !overlaps(mob.getBoundingBox())) continue;
                Vec3 n = mob.getBoundingBox().getCenter().subtract(origin()).normalize();
                if (n.lengthSqr() == 0) n = new Vec3(0, 0, 1);
                if (!trapped.contains(mob.getUUID()) && !contact(mob, n)) return false;
                Barrier.separate(mob, zone());
                if (overlaps(mob.getBoundingBox())) trapped.add(mob.getUUID());
                else trapped.remove(mob.getUUID());
            }
            trapped.removeIf(id -> !(level.getEntity(id) instanceof Mob m) || !overlaps(m.getBoundingBox()));
            return true;
        }

        private final Set<UUID> trapped = new HashSet<>();
    }
}
