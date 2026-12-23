package dev.wardlantern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;
import dev.wardlantern.RequestRules.Action;
import dev.wardlantern.RequestRules.Session;

@net.neoforged.fml.common.Mod("wardlantern")
public final class WardLantern {
    public WardLantern(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(this::register);
        bus.addListener(this::network);
        bus.addListener(this::creative);
        onInitialize();
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("wardlantern", path); }
    static final int CAPACITY = 120, REFILL = 40, RECOVERY = 200;
    static final DataComponentType<Integer> CHARGE = meter("charge", CAPACITY);
    static final DataComponentType<Integer> WEAR = meter("wear", Tier.NETHERITE.strength);
    static final DataComponentType<Integer> REGEN = meter("regen_ticks", Integer.MAX_VALUE);
    static final DataComponentType<Integer> ELAPSED = meter("elapsed", Tier.SCALE - 1);
    static final DataComponentType<Long> BROKEN = deadline("recover_at"), NEXT = deadline("toggle_at"),
            REPAIR_TICK = deadline("repair_tick");

    static DataComponentType<Long> deadline(String name) {
        return DataComponentType.<Long>builder().persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG).build();
    }

    static DataComponentType<Integer> meter(String name, int maximum) {
        return DataComponentType.<Integer>builder().persistent(Codec.intRange(0, maximum))
                        .networkSynchronized(ByteBufCodecs.VAR_INT).build();
    }

    static Lamp BASE, GOLD, DIAMOND, NETHERITE, CREATIVE;
    static BlockEntityType<Stand> STAND;
    static RecipeSerializer<Refit> REFIT;
    static final Wards WARDS = new Wards();
    private final java.util.Map<String,WardBlock> blocks = new java.util.LinkedHashMap<>();
    private final String[] names = {"ward_lantern","iron_ward_lantern","diamond_ward_lantern","netherite_ward_lantern","creative_ward_lantern"};
    private final Tier[] tiers = {Tier.BASE,Tier.GOLD,Tier.DIAMOND,Tier.NETHERITE,Tier.NETHERITE};
    private void register(RegisterEvent e) {
        if (e.getRegistryKey().equals(Registries.DATA_COMPONENT_TYPE)) {
            var entries = java.util.Map.of("charge",CHARGE,"wear",WEAR,"regen_ticks",REGEN,"elapsed",ELAPSED,"recover_at",BROKEN,"toggle_at",NEXT,"repair_tick",REPAIR_TICK);
            new java.util.TreeMap<>(entries).forEach((name, component) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,id(name),component));
        } else if (e.getRegistryKey().equals(Registries.BLOCK)) {
            for (String name : names) {
                var key=ResourceKey.create(Registries.BLOCK,id(name));
                blocks.put(name, Registry.register(BuiltInRegistries.BLOCK,key,new WardBlock(BlockBehaviour.Properties.of().setId(key).strength(1.5f).noOcclusion().sound(BlockSoundSets.LANTERN).lightLevel(state->state.getValue(WardBlock.LIT)?9:0))));
            }
        } else if (e.getRegistryKey().equals(Registries.ITEM)) {
            Lamp[] lamps=new Lamp[5];
            for(int i=0;i<5;i++){
                var key=ResourceKey.create(Registries.ITEM,id(names[i]));
                lamps[i]=Registry.register(BuiltInRegistries.ITEM,key,new Lamp(blocks.get(names[i]),new Item.Properties().setId(key).useBlockDescriptionPrefix().stacksTo(1).component(CHARGE,CAPACITY),tiers[i]));
            }
            BASE=lamps[0];GOLD=lamps[1];DIAMOND=lamps[2];NETHERITE=lamps[3];CREATIVE=lamps[4];
            ((net.neoforged.neoforge.registries.IRegistryExtension<?>)BuiltInRegistries.ITEM).addAlias(id("greater_ward_lantern"),id("diamond_ward_lantern"));
        } else if(e.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) {
            STAND=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("stand"),new BlockEntityType<>(Stand::new,java.util.Set.copyOf(blocks.values())));
        } else if(e.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
            REFIT=Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,id("refit"),new RecipeSerializer<>(MapCodec.unit(new Refit()),StreamCodec.unit(new Refit())));
        }
    }
    private void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey().equals(ResourceKey.create(Registries.CREATIVE_MODE_TAB,Identifier.withDefaultNamespace("functional_blocks")))) {
            ItemStack prev=new ItemStack(Items.SOUL_LANTERN);
            for (Lamp lamp : new Lamp[]{BASE,GOLD,DIAMOND,NETHERITE,CREATIVE}) {
                ItemStack next=new ItemStack(lamp);
                e.insertAfter(prev,next,CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                prev=next;
            }
        }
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
        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display,
                                               Consumer<Component> lines, TooltipFlag flag) {
            if (creativeOnly()) {
                lines.accept(Component.literal("Creative mode only · Infinite fuel & integrity"));
                lines.accept(Component.literal("Radius " + radius + " · Owner must remain in Creative"));
                lines.accept(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
                return;
            }
            lines.accept(Component.literal("Fuel " + fuel(stack) + "/" + CAPACITY));
            lines.accept(Component.literal("Ward Integrity " + integrity(stack) + "/" + strength));
            lines.accept(Component.literal("Radius " + radius + " · " + tier.period / 20 + "s per fuel"));
            if (stack.has(BROKEN)) lines.accept(Component.literal("Broken · Wait for recovery"));
            lines.accept(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
            lines.accept(Component.literal("Offhand lamp + shard · Use to fuel"));
            if (this != NETHERITE) lines.accept(Component.literal("Upgrade with " +
                    (this == BASE ? "a gold ingot" : this == GOLD ? "a diamond" : "a netherite ingot")));
        }
    }

    static final class Refit extends CustomRecipe {
        @Override public boolean matches(CraftingInput input, net.minecraft.world.level.Level level) {
            return !assemble(input).isEmpty();
        }
        @Override public ItemStack assemble(CraftingInput input) {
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
                server.isSingleplayerOwner(p.nameAndId()));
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
        PacketDistributor.sendToPlayer(p, new Policy(Settings.recharge == Settings.Recharge.AUTO, canEdit(p), Settings.shape == Zone.Shape.CUBE, session.id));
    }

    enum Cue { SYNC, OPEN, HIT, REFILL, CLOSE, EMPTY, BREAK, REMOVE, METER }
    // A stationary source uses entity zero and the block center as its identity.
    record View(int entity, Vec3 origin, int radius, int integrity, int strength, Vec3 normal, HumanoidArm arm, int cue, boolean cube, boolean belt, boolean protectedViewer)
            implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(id("view_v8"));
        @Override public Type<View> type() { return TYPE; }
    }

    private void network(RegisterPayloadHandlersEvent e) {
        var registrar=e.registrar("2");
        registrar.playToClient(Policy.TYPE, StreamCodec.composite(
                ByteBufCodecs.BOOL, Policy::auto, ByteBufCodecs.BOOL, Policy::editable, ByteBufCodecs.BOOL, Policy::cube,
                ByteBufCodecs.LONG, Policy::session, Policy::new));
        registrar.playToServer(SetRecharge.TYPE, Action.codec(1).map(SetRecharge::new, SetRecharge::action), (packet, ctx) -> {
            Action a = packet.action();
            if (!admit((ServerPlayer)ctx.player(), a, a.value()) || !canEdit((ServerPlayer)ctx.player())) return;
            boolean requested = a.value() == 1;
            if (requested != (Settings.recharge == Settings.Recharge.AUTO))
                Settings.save(requested ? Settings.Recharge.AUTO : Settings.Recharge.MANUAL, Settings.shape);
            sendPolicy((ServerPlayer)ctx.player());
        });
        registrar.playToServer(SetShape.TYPE, Action.codec(1).map(SetShape::new, SetShape::action), (packet, ctx) -> {
            Action a = packet.action();
            if (!admit((ServerPlayer)ctx.player(), a, a.value()) || !canEdit((ServerPlayer)ctx.player())) return;
            boolean requested = a.value() == 1;
            if (requested != (Settings.shape == Zone.Shape.CUBE))
                Settings.save(Settings.recharge, requested ? Zone.Shape.CUBE : Zone.Shape.DOME);
            sendPolicy((ServerPlayer)ctx.player());
        });
        registrar.playToServer(ReadPolicy.TYPE, StreamCodec.of((buf, value) -> {}, buf -> new ReadPolicy(RequestRules.empty(buf))), (packet, ctx) -> {
            if (packet.valid() && current((ServerPlayer)ctx.player()) && WARDS.allowRead((ServerPlayer)ctx.player())) sendPolicy((ServerPlayer)ctx.player());
        });
        
        registrar.playToClient(View.TYPE, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, View::entity, Vec3.STREAM_CODEC, View::origin,
                ByteBufCodecs.VAR_INT, View::radius, ByteBufCodecs.VAR_INT, View::integrity,
                ByteBufCodecs.VAR_INT, View::strength,
                Vec3.STREAM_CODEC, View::normal, HumanoidArm.STREAM_CODEC, View::arm,
                ByteBufCodecs.VAR_INT, View::cue, ByteBufCodecs.BOOL, View::cube,
                ByteBufCodecs.BOOL, View::belt, ByteBufCodecs.BOOL, View::protectedViewer, View::new));
        registrar.playToServer(Toggle.TYPE, Action.codec(8).map(Toggle::new, Toggle::action), (packet, ctx) -> {
            var player = (ServerPlayer)ctx.player();
            if (admit(player, packet.action(), player.getInventory().getSelectedSlot())) WARDS.toggle(player);
        });
    }
    private void onInitialize() {
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((LivingIncomingDamageEvent event)-> {
            if(!AttackGuard.allowDirected(event.getEntity(),event.getSource(),event.getAmount())) event.setCanceled(true);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event)-> {
            if(event.getEntity() instanceof ServerPlayer p){
                sessions.put(p.connection,new Session(java.util.concurrent.ThreadLocalRandom.current().nextLong()));
                sendPolicy(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event)->{
            if(event.getEntity() instanceof ServerPlayer p){
                sessions.remove(p.connection); WARDS.stop(p,Cue.REMOVE);
            }
        });
        bus.addListener((ServerStartingEvent e)->Settings.loadServer());
        bus.addListener((ServerStoppedEvent e)->{sessions.clear();WARDS.clear();});
        bus.addListener((ServerTickEvent.Post e)->WARDS.tick(e.getServer()));
        bus.addListener((OnDatapackSyncEvent e)->{
            if(e.getPlayer()==null){Settings.loadServer();e.getRelevantPlayers().forEach(WardLantern::sendPolicy);}
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e)->{
            var result=feedInHand(e.getEntity(),e.getHand());
            if(result!=InteractionResult.PASS){e.setCancellationResult(result);e.setCanceled(true);}
        });
    }
    private InteractionResult feedInHand(net.minecraft.world.entity.player.Player player,InteractionHand hand){
            var shard = player.getMainHandItem();
            var lamp = player.getOffhandItem();
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !shard.is(Items.AMETHYST_SHARD)
                    || !(lamp.getItem() instanceof Lamp)) return InteractionResult.PASS;
            if (fuel(lamp) >= CAPACITY) return InteractionResult.CONSUME;
            if (player instanceof ServerPlayer p && current(p) && Wards.eligible(p)) {
                shard.consume(1, p);
                feed(lamp);
                WARDS.recharged(p, lamp);
            }
            return InteractionResult.SUCCESS;
    }
}
