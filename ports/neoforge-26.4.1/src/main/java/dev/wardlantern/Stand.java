package dev.wardlantern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.WardLantern.*;

final class Stand extends BlockEntity {
    ItemStack stack;
    Wards.Field field;
    private boolean enabled;
    private java.util.UUID creativeOwner;

    boolean creativeOnly() { return getBlockState().getBlock().asItem() == CREATIVE; }

    void assignOwner(ServerPlayer player) {
        if (!creativeOnly()) return;
        creativeOwner = creativeAuthorized(player) ? player.getUUID() : null;
        if (field != null) field.finish(Cue.REMOVE);
        disable();
    }

    boolean creativeOwnerValid(ServerLevel world) {
        if (creativeOwner == null) return false;
        var owner = world.getServer().getPlayerList().getPlayer(creativeOwner);
        return creativeAuthorized(owner) && owner.level() == world;
    }

    Stand(BlockPos pos, BlockState state) {
        super(STAND, pos, state);
        stack = new ItemStack(state.getBlock());
        stack.set(CHARGE, 0);
    }

    Vec3 origin() { return Vec3.atCenterOf(getBlockPos()); }

    int syncedFuel = -1, syncedIntegrity = -1;

    void disable() {
        enabled = false;
        field = null;
        sync();
    }

    void sync() {
        setChanged();
        if (level instanceof ServerLevel world) {
            var state = getBlockState();
            if (state.getValue(WardBlock.LIT) != enabled)
                world.setBlock(worldPosition, state.setValue(WardBlock.LIT, enabled), Block.UPDATE_ALL);
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("Fuel", fuel(stack));
        tag.putInt("Integrity", integrity(stack));
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    void toggle(ServerPlayer p) {
        if (creativeOnly()) {
            if (!creativeAuthorized(p)) return;
            // Command-placed unowned Creative lamps are inactive until a
            // Creative player claims them. Ownership is never moved by use.
            if (creativeOwner == null) creativeOwner = p.getUUID();
            if (!creativeOwner.equals(p.getUUID())) return;
        }
        if (WARDS.waiting(p, stack)) return;
        if (enabled) {
            if (field != null) field.finish(Cue.CLOSE);
            field = null;
            enabled = false;
        } else if (Wards.ready(stack, p.level(), p)) {
            field = WARDS.new Field(p.level(), null, this, stack);
            enabled = true;
            field.start(true);
        } else return;
        WARDS.accepted(p, stack);
        sync();
    }

    void tick(ServerLevel world) {
        if (creativeOnly() && enabled && !creativeOwnerValid(world)) {
            if (field != null) field.finish(Cue.REMOVE);
            disable();
            return;
        }
        if (!enabled) {
            boolean worn = !creativeOnly() && (stack.has(WEAR) || stack.has(BROKEN));
            boolean visiblyChanged = worn && Wards.repair(world, stack, false);
            if (visiblyChanged) Wards.meterEvent(world, null, this, stack);
            if (visiblyChanged || getBlockState().getValue(WardBlock.LIT)) sync();
            else if (worn && !stack.has(BROKEN)) setChanged();
            return;
        }
        if (field == null) {
            if (fuel(stack) == 0 || integrity(stack) == 0) {
                disable();
                return;
            }
            field = WARDS.new Field(world, null, this, stack);
            sync();
            field.start(false); // Chunk reload is not another activation.
        }
        if (!field.advance() && enabled) disable();
    }

    ItemStack snapshot() {
        var item = stack.copyWithCount(1);
        if (field != null) field.saveProgress(item);
        return item;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Lamp", ItemStack.CODEC, snapshot());
        out.putBoolean("Enabled", enabled && !creativeOnly());
        if (creativeOnly() && creativeOwner != null) out.putString("CreativeOwner", creativeOwner.toString());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        syncedFuel = in.getIntOr("Fuel", -1);
        syncedIntegrity = in.getIntOr("Integrity", -1);
        if (syncedFuel >= 0) return;
        stack = in.read("Lamp", ItemStack.CODEC).filter(i -> i.is(getBlockState().getBlock().asItem()))
                .map(i -> i.copyWithCount(1)).orElse(stack);
        enabled = in.getBooleanOr("Enabled", false) && !creativeOnly();
        if (creativeOnly()) {
            try { creativeOwner = java.util.UUID.fromString(in.getStringOr("CreativeOwner", "")); }
            catch (IllegalArgumentException ex) { creativeOwner = null; }
        }
    }

    @Override public void setRemoved() {
        if (field != null) {
            field.finish(Cue.REMOVE);
            field = null;
        }
        super.setRemoved();
    }
}
