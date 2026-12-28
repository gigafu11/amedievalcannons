package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class CannonBlockEntity extends BlockEntity {

    private int yaw = 0;
    private int range = 30;
    public long readyAt = 0;
    private int loaded = 0; // сколько тяжёлых бомб заряжено
    private long shotTime = -1000;

    // только для плавной анимации на клиенте
    public float shownYaw, lastYaw, shownPitch, lastPitch;
    private boolean animationStarted = false;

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
        return Math.max(range, type().minRange());
    }

    /** Чем больше дальность, тем выше поднято дуло: от 10 до 45 градусов. */
    public float pitch() {
        float part = (float) (getRange() - type().minRange()) / (type().maxRange - type().minRange());
        return type().lowPitch() + (type().highPitch() - type().lowPitch()) * part;
    }

    public int getLoaded() {
        return loaded;
    }

    public void setLoaded(int value) {
        loaded = value;
        sync();
    }

    public long getShotTime() {
        return shotTime;
    }

    public void markShot() {
        if (level != null) {
            shotTime = level.getGameTime();
            sync();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CannonBlockEntity cannon) {
        if (!cannon.animationStarted) {
            cannon.shownYaw = cannon.yaw;
            cannon.shownPitch = cannon.pitch();
            cannon.animationStarted = true;
        }
        cannon.lastYaw = cannon.shownYaw;
        cannon.lastPitch = cannon.shownPitch;
        cannon.shownYaw += Mth.wrapDegrees(cannon.yaw - cannon.shownYaw) * 0.3F;
        cannon.shownPitch += (cannon.pitch() - cannon.shownPitch) * 0.3F;
    }

    public void setYaw(int value) {
        yaw = Math.floorMod(value, 360);
        sync();
    }

    public void changeRange(int steps) {
        range = getRange();
        for (int i = 0; i < Math.abs(steps); i++) {
            int from = steps > 0 ? range : range - 1;
            int step = from < 100 ? 5 : from < 300 ? 10 : from < 1000 ? 25 : 50;
            range = Mth.clamp(range + (steps > 0 ? step : -step), type().minRange(), type().maxRange);
        }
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
        tag.putInt("Loaded", loaded);
        tag.putLong("Shot", shotTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        yaw = tag.getInt("Yaw");
        loaded = tag.getInt("Loaded");
        shotTime = tag.getLong("Shot");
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
        return new AABB(worldPosition).inflate(24);
    }
}
