package dev.wardlantern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.*;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderLookup;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;
import dev.wardlantern.RequestRules.Action;
import dev.wardlantern.RequestRules.Session;

public final class WardLantern implements ModInitializer {
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("wardlantern", path); }
    static final int CAPACITY = 120, REFILL = 40, RECOVERY = 200;
    static final DataComponentType<Integer> CHARGE = meter("charge", CAPACITY);
    static final DataComponentType<Integer> WEAR = meter("wear", Tier.NETHERITE.strength);
    static final DataComponentType<Integer> REGEN = meter("regen_ticks", Integer.MAX_VALUE);
    static final DataComponentType<Integer> ELAPSED = meter("elapsed", Tier.SCALE - 1);
    static final DataComponentType<Long> BROKEN = deadline("recover_at"), NEXT = deadline("toggle_at"),
            REPAIR_TICK = deadline("repair_tick");

    static DataComponentType<Long> deadline(String name) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            id(name), DataComponentType.<Long>builder().persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    }

    static DataComponentType<Integer> meter(String name, int maximum) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id(name),
                DataComponentType.<Integer>builder().persistent(Codec.intRange(0, maximum))
                        .networkSynchronized(ByteBufCodecs.VAR_INT).build());
    }

    static final Lamp BASE = lamp("ward_lantern", Tier.BASE);
    static final Lamp GOLD = lamp("iron_ward_lantern", Tier.GOLD);
    static final Lamp DIAMOND = lamp("diamond_ward_lantern", Tier.DIAMOND);
    static final Lamp NETHERITE = lamp("netherite_ward_lantern", Tier.NETHERITE);
    static final Lamp CREATIVE = lamp("creative_ward_lantern", Tier.NETHERITE);
    static final BlockEntityType<Stand> STAND = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            id("stand"), FabricBlockEntityTypeBuilder.create(Stand::new, BASE.getBlock(), GOLD.getBlock(),
                    DIAMOND.getBlock(), NETHERITE.getBlock(), CREATIVE.getBlock()).build());
    static final RecipeSerializer<Refit> REFIT = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
            id("refit"), new SimpleCraftingRecipeSerializer<>(Refit::new));
    static final Wards WARDS = new Wards();

    private static Lamp lamp(String name, Tier tier) {
        var blockKey = ResourceKey.create(Registries.BLOCK, id(name));
        var block = Registry.register(BuiltInRegistries.BLOCK, blockKey.location(), new WardBlock(BlockBehaviour.Properties.of()
                .strength(1.5f).noOcclusion().sound(SoundType.LANTERN).lightLevel(s -> s.getValue(WardBlock.LIT) ? 9 : 0)));
        var key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key.location(), new Lamp(block, new Item.Properties()
                .stacksTo(1).component(CHARGE, CAPACITY), tier));
    }

    public static void inventoryClick(ServerPlayer player, boolean before) {
        WARDS.inventoryClick(player, before);
    }

    static Vec3 center(Vec3 feet) { return feet.add(0, 1, 0); }
    static boolean creativeLamp(ItemStack stack) { return stack.is(CREATIVE); }
    static boolean creativeAuthorized(ServerPlayer p) {
        return p != null && RequestRules.mayUseInfinite(current(p), Wards.eligible(p), p.isCreative());
    }
    static int fuel(ItemStack stack) { return creativeLamp(stack) ? CAPACITY : stack.getOrDefault(CHARGE, 0); }
    static int integrity(ItemStack stack) {
        if (creativeLamp(stack)) return CREATIVE.strength;
        if (stack.has(BROKEN)) return 0;
        return Math.max(0, ((Lamp)stack.getItem()).strength - stack.getOrDefault(WEAR, 0));
    }
    static void feed(ItemStack stack) { if (!creativeLamp(stack)) stack.set(CHARGE, Math.min(CAPACITY, fuel(stack) + REFILL)); }

    public static final class Lamp extends BlockItem {
        final int radius, strength;
        final Tier tier;
        Lamp(WardBlock block, Properties properties, Tier tier) {
            super(block, properties);
            this.tier = tier;
            this.radius = tier.radius;
            this.strength = tier.strength;
        }
        boolean creativeOnly() { return this == CREATIVE; }
        @Override public InteractionResult place(net.minecraft.world.item.context.BlockPlaceContext ctx) {
            if (creativeOnly()) {
                var player = ctx.getPlayer();
                if (player == null || !player.isCreative() ||
                    (player instanceof ServerPlayer p && !creativeAuthorized(p))) return InteractionResult.FAIL;
            }
            return super.place(ctx);
        }
        @Override public boolean isBarVisible(ItemStack stack) { return !creativeOnly(); }
        @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * fuel(stack) / CAPACITY); }
        @Override public int getBarColor(ItemStack stack) { return fuel(stack) <= 10 ? 0xffaf54 : 0xb496ff; }
        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            if (creativeOnly()) {
                lines.add(Component.literal("Creative mode only · Infinite fuel & integrity"));
                lines.add(Component.literal("Radius " + radius + " · Owner must remain in Creative"));
                lines.add(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
                return;
            }
            lines.add(Component.literal("Fuel " + fuel(stack) + "/" + CAPACITY));
            lines.add(Component.literal("Ward Integrity " + integrity(stack) + "/" + strength));
            lines.add(Component.literal("Radius " + radius + " · " + tier.period / 20 + "s per fuel"));
            if (stack.has(BROKEN)) lines.add(Component.literal("Broken · Wait for recovery"));
            lines.add(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
            lines.add(Component.literal("Offhand lamp + shard · Use to fuel"));
            if (this != NETHERITE) lines.add(Component.literal("Upgrade with " +
                    (this == BASE ? "a gold ingot" : this == GOLD ? "a diamond" : "a netherite ingot")));
        }
    }

    static final class Refit extends CustomRecipe {
        Refit(CraftingBookCategory category) { super(category); }
        @Override public boolean canCraftInDimensions(int w, int h) { return w*h>=2; }
        @Override public boolean matches(CraftingInput input, net.minecraft.world.level.Level level) {
            return !assemble(input, level.registryAccess()).isEmpty();
        }
        @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider lookups) {
            if (input.ingredientCount() != 2) return ItemStack.EMPTY;
            ItemStack source = ItemStack.EMPTY;
            Item material = Items.AIR;
            for (var stack : input.items()) {
                if (stack.getItem() instanceof Lamp) source = stack;
                else if (!stack.isEmpty()) material = stack.getItem();
            }
            if (source.isEmpty() || creativeLamp(source)) return ItemStack.EMPTY;
            if (source.is(BASE) && material == Items.GOLD_INGOT) return source.transmuteCopy(GOLD, 1);
            if (source.is(GOLD) && material == Items.DIAMOND) return source.transmuteCopy(DIAMOND, 1);
            if (source.is(DIAMOND) && material == Items.NETHERITE_INGOT) return source.transmuteCopy(NETHERITE, 1);
            if (material != Items.AMETHYST_SHARD || fuel(source) >= CAPACITY) return ItemStack.EMPTY;
            var result = source.copyWithCount(1);
            feed(result);
            return result;
        }
        @Override public RecipeSerializer<Refit> getSerializer() { return REFIT; }
    }

    record Toggle(Action action) implements CustomPacketPayload {
        static final Type<Toggle> TYPE = new Type<>(id("toggle_v2"));
        @Override public Type<Toggle> type() { return TYPE; }
    }

    record ReadPolicy(boolean valid) implements CustomPacketPayload {
        static final Type<ReadPolicy> TYPE = new Type<>(id("read_policy"));
        @Override public Type<ReadPolicy> type() { return TYPE; }
    }

    record Policy(boolean auto, boolean editable, boolean cube, long session) implements CustomPacketPayload {
        static final Type<Policy> TYPE = new Type<>(id("policy_v6"));
        @Override public Type<Policy> type() { return TYPE; }
    }
    record SetRecharge(Action action) implements CustomPacketPayload {
        static final Type<SetRecharge> TYPE = new Type<>(id("set_recharge_v2"));
        @Override public Type<SetRecharge> type() { return TYPE; }
    }

    record SetShape(Action action) implements CustomPacketPayload {
        static final Type<SetShape> TYPE = new Type<>(id("set_shape_v2"));
        @Override public Type<SetShape> type() { return TYPE; }
    }

    static boolean current(ServerPlayer p) {
        return p.connection != null && p.connection.isAcceptingMessages()
                && p.level().getServer().getPlayerList().getPlayer(p.getUUID()) == p;
    }

    static boolean canEdit(ServerPlayer p) {
        var server = p.level().getServer();
        return RequestRules.editable(current(p), server.isDedicatedServer(), server.isPublished(),
                server.isSingleplayerOwner(p.getGameProfile()));
    }
    private static final java.util.Map<net.minecraft.server.network.ServerGamePacketListenerImpl, Session> sessions
            = new java.util.IdentityHashMap<>();

    private static boolean admit(ServerPlayer p, Action a, int expected) {
        Session session = sessions.get(p.connection);
        return session != null && current(p) && session.accept(a, expected);
    }

    static void sendPolicy(ServerPlayer p) {
        Session session = sessions.get(p.connection);
        if (session == null) return;
        ServerPlayNetworking.send(p, new Policy(Settings.recharge == Settings.Recharge.AUTO, canEdit(p), Settings.shape == Zone.Shape.CUBE, session.id));
    }

    enum Cue { SYNC, OPEN, HIT, REFILL, CLOSE, EMPTY, BREAK, REMOVE, METER }
    // A stationary source uses entity zero and the block center as its identity.
    record View(int entity, Vec3 origin, int radius, int integrity, int strength, Vec3 normal, HumanoidArm arm, int cue, boolean cube, boolean belt, boolean protectedViewer)
            implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(id("view_v8"));
        @Override public Type<View> type() { return TYPE; }
    }

    private static void writeVec(net.minecraft.network.FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x); buf.writeDouble(v.y); buf.writeDouble(v.z);
    }
    private static Vec3 readVec(net.minecraft.network.FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble());
    }

    @Override public void onInitialize() {
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(AttackGuard::allowDirected);
        // Old optional item alias requires version-specific registry migration and is not activated here.
        ItemGroupEvents.modifyEntriesEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                ResourceLocation.withDefaultNamespace("functional_blocks"))).register(
                        entries -> entries.addAfter(Items.SOUL_LANTERN, BASE, GOLD, DIAMOND, NETHERITE, CREATIVE));
        PayloadTypeRegistry.playS2C().register(Policy.TYPE, StreamCodec.composite(
                ByteBufCodecs.BOOL, Policy::auto, ByteBufCodecs.BOOL, Policy::editable, ByteBufCodecs.BOOL, Policy::cube,
                ByteBufCodecs.VAR_LONG, Policy::session, Policy::new));
        PayloadTypeRegistry.playC2S().register(SetRecharge.TYPE,
                Action.codec(1).map(SetRecharge::new, SetRecharge::action));
        ServerPlayNetworking.registerGlobalReceiver(SetRecharge.TYPE, (packet, ctx) -> {
            Action a = packet.action();
            if (!admit(ctx.player(), a, a.value()) || !canEdit(ctx.player())) return;
            boolean requested = a.value() == 1;
            if (requested != (Settings.recharge == Settings.Recharge.AUTO))
                Settings.save(requested ? Settings.Recharge.AUTO : Settings.Recharge.MANUAL, Settings.shape);
            sendPolicy(ctx.player());
        });
        PayloadTypeRegistry.playC2S().register(SetShape.TYPE,
                Action.codec(1).map(SetShape::new, SetShape::action));
        ServerPlayNetworking.registerGlobalReceiver(SetShape.TYPE, (packet, ctx) -> {
            Action a = packet.action();
            if (!admit(ctx.player(), a, a.value()) || !canEdit(ctx.player())) return;
            boolean requested = a.value() == 1;
            if (requested != (Settings.shape == Zone.Shape.CUBE))
                Settings.save(Settings.recharge, requested ? Zone.Shape.CUBE : Zone.Shape.DOME);
            sendPolicy(ctx.player());
        });
        PayloadTypeRegistry.playC2S().register(ReadPolicy.TYPE,
                StreamCodec.of((buf, value) -> {}, buf -> new ReadPolicy(RequestRules.empty(buf))));
        ServerPlayNetworking.registerGlobalReceiver(ReadPolicy.TYPE, (packet, ctx) -> {
            if (packet.valid() && current(ctx.player()) && WARDS.allowRead(ctx.player())) sendPolicy(ctx.player());
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sessions.put(handler, new Session(java.util.concurrent.ThreadLocalRandom.current().nextLong()));
            sendPolicy(handler.player);
        });
        PayloadTypeRegistry.playC2S().register(Toggle.TYPE, Action.codec(8).map(Toggle::new, Toggle::action));
        PayloadTypeRegistry.playS2C().register(View.TYPE, StreamCodec.of((buf, v) -> {
            buf.writeVarInt(v.entity()); writeVec(buf, v.origin());
            buf.writeVarInt(v.radius()); buf.writeVarInt(v.integrity()); buf.writeVarInt(v.strength());
            writeVec(buf, v.normal()); buf.writeEnum(v.arm()); buf.writeVarInt(v.cue());
            buf.writeBoolean(v.cube()); buf.writeBoolean(v.belt()); buf.writeBoolean(v.protectedViewer());
        }, buf -> new View(buf.readVarInt(), readVec(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                readVec(buf), buf.readEnum(HumanoidArm.class), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean())));
        ServerPlayNetworking.registerGlobalReceiver(Toggle.TYPE, (packet, ctx) -> {
            var player = ctx.player();
            if (admit(player, packet.action(), player.getInventory().selected)) WARDS.toggle(player);
        });
        // This is the item-use fallback. An interaction with a block or entity gets first refusal.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            var shard = player.getMainHandItem();
            var lamp = player.getOffhandItem();
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !shard.is(Items.AMETHYST_SHARD)
                    || !(lamp.getItem() instanceof Lamp)) return InteractionResultHolder.pass(player.getItemInHand(hand));
            if (fuel(lamp) >= CAPACITY) return InteractionResultHolder.consume(player.getItemInHand(hand));
            if (player instanceof ServerPlayer p && current(p) && Wards.eligible(p)) {
                shard.consume(1, p);
                feed(lamp);
                WARDS.recharged(p, lamp);
            }
            return InteractionResultHolder.success(player.getItemInHand(hand));
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> Settings.loadServer());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) {
                Settings.loadServer();
                server.getPlayerList().getPlayers().forEach(WardLantern::sendPolicy);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(WARDS::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            sessions.remove(handler);
            WARDS.stop(handler.player, Cue.REMOVE);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { sessions.clear(); WARDS.clear(); });
    }
}
