package dev.wardlantern;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import static dev.wardlantern.WardLantern.*;

final class WardBlock extends LanternBlock implements EntityBlock {
    static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
    WardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Stand(pos, state); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide() || type != STAND) return null;
        return (world, pos, s, entity) -> ((Stand)entity).tick((ServerLevel)world);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity owner, ItemStack stack) {
        super.setPlacedBy(level, pos, state, owner, stack);
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof Stand stand) {
            if (owner instanceof ServerPlayer p) WARDS.placed(p, stack);
            stand.setComponents(net.minecraft.core.component.DataComponentMap.EMPTY);
            stand.stack = stack.copyWithCount(1);
            if (stand.creativeOnly()) stand.assignOwner(owner instanceof ServerPlayer p ? p : null);
            stand.sync();
        }
    }

    // One drop path for mining and support loss. No second inventory spill on removal.
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Stand stand)
            return stand.creativeOnly() ? List.of() : List.of(stand.snapshot());
        return List.of();
    }

    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
        return level.getBlockEntity(pos) instanceof Stand stand ? stand.snapshot() : ItemStack.EMPTY;
    }

    // Vanilla supplies the actual target and hand. Keep its crouch/place behavior,
    // and independently validate the server-side interaction before touching the ward.
    private static boolean canUse(ServerPlayer p, Level level, BlockPos pos, BlockHitResult hit) {
        if (!RequestRules.useBlock(current(p) && Wards.eligible(p), level == p.level(),
                p.isWithinBlockInteractionRange(pos, ServerPlayer.BLOCK_INTERACTION_DISTANCE_VERIFICATION_BUFFER),
                p.mayInteract(p.level(), pos))) return false;
        // Match the outline (not a full block collision cube): lanterns have small
        // selectable shapes. Extend slightly through the reported surface to avoid
        // floating point ambiguity at an exact face. An intervening wall wins.
        var eye = p.getEyePosition();
        var delta = hit.getLocation().subtract(eye);
        double reach = p.blockInteractionRange() + ServerPlayer.BLOCK_INTERACTION_DISTANCE_VERIFICATION_BUFFER;
        if (!(delta.lengthSqr() > 0 && delta.lengthSqr() <= reach * reach)) return false;
        var seen = level.clip(new ClipContext(eye, hit.getLocation().add(delta.normalize().scale(.0001)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return seen.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && seen.getBlockPos().equals(pos);
    }

    private static void interact(ServerPlayer p, Level level, BlockPos pos, BlockHitResult hit,
                                 InteractionHand hand) {
        if (!canUse(p, level, pos, hit) || !(level.getBlockEntity(pos) instanceof Stand stand)) return;
        // Shards in either hand have first refusal, including a full lantern.
        // Consume only the server's actual shard stack, never the clicked sword/block.
        var shard = p.getItemInHand(hand);
        if (!shard.is(Items.AMETHYST_SHARD)) {
            var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            shard = p.getItemInHand(other);
        }
        if (shard.is(Items.AMETHYST_SHARD)) {
            if (!stand.creativeOnly() && fuel(stand.stack) < CAPACITY) {
                shard.consume(1, p);
                feed(stand.stack);
                if (stand.field != null) stand.field.send(Cue.REFILL, net.minecraft.world.phys.Vec3.ZERO);
                else Wards.meterEvent(p.level(), null, stand, stand.stack);
                Wards.sound(p.level(), stand.origin(), Cue.REFILL);
                stand.sync();
            }
            return;
        }
        stand.toggle(p);
    }

    @Override protected InteractionResult useItemOn(ItemStack item, BlockState state, Level level, BlockPos pos,
                                                    Player player, InteractionHand hand, BlockHitResult hit) {
        // Ordinary click prioritizes the lantern, no matter what the hand holds.
        // Crouch plus an item bypasses block use in vanilla, allowing adjacent placement.
        if (player instanceof ServerPlayer p) interact(p, level, pos, hit, hand);
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) interact(p, level, pos, hit, InteractionHand.MAIN_HAND);
        return InteractionResult.SUCCESS;
    }
}
