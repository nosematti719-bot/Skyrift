package com.skyrift;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

public class SkyRiftEntity extends Entity {
    public static final int CRACK_TICKS = 120;
    public static final int BEAM_TICKS = 140;
    public static final int FADE_TICKS = 80;
    public static final int TOTAL_TICKS = CRACK_TICKS + BEAM_TICKS + FADE_TICKS;

    private static final EntityDataAccessor<Integer> GROUND_Y =
            SynchedEntityData.defineId(SkyRiftEntity.class, EntityDataSerializers.INT);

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
        return 1f - q * q * q;
    }

    public static float beamRadius(float t) {
        return 8f + 6f * beamProgress(t);
    }

    public double frontY(float t) {
        double minY = level().getMinBuildHeight();
        return getY() + (minY - getY()) * ease(beamProgress(t));
    }

    public float groundRel() {
        int g = entityData.get(GROUND_Y);
        return g == Integer.MIN_VALUE ? -150f : (float) (g - getY());
    }

    private static float craterRadius(int y, int groundY, int minY) {
        float frac = Mth.clamp((y - minY) / (float) Math.max(1, groundY - minY), 0f, 1f);
        return 10f + 18f * frac;
    }

    @Override
    public void tick() {
        super.tick();
        Level level = level();
        if (level.isClientSide) return;

        int t = tickCount;
        if (t == 1) {
            entityData.set(GROUND_Y, level.getHeight(Heightmap.Types.WORLD_SURFACE,
                    Mth.floor(getX()), Mth.floor(getZ())));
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
        if (t == CRACK_TICKS + BEAM_TICKS + 1) spawnSkyShards(level);
        if (t >= TOTAL_TICKS) discard();
    }

    private void fireBeam(Level level, int t) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        int groundY = entityData.get(GROUND_Y);
        if (groundY == Integer.MIN_VALUE) groundY = Mth.floor(getY()) - 100;
        int newY = Math.max(minY, Mth.floor(frontY(t)));
        if (lastY == Integer.MIN_VALUE) lastY = Mth.floor(getY());

        int cx = Mth.floor(getX());
        int cz = Mth.floor(getZ());
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int y = Math.min(lastY, maxY - 1); y >= newY; y--) {
            float radius = craterRadius(y, groundY, minY);
            int r = Mth.ceil(radius);
            float r2 = radius * radius;
            for (int dx = -r; dx <= r; dx
