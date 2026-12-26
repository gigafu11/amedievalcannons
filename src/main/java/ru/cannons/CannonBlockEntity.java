package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class CannonBlockEntity extends BlockEntity {
    public static final int MIN_RANGE = 10;
    public static final int STEP = 5;

    private int yaw = 0;
    private int range = 30;
    public long readyAt = 0;

    public CannonBlockEntity(BlockPos pos, BlockState state) {
        super(Cannons.CANNON_BE.get(), pos, state);
    }

    public CannonType type() {
        return ((CannonBlock) getBlockState().getBlock()).type;
    }

    public int getYaw() {
        return yaw;
    }

    public int getRange() {
        return range;
    }

    public void setYaw(int value) {
        yaw = Math.floorMod(value, 360);
        sync();
    }

    public void changeRange(int steps) {
        range = Mth.clamp(range + steps * STEP, MIN_RANGE, type().maxRange);
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Yaw", yaw);
        tag.putInt("Range", range);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        yaw = tag.getInt("Yaw");
        if (tag.contains("Range")) {
            range = tag.getInt("Range");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2);
    }
}
