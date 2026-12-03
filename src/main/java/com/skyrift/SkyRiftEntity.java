package com.skyrift;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

public class SkyRiftEntity extends Entity {
    public static final int CRACK_TICKS = 100;
    public static final int BEAM_TICKS = 140;
    public static final int FADE_TICKS = 40;
    public static final int TOTAL_TICKS = CRACK_TICKS + BEAM_TICKS + FADE_TICKS;

    private int lastY = Integer.MIN_VALUE;

    public SkyRiftEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static float beamProgress(float t) {
        return Mth.clamp((t - CRACK_TICKS) / (float) BEAM_TICKS, 0f, 1f);
    }

    public static float ease(float p) {
        float q = 1f - p;
        return 1f - q * q;
    }

    public static float beamRadius(float t) {
        return 6f + 6f * beamProgress(t);
    }

    public double frontY(float t) {
        double minY = level().getMinBuildHeight();
        return getY() + (minY - getY()) * ease(beamProgress(t));
    }

    @Override
    public void tick() {
        super.tick();
        Level level = level();
        if (level.isClientSide) return;

        int t = tickCount;
        if (t == 1) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 8f, 0.5f);
        }
        if (t < CRACK_TICKS && t % 6 == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.AMBIENT,
                    8f, 0.4f + random.nextFloat() * 0.4f);
        }
        if (t == CRACK_TICKS) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 12f, 0.5f);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 12f, 0.4f);
        }
        if (t >= CRACK_TICKS && t <= CRACK_TICKS + BEAM_TICKS) fireBeam(level, t);
        if (t >= TOTAL_TICKS) discard();
    }

    private void fireBeam(Level level, int t) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        int newY = Math.max(minY, Mth.floor(frontY(t)));
        if (lastY == Integer.MIN_VALUE) lastY = Mth.floor(getY());

        float radius = beamRadius(t);
        int r = Mth.ceil(radius);
        int cx = Mth.floor(getX());
        int cz = Mth.floor(getZ());
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int y = Math.min(lastY, maxY - 1); y >= newY; y--) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > radius * radius) continue;
                    pos.set(cx + dx, y, cz + dz);
                    if (!level.isLoaded(pos)) continue;
                    if (level.getBlockState(pos).isAir()) continue;
                    level.setBlock(pos, air, 2 | 16);
                }
            }
        }

        AABB box = new AABB(getX() - radius - 1, newY - 2, getZ() - radius - 1,
                getX() + radius + 1, lastY + 2, getZ() + radius + 1);
        for (Entity e : level.getEntities(this, box)) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = e.getX() - getX();
            double dz = e.getZ() - getZ();
            if (dx * dx + dz * dz > (radius + 1) * (radius + 1)) continue;
            if (e instanceof LivingEntity le) le.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            else e.discard();
        }
        lastY = newY - 1;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return true;
    }
                            }
