package dev.wardlantern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.*;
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
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import dev.wardlantern.RequestRules.Action;
import dev.wardlantern.RequestRules.Session;

@Mod("wardlantern")
public final class WardLantern {
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("wardlantern", path); }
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
    static DataComponentType<Integer> meter(String name,int maximum) {
        return DataComponentType.<Integer>builder().persistent(Codec.intRange(0,maximum))
            .networkSynchronized(ByteBufCodecs.VAR_INT).build();
    }
    static Lamp BASE,GOLD,DIAMOND,NETHERITE,CREATIVE;
    static BlockEntityType<Stand> STAND;
    static RecipeSerializer<Refit> REFIT;
    private static WardBlock BASE_BLOCK,GOLD_BLOCK,DIAMOND_BLOCK,NETHERITE_BLOCK,CREATIVE_BLOCK;
    static final Wards WARDS = new Wards();

    private static WardBlock block(){
        return new WardBlock(BlockBehaviour.Properties.of().strength(1.5f).noOcclusion()
            .sound(SoundType.LANTERN).lightLevel(state->state.getValue(WardBlock.LIT)?9:0));
    }
    private static Lamp lamp(WardBlock block,Tier tier){
        return new Lamp(block,new Item.Properties().stacksTo(1).component(CHARGE,CAPACITY),tier);
    }
    private void register(RegisterEvent event){
        event.register(Registries.DATA_COMPONENT_TYPE, id("charge"),()->CHARGE);
        event.register(Registries.DATA_COMPONENT_TYPE, id("wear"),()->WEAR);
        event.register(Registries.DATA_COMPONENT_TYPE, id("regen_ticks"),()->REGEN);
        event.register(Registries.DATA_COMPONENT_TYPE, id("elapsed"),()->ELAPSED);
        event.register(Registries.DATA_COMPONENT_TYPE, id("recover_at"),()->BROKEN);
        event.register(Registries.DATA_COMPONENT_TYPE, id("toggle_at"),()->NEXT);
        event.register(Registries.DATA_COMPONENT_TYPE, id("repair_tick"),()->REPAIR_TICK);
        event.register(Registries.BLOCK,id("ward_lantern"),()->BASE_BLOCK=block());
        event.register(Registries.BLOCK,id("iron_ward_lantern"),()->GOLD_BLOCK=block());
        event.register(Registries.BLOCK,id("diamond_ward_lantern"),()->DIAMOND_BLOCK=block());
        event.register(Registries.BLOCK,id("netherite_ward_lantern"),()->NETHERITE_BLOCK=block());
        event.register(Registries.BLOCK,id("creative_ward_lantern"),()->CREATIVE_BLOCK=block());
        event.register(Registries.ITEM,id("ward_lantern"),()->BASE=lamp(BASE_BLOCK,Tier.BASE));
        event.register(Registries.ITEM,id("iron_ward_lantern"),()->GOLD=lamp(GOLD_BLOCK,Tier.GOLD));
        event.register(Registries.ITEM,id("diamond_ward_lantern"),()->DIAMOND=lamp(DIAMOND_BLOCK,Tier.DIAMOND));
        event.register(Registries.ITEM,id("netherite_ward_lantern"),()->NETHERITE=lamp(NETHERITE_BLOCK,Tier.NETHERITE));
        event.register(Registries.ITEM,id("creative_ward_lantern"),()->CREATIVE=lamp(CREATIVE_BLOCK,Tier.NETHERITE));
        event.register(Registries.BLOCK_ENTITY_TYPE,id("stand"),()->STAND=BlockEntityType.Builder.of(Stand::new,BASE_BLOCK,GOLD_BLOCK,DIAMOND_BLOCK,NETHERITE_BLOCK,CREATIVE_BLOCK).build(null));
        event.register(Registries.RECIPE_SERIALIZER,id("refit"),()->REFIT=new SimpleCraftingRecipeSerializer<>(Refit::new));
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
        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx,
                                               List<Component> lines, TooltipFlag flag) {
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
        Refit(CraftingBookCategory category){ super(category); }
        @Override public boolean canCraftInDimensions(int w,int h){return w*h>=2;}
        @Override public boolean matches(CraftingInput input, net.minecraft.world.level.Level level) {
            return !assemble(input,level.registryAccess()).isEmpty();
        }
        @Override public ItemStack assemble(CraftingInput input,net.minecraft.core.HolderLookup.Provider registries) {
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
                && p.serverLevel().getServer().getPlayerList().getPlayer(p.getUUID()) == p;
    }

    static boolean canEdit(ServerPlayer p) {
        var server = p.serverLevel().getServer();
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
        PacketDistributor.sendToPlayer(p, new Policy(Settings.recharge == Settings.Recharge.AUTO, canEdit(p), Settings.shape == Zone.Shape.CUBE, session.id));
    }

    enum Cue { SYNC, OPEN, HIT, REFILL, CLOSE, EMPTY, BREAK, REMOVE, METER }
    // A stationary source uses entity zero and the block center as its identity.
    record View(int entity, Vec3 origin, int radius, int integrity, int strength, Vec3 normal, HumanoidArm arm, int cue, boolean cube, boolean belt, boolean protectedViewer)
            implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(id("view_v8"));
        @Override public Type<View> type() { return TYPE; }
    }

    public WardLantern(IEventBus modBus) {
        modBus.addListener(this::register);
        modBus.addListener(this::payloads);
        modBus.addListener(this::creativeTab);
        NeoForge.EVENT_BUS.addListener(this::incomingDamage);
        NeoForge.EVENT_BUS.addListener(BlastShield::detonate);
        NeoForge.EVENT_BUS.addListener(this::spawnerPosition);
        NeoForge.EVENT_BUS.addListener(this::useItem);
        NeoForge.EVENT_BUS.addListener(this::starting);
        NeoForge.EVENT_BUS.addListener(this::stopped);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::login);
        NeoForge.EVENT_BUS.addListener(this::logout);
    }
    private void spawnerPosition(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck event){
        if(net.minecraft.world.entity.MobSpawnType.isSpawner(event.getSpawnType()) &&
                event.getLevel() instanceof net.minecraft.server.level.ServerLevel level &&
                Barrier.blocked(level,event.getEntity()))
            event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
    }
    private void creativeTab(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)){
            event.accept(BASE);event.accept(GOLD);event.accept(DIAMOND);event.accept(NETHERITE);event.accept(CREATIVE);
        }
    }
    private void incomingDamage(LivingIncomingDamageEvent event){
        if(event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel level
                && !AttackGuard.allowDirected(event.getEntity(),event.getSource(),event.getAmount())) event.setCanceled(true);
    }
    private void useItem(PlayerInteractEvent.RightClickItem event){
        var player=event.getEntity();
        var shard=player.getMainHandItem();
        var lamp=player.getOffhandItem();
        if(event.getHand()!=InteractionHand.MAIN_HAND || player.isSpectator() || !shard.is(Items.AMETHYST_SHARD) || !(lamp.getItem() instanceof Lamp))return;
        if(fuel(lamp)<CAPACITY && player instanceof ServerPlayer p && current(p)&&Wards.eligible(p)){
            shard.consume(1,p);feed(lamp);WARDS.recharged(p,lamp);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
    private void starting(ServerStartingEvent event){Settings.loadServer();}
    private void stopped(ServerStoppedEvent event){sessions.clear();WARDS.clear();}
    private void tick(ServerTickEvent.Post event){WARDS.tick(event.getServer());}
    private void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            sessions.put(p.connection,new Session(java.util.concurrent.ThreadLocalRandom.current().nextLong()));sendPolicy(p);
        }
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){sessions.remove(p.connection);WARDS.stop(p,Cue.REMOVE);}
    }
    private static void writeVec(RegistryFriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static Vec3 readVec(RegistryFriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static final StreamCodec<RegistryFriendlyByteBuf,View> VIEW_CODEC=StreamCodec.of((b,v)->{
        b.writeVarInt(v.entity());writeVec(b,v.origin());b.writeVarInt(v.radius());b.writeVarInt(v.integrity());b.writeVarInt(v.strength());
        writeVec(b,v.normal());b.writeEnum(v.arm());b.writeVarInt(v.cue());b.writeBoolean(v.cube());b.writeBoolean(v.belt());b.writeBoolean(v.protectedViewer());
    },b->new View(b.readVarInt(),readVec(b),b.readVarInt(),b.readVarInt(),b.readVarInt(),readVec(b),b.readEnum(HumanoidArm.class),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean()));
    private void payloads(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("2");
        registrar.playToClient(Policy.TYPE,StreamCodec.composite(
            ByteBufCodecs.BOOL,Policy::auto,ByteBufCodecs.BOOL,Policy::editable,ByteBufCodecs.BOOL,Policy::cube,ByteBufCodecs.VAR_LONG,Policy::session,Policy::new),
            (v,c)->WardClient.receivePolicy(v));
        registrar.playToClient(View.TYPE,VIEW_CODEC,(v,c)->WardClient.receiveView(v));
        registrar.playToServer(ReadPolicy.TYPE,StreamCodec.of((b,v)->{},b->new ReadPolicy(RequestRules.empty(b))),(packet,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&packet.valid()&&current(p)&&WARDS.allowRead(p)) sendPolicy(p);
        });
        registrar.playToServer(Toggle.TYPE,Action.codec(8).map(Toggle::new,Toggle::action),(packet,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&admit(p,packet.action(),p.getInventory().selected))WARDS.toggle(p);
        });
        registrar.playToServer(SetRecharge.TYPE,Action.codec(1).map(SetRecharge::new,SetRecharge::action),(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p))return;
            Action a=packet.action();
            if(!admit(p,a,a.value())||!canEdit(p))return;
            Settings.save(a.value()==1?Settings.Recharge.AUTO:Settings.Recharge.MANUAL,Settings.shape);sendPolicy(p);
        });
        registrar.playToServer(SetShape.TYPE,Action.codec(1).map(SetShape::new,SetShape::action),(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p))return;
            Action a=packet.action();
            if(!admit(p,a,a.value())||!canEdit(p))return;
            Settings.save(Settings.recharge,a.value()==1?Zone.Shape.CUBE:Zone.Shape.DOME);sendPolicy(p);
        });
    }
}
