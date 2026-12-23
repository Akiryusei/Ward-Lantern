package dev.wardlantern;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;
import dev.wardlantern.RequestRules.Action;
import dev.wardlantern.RequestRules.Session;

public final class WardLantern implements ModInitializer {
    static ResourceLocation id(String path) { return new ResourceLocation("wardlantern", path); }
    static final int CAPACITY = 120, REFILL = 40, RECOVERY = 200;
    static final WardData.Key<Integer> CHARGE = new WardData.Key<>("charge",CAPACITY),
       WEAR = new WardData.Key<>("wear",0), REGEN = new WardData.Key<>("regen_ticks",0),
       ELAPSED = new WardData.Key<>("elapsed",0);
    static final WardData.Key<Long> BROKEN = new WardData.Key<>("recover_at",0L),
       NEXT = new WardData.Key<>("toggle_at",0L), REPAIR_TICK = new WardData.Key<>("repair_tick",0L);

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
        var block = Registry.register(BuiltInRegistries.BLOCK, blockKey, new WardBlock(BlockBehaviour.Properties.of()
                .strength(1.5f).noOcclusion().sound(SoundType.LANTERN).lightLevel(s -> s.getValue(WardBlock.LIT) ? 9 : 0)));
        var key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, new Lamp(block, new Item.Properties()
                .stacksTo(1), tier));
    }

    public static void inventoryClick(ServerPlayer player, boolean before) {
        WARDS.inventoryClick(player, before);
    }

    static Vec3 center(Vec3 feet) { return feet.add(0, 1, 0); }
    static boolean creativeLamp(ItemStack stack) { return stack.is(CREATIVE); }
    static boolean creativeAuthorized(ServerPlayer p) {
        return p != null && RequestRules.mayUseInfinite(current(p), Wards.eligible(p), p.isCreative());
    }
    static int fuel(ItemStack stack) { return creativeLamp(stack) ? CAPACITY : WardData.get(stack, CHARGE, CAPACITY); }
    static int integrity(ItemStack stack) {
        if (creativeLamp(stack)) return CREATIVE.strength;
        if (WardData.has(stack, BROKEN)) return 0;
        return Math.max(0, ((Lamp)stack.getItem()).strength - WardData.get(stack, WEAR, 0));
    }
    static void feed(ItemStack stack) { if (!creativeLamp(stack)) WardData.set(stack, CHARGE, Math.min(CAPACITY, fuel(stack) + REFILL)); }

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
        @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> list, TooltipFlag flag) {
            Consumer<Component> lines=list::add;
            if (creativeOnly()) {
                lines.accept(Component.literal("Creative mode only · Infinite fuel & integrity"));
                lines.accept(Component.literal("Radius " + radius + " · Owner must remain in Creative"));
                lines.accept(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
                return;
            }
            lines.accept(Component.literal("Fuel " + fuel(stack) + "/" + CAPACITY));
            lines.accept(Component.literal("Ward Integrity " + integrity(stack) + "/" + strength));
            lines.accept(Component.literal("Radius " + radius + " · " + tier.period / 20 + "s per fuel"));
            if (WardData.has(stack, BROKEN)) lines.accept(Component.literal("Broken · Wait for recovery"));
            lines.accept(Component.translatable("wardlantern.toggle", Component.keybind("key.wardlantern.toggle")));
            lines.accept(Component.literal("Offhand lamp + shard · Use to fuel"));
            if (this != NETHERITE) lines.accept(Component.literal("Upgrade with " +
                    (this == BASE ? "a gold ingot" : this == GOLD ? "a diamond" : "a netherite ingot")));
        }
    }

    static ItemStack transmute(ItemStack source,Lamp lamp) {
        var result=new ItemStack(lamp);
        if(source.hasTag())result.setTag(source.getTag().copy());
        return result;
    }

    static final class Refit extends CustomRecipe {
        Refit(ResourceLocation id,CraftingBookCategory category){super(id,category);}
        @Override public boolean matches(CraftingContainer input, net.minecraft.world.level.Level level) {
            return !assemble(input,null).isEmpty();
        }
        @Override public ItemStack assemble(CraftingContainer input,net.minecraft.core.RegistryAccess access) {
            int count=0; ItemStack source=ItemStack.EMPTY; Item material=Items.AIR;
            for(int i=0;i<input.getContainerSize();i++) {
                var stack=input.getItem(i);
                if(stack.isEmpty())continue;
                count++;
                if(stack.getItem() instanceof Lamp)source=stack;
                else material=stack.getItem();
            }
            if(count!=2 || source.isEmpty()||creativeLamp(source))return ItemStack.EMPTY;
            if(source.is(BASE)&&material==Items.GOLD_INGOT)return transmute(source,GOLD);
            if(source.is(GOLD)&&material==Items.DIAMOND)return transmute(source,DIAMOND);
            if(source.is(DIAMOND)&&material==Items.NETHERITE_INGOT)return transmute(source,NETHERITE);
            if(material!=Items.AMETHYST_SHARD||fuel(source)>=CAPACITY)return ItemStack.EMPTY;
            var result=source.copyWithCount(1);feed(result);return result;
        }
        @Override public boolean canCraftInDimensions(int w,int h){return w*h>=2;}
        @Override public RecipeSerializer<?> getSerializer(){return REFIT;}
    }

    static final ResourceLocation TOGGLE=id("toggle_v2"), READ_POLICY=id("read_policy"),
        POLICY=id("policy_v6"), SET_RECHARGE=id("set_recharge_v2"), SET_SHAPE=id("set_shape_v2"), VIEW=id("view_v8");
    record Policy(boolean auto,boolean editable,boolean cube,long session){}
    static FriendlyByteBuf actionBuf(RequestRules.Action a) {
       var b=PacketByteBufs.create();RequestRules.encode(b,a);return b;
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
        Session session=sessions.get(p.connection);
        if(session==null || !ServerPlayNetworking.canSend(p,POLICY))return;
        var b=PacketByteBufs.create();
        b.writeBoolean(Settings.recharge==Settings.Recharge.AUTO);
        b.writeBoolean(canEdit(p));b.writeBoolean(Settings.shape==Zone.Shape.CUBE);b.writeLong(session.id);
        ServerPlayNetworking.send(p,POLICY,b);
    }

    enum Cue { SYNC, OPEN, HIT, REFILL, CLOSE, EMPTY, BREAK, REMOVE }
    record View(int entity,Vec3 origin,int radius,int integrity,int strength,Vec3 normal,HumanoidArm arm,int cue,boolean cube,boolean belt,boolean protectedViewer) {}
    static void vec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    static void sendView(ServerPlayer p,View v){
        if(!ServerPlayNetworking.canSend(p,VIEW))return;
        var b=PacketByteBufs.create();b.writeVarInt(v.entity);vec(b,v.origin);b.writeVarInt(v.radius);
        b.writeVarInt(v.integrity);b.writeVarInt(v.strength);vec(b,v.normal);b.writeEnum(v.arm);
        b.writeVarInt(v.cue);b.writeBoolean(v.cube);b.writeBoolean(v.belt);b.writeBoolean(v.protectedViewer);
        ServerPlayNetworking.send(p,VIEW,b);
    }
    static View readView(FriendlyByteBuf b){
        return new View(b.readVarInt(),vec(b),b.readVarInt(),b.readVarInt(),b.readVarInt(),vec(b),b.readEnum(HumanoidArm.class),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean());
    }
    @Override public void onInitialize(){
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(AttackGuard::allowDirected);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(e->e.addAfter(Items.SOUL_LANTERN,BASE,GOLD,DIAMOND,NETHERITE,CREATIVE));
        ServerPlayNetworking.registerGlobalReceiver(TOGGLE,(server,p,handler,b,response)->{
            var a=RequestRules.decode(b,8);
            server.execute(()->{if(admit(p,a,p.getInventory().selected))WARDS.toggle(p);});
        });
        ServerPlayNetworking.registerGlobalReceiver(SET_RECHARGE,(server,p,handler,b,response)->{
            var a=RequestRules.decode(b,1);
            server.execute(()->{
                if(!admit(p,a,a.value())||!canEdit(p))return;
                var r=a.value()==1?Settings.Recharge.AUTO:Settings.Recharge.MANUAL;
                if(r!=Settings.recharge)Settings.save(r,Settings.shape);sendPolicy(p);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(SET_SHAPE,(server,p,handler,b,response)->{
            var a=RequestRules.decode(b,1);
            server.execute(()->{
                if(!admit(p,a,a.value())||!canEdit(p))return;
                var shape=a.value()==1?Zone.Shape.CUBE:Zone.Shape.DOME;
                if(shape!=Settings.shape)Settings.save(Settings.recharge,shape);sendPolicy(p);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(READ_POLICY,(server,p,handler,b,response)->{
            boolean ok=RequestRules.empty(b);
            server.execute(()->{if(ok&&current(p)&&WARDS.allowRead(p))sendPolicy(p);});
        });
        ServerPlayConnectionEvents.JOIN.register((h,sender,server)->{
            sessions.put(h,new Session(java.util.concurrent.ThreadLocalRandom.current().nextLong()));sendPolicy(h.player);
        });
        UseItemCallback.EVENT.register((player,world,hand)->{
            var shard=player.getMainHandItem();var lamp=player.getOffhandItem();
            if(hand!=InteractionHand.MAIN_HAND||player.isSpectator()||!shard.is(Items.AMETHYST_SHARD)||!(lamp.getItem() instanceof Lamp))
                return InteractionResultHolder.pass(player.getItemInHand(hand));
            if(fuel(lamp)>=CAPACITY)return InteractionResultHolder.consume(shard);
            if(player instanceof ServerPlayer p&&current(p)&&Wards.eligible(p)){
                if(!p.getAbilities().instabuild)shard.shrink(1);feed(lamp);WARDS.recharged(p,lamp);
            }
            return InteractionResultHolder.success(shard);
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server->Settings.loadServer());
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server,resources,success)->{
            if(success){Settings.loadServer();server.getPlayerList().getPlayers().forEach(WardLantern::sendPolicy);}
        });
        ServerTickEvents.END_SERVER_TICK.register(WARDS::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((h,server)->{sessions.remove(h);WARDS.stop(h.player,Cue.REMOVE);});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{sessions.clear();WARDS.clear();});
    }
}
