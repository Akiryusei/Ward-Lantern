package dev.wardlantern;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;
import java.util.function.Supplier;

@Mod(WardLantern.MODID)
public final class WardLantern {
    static final String MODID = "wardlantern";
    static ResourceLocation id(String path) { return new ResourceLocation(MODID,path); }
    static final int CAPACITY=120, REFILL=40, RECOVERY=200;
    static final WardData.Key<Integer> CHARGE = new WardData.Key<>("charge",CAPACITY),
            WEAR = new WardData.Key<>("wear",0), REGEN=new WardData.Key<>("regen_ticks",0),
            ELAPSED=new WardData.Key<>("elapsed",0);
    static final WardData.Key<Long> BROKEN=new WardData.Key<>("recover_at",0L), NEXT=new WardData.Key<>("toggle_at",0L),
            REPAIR_TICK=new WardData.Key<>("repair_tick",0L);
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,MODID);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,MODID);
    static final DeferredRegister<BlockEntityType<?>> STANDS=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,MODID);
    static final DeferredRegister<RecipeSerializer<?>> RECIPES=DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS,MODID);
    static Lamp BASE,GOLD,DIAMOND,NETHERITE,CREATIVE;
    static BlockEntityType<Stand> STAND;
    static RecipeSerializer<Refit> REFIT;
    private static RegistryObject<Block> block(String name) {
        return BLOCKS.register(name,()->new WardBlock(BlockBehaviour.Properties.of().strength(1.5f)
                .noOcclusion().sound(SoundType.LANTERN).lightLevel(state->state.getValue(WardBlock.LIT)?9:0)));
    }
    private static final RegistryObject<Block> B0=block("ward_lantern"),B1=block("iron_ward_lantern"),
            B2=block("diamond_ward_lantern"),B3=block("netherite_ward_lantern"),B4=block("creative_ward_lantern");
    private static Lamp lamp(RegistryObject<Block> b,Tier tier){return new Lamp((WardBlock)b.get(),new Item.Properties().stacksTo(1),tier);}
    static {
        ITEMS.register("ward_lantern",()->BASE=lamp(B0,Tier.BASE));
        ITEMS.register("iron_ward_lantern",()->GOLD=lamp(B1,Tier.GOLD));
        ITEMS.register("diamond_ward_lantern",()->DIAMOND=lamp(B2,Tier.DIAMOND));
        ITEMS.register("netherite_ward_lantern",()->NETHERITE=lamp(B3,Tier.NETHERITE));
        ITEMS.register("creative_ward_lantern",()->CREATIVE=lamp(B4,Tier.NETHERITE));
        STANDS.register("stand",()->STAND=BlockEntityType.Builder.of(Stand::new,B0.get(),B1.get(),B2.get(),B3.get(),B4.get()).build(null));
        RECIPES.register("refit",()->REFIT=new SimpleCraftingRecipeSerializer<>(Refit::new));
    }
    static final Wards WARDS=new Wards();
    private static final Map<ServerGamePacketListenerImpl,RequestRules.Session> sessions=new IdentityHashMap<>();
    static Vec3 center(Vec3 p){return p.add(0,1,0);}
    static boolean creativeLamp(ItemStack s){return CREATIVE!=null&&s.is(CREATIVE);}
    static boolean creativeAuthorized(ServerPlayer p){return p!=null&&RequestRules.mayUseInfinite(current(p),Wards.eligible(p),p.isCreative());}
    static boolean current(ServerPlayer p){
        return p.connection!=null&&p.connection.connection.isConnected()&&p.server.getPlayerList().getPlayer(p.getUUID())==p;
    }
    static boolean canEdit(ServerPlayer p){
        var server=p.server;
        return RequestRules.editable(current(p),server.isDedicatedServer(),server.isPublished(),server.isSingleplayerOwner(p.getGameProfile()));
    }
    static int fuel(ItemStack s){return creativeLamp(s)?CAPACITY:Math.max(0,Math.min(CAPACITY,WardData.get(s,CHARGE,CAPACITY)));}
    static int integrity(ItemStack s){
        if(creativeLamp(s)) return CREATIVE.strength;
        if(WardData.has(s,BROKEN)) return 0;
        return Math.max(0,((Lamp)s.getItem()).strength-WardData.get(s,WEAR,0));
    }
    static void feed(ItemStack s){if(!creativeLamp(s))WardData.set(s,CHARGE,Math.min(CAPACITY,fuel(s)+REFILL));}
    public static void inventoryClick(ServerPlayer p,boolean before){WARDS.inventoryClick(p,before);}
    public static final class Lamp extends BlockItem {
        final Tier tier; final int radius,strength;
        Lamp(WardBlock b,Properties props,Tier t){super(b,props);tier=t;radius=t.radius;strength=t.strength;}
        boolean creativeOnly(){return this==CREATIVE;}
        @Override public InteractionResult place(BlockPlaceContext ctx){
            if(creativeOnly()&&(ctx.getPlayer()==null||!ctx.getPlayer().isCreative()||
                    ctx.getPlayer() instanceof ServerPlayer p&&!creativeAuthorized(p)))return InteractionResult.FAIL;
            return super.place(ctx);
        }
        @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack,ItemStack newStack,boolean slotChanged){
            // Fuel/repair NBT synchronization is not a new held item.
            return slotChanged || oldStack.getItem()!=newStack.getItem();
        }
        @Override public boolean isBarVisible(ItemStack s){return !creativeOnly();}
        @Override public int getBarWidth(ItemStack s){return Math.round(13f*fuel(s)/CAPACITY);}
        @Override public int getBarColor(ItemStack s){return fuel(s)<=10?0xffaf54:0xb496ff;}
        @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flags){
            if(creativeOnly()){lines.add(Component.literal("Creative mode only · Infinite fuel & integrity"));lines.add(Component.literal("Radius "+radius+" · Owner must remain in Creative"));}
            else {lines.add(Component.literal("Fuel "+fuel(s)+"/"+CAPACITY));lines.add(Component.literal("Ward Integrity "+integrity(s)+"/"+strength));lines.add(Component.literal("Radius "+radius+" · "+tier.period/20+"s per fuel"));if(WardData.has(s,BROKEN))lines.add(Component.literal("Broken · Wait for recovery"));lines.add(Component.literal("Offhand lamp + shard · Use to fuel"));}
            lines.add(Component.translatable("wardlantern.toggle",Component.keybind("key.wardlantern.toggle")));
        }
    }
    static final class Refit extends CustomRecipe {
        Refit(ResourceLocation id,CraftingBookCategory category){super(id,category);}
        @Override public boolean matches(CraftingContainer in,Level level){return !assemble(in,level.registryAccess()).isEmpty();}
        @Override public ItemStack assemble(CraftingContainer in,RegistryAccess access){
            ItemStack source=ItemStack.EMPTY; Item material=Items.AIR;int count=0;
            for(int i=0;i<in.getContainerSize();i++){var s=in.getItem(i);if(s.isEmpty())continue;++count;
                if(s.getItem() instanceof Lamp)source=s;else material=s.getItem();}
            if(count!=2||source.isEmpty()||creativeLamp(source))return ItemStack.EMPTY;
            Lamp next=source.is(BASE)&&material==Items.GOLD_INGOT?GOLD:
                    source.is(GOLD)&&material==Items.DIAMOND?DIAMOND:source.is(DIAMOND)&&material==Items.NETHERITE_INGOT?NETHERITE:null;
            if(next!=null){var result=new ItemStack(next);if(source.hasTag())result.setTag(source.getTag().copy());return result;}
            if(material!=Items.AMETHYST_SHARD||fuel(source)>=CAPACITY)return ItemStack.EMPTY;
            var result=source.copyWithCount(1);feed(result);return result;
        }
        @Override public boolean canCraftInDimensions(int w,int h){return w*h>=2;}
        @Override public RecipeSerializer<?> getSerializer(){return REFIT;}
    }

    enum Cue {SYNC,OPEN,HIT,REFILL,CLOSE,EMPTY,BREAK,REMOVE}
    record View(int entity,Vec3 origin,int radius,int integrity,int strength,Vec3 normal,HumanoidArm arm,int cue,boolean cube,boolean belt,boolean protectedViewer){}
    record Policy(boolean auto,boolean editable,boolean cube,long session){}
    record Request(int command,RequestRules.Action action){}
    record ReadPolicy(boolean valid){}
    static final String PROTOCOL="ward-1.20.1-v1";
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(id("main"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
    static boolean admit(ServerPlayer p,RequestRules.Action a,int expected){var s=sessions.get(p.connection);return s!=null&&current(p)&&s.accept(a,expected);}
    static void sendView(ServerPlayer p,View v){NET.send(PacketDistributor.PLAYER.with(()->p),v);}
    static void sendPolicy(ServerPlayer p){var s=sessions.get(p.connection);if(s!=null)NET.send(PacketDistributor.PLAYER.with(()->p),
            new Policy(Settings.recharge==Settings.Recharge.AUTO,canEdit(p),Settings.shape==Zone.Shape.CUBE,s.id));}
    static void request(int command,RequestRules.Action a){NET.sendToServer(new Request(command,a));}
    static void queryPolicy(){NET.sendToServer(new ReadPolicy(true));}
    private static void writeVec(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
    private static Vec3 readVec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void registerPackets(){
        NET.registerMessage(0, Request.class,(m,b)->{b.writeByte(m.command());b.writeLong(m.action().session());b.writeLong(m.action().sequence());b.writeByte(m.action().value());},
            b->{if(b.readableBytes()!=18){b.skipBytes(b.readableBytes());return new Request(-1,new RequestRules.Action(0,0,-1));}
                int cmd=b.readUnsignedByte();long session=b.readLong(),seq=b.readLong();int value=b.readUnsignedByte();
                return new Request(cmd<=2&&value<=(cmd==0?8:1)?cmd:-1,new RequestRules.Action(session,seq,value));},
            (m,ctx)->{var c=ctx.get();c.enqueueWork(()->{
                var p=c.getSender();if(p==null||m.command()<0)return;
                if(m.command()==0){if(admit(p,m.action(),p.getInventory().selected))WARDS.toggle(p);}
                else if(admit(p,m.action(),m.action().value())&&canEdit(p)){
                    boolean value=m.action().value()==1;
                    if(m.command()==1)Settings.save(value?Settings.Recharge.AUTO:Settings.Recharge.MANUAL,Settings.shape);
                    if(m.command()==2)Settings.save(Settings.recharge,value?Zone.Shape.CUBE:Zone.Shape.DOME);
                    sendPolicy(p);
                }
            });c.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(1,ReadPolicy.class,(m,b)->{},b->{boolean valid=!b.isReadable();b.skipBytes(b.readableBytes());return new ReadPolicy(valid);},
            (m,ctx)->{var c=ctx.get();c.enqueueWork(()->{var p=c.getSender();if(m.valid()&&p!=null&&current(p)&&WARDS.allowRead(p))sendPolicy(p);});c.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2,Policy.class,(m,b)->{b.writeBoolean(m.auto());b.writeBoolean(m.editable());b.writeBoolean(m.cube());b.writeLong(m.session());},
            b->new Policy(b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readLong()),
            (m,ctx)->{var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WardClient.receivePolicy(m)));c.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3,View.class,(v,b)->{b.writeVarInt(v.entity());writeVec(b,v.origin());b.writeVarInt(v.radius());b.writeVarInt(v.integrity());b.writeVarInt(v.strength());writeVec(b,v.normal());b.writeEnum(v.arm());b.writeVarInt(v.cue());b.writeBoolean(v.cube());b.writeBoolean(v.belt());b.writeBoolean(v.protectedViewer());},
            b->new View(b.readVarInt(),readVec(b),b.readVarInt(),b.readVarInt(),b.readVarInt(),readVec(b),b.readEnum(HumanoidArm.class),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean()),
            (m,ctx)->{var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WardClient.receive(m)));c.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public WardLantern(){
        IEventBus mod=FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(mod);ITEMS.register(mod);STANDS.register(mod);RECIPES.register(mod);
        mod.addListener(this::tabs);
        registerPackets();
        IEventBus game=MinecraftForge.EVENT_BUS;
        game.addListener(this::start);game.addListener(this::stop);game.addListener(this::tick);
        game.addListener(this::join);game.addListener(this::leave);game.addListener(this::item);
        game.addListener(this::explosion);game.addListener(this::spawn);game.addListener(this::attack);game.addListener(this::follow);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WardClient.init(mod,game));
    }
    private void tabs(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS){e.accept(BASE);e.accept(GOLD);e.accept(DIAMOND);e.accept(NETHERITE);e.accept(CREATIVE);}
    }
    private void start(ServerStartingEvent e){Settings.loadServer();}
    private void stop(ServerStoppedEvent e){sessions.clear();WARDS.clear();}
    private void tick(TickEvent.ServerTickEvent e){if(e.phase==TickEvent.Phase.END)WARDS.tick(e.getServer());}
    private void join(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){sessions.put(p.connection,new RequestRules.Session(java.util.concurrent.ThreadLocalRandom.current().nextLong()));sendPolicy(p);}
    }
    private void leave(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){sessions.remove(p.connection);WARDS.stop(p,Cue.REMOVE);}
    }
    private void explosion(net.minecraftforge.event.level.ExplosionEvent.Detonate e){
        if(!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel level))return;
        var blast=e.getExplosion();
        var shield=BlastShield.begin(level,blast.getPosition(),((dev.wardlantern.mixin.ExplosionAccess)blast).wardlantern$radius());
        var blocks=e.getAffectedBlocks();
        var remaining=shield.blocks(blocks);
        if(remaining!=blocks){blocks.clear();blocks.addAll(remaining);}
        e.getAffectedEntities().removeIf(target->!target.ignoreExplosion()&&shield.protects(target));
    }
    private void spawn(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn e){
        if(Barrier.blocked(e.getLevel().getLevel(),(net.minecraft.world.entity.Mob)e.getEntity()))e.setSpawnCancelled(true);
    }
    private void attack(net.minecraftforge.event.entity.living.LivingAttackEvent e){
        if(!AttackGuard.allowDirected(e.getEntity(),e.getSource(),e.getAmount()))e.setCanceled(true);
    }
    private void follow(TickEvent.PlayerTickEvent e){if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p)Barrier.follow(p);}
    private void item(PlayerInteractEvent.RightClickItem e){
        var p=e.getEntity();var shard=p.getMainHandItem();var lamp=p.getOffhandItem();
        if(e.getHand()!=InteractionHand.MAIN_HAND||p.isSpectator()||!shard.is(Items.AMETHYST_SHARD)||!(lamp.getItem() instanceof Lamp)||creativeLamp(lamp))return;
        if(fuel(lamp)<CAPACITY&&p instanceof ServerPlayer sp&&current(sp)&&Wards.eligible(sp)){
            if(!p.isCreative())shard.shrink(1);feed(lamp);WARDS.recharged(sp,lamp);
        }
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level().isClientSide));e.setCanceled(true);
    }
}
