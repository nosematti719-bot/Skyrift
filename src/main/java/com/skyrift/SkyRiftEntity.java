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
        return 14f + 10f * beamProgress(t);
    }

    public double frontY(float t) {
        double minY = level().getMinBuildHeight();
        return getY() + (minY - getY()) * ease(beamProgress(t));
    }

    public float groundRel() {
        int g = entityData.get(GROUND_Y);
        return g == Integer.MIN_VALUE ? -220f : (float) (g - getY());
    }

    private static float craterRadius(int y, int groundY, int minY) {
        float frac = Mth.clamp((y - minY) / (float) Math.max(1, groundY - minY), 0f, 1f);
        return 14f + 18f * frac;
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
        if (t < CRACK_TICKS + 60 && t % 3 == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.AMBIENT,
                    8f, 0.4f + random.nextFloat() * 0.4f);
        }
        if (t == CRACK_TICKS) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 12f, 0.5f);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 12f, 0.4f);
        }
        if (t >= CRACK_TICKS && t <= CRACK_TICKS + BEAM_TICKS) fireBeam(level, t);
        if (t >= CRACK_TICKS + 10 && t <= CRACK_TICKS + 130 && t % 6 == 0) spawnSkyShard(level);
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
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > r2) continue;
                    pos.set(cx + dx, y, cz + dz);
                    if (!level.isLoaded(pos)) continue;
                    if (level.getBlockState(pos).isAir()) continue;
                    level.setBlock(pos, air, 2 | 16);
                }
            }
        }

        float er = craterRadius(newY, groundY, minY);
        AABB box = new AABB(getX() - er - 1, newY - 2, getZ() - er - 1,
                getX() + er + 1, lastY + 2, getZ() + er + 1);
        for (Entity e : level.getEntities(this, box)) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            double dx = e.getX() - getX();
            double dz = e.getZ() - getZ();
            if (dx * dx + dz * dz > (er + 1) * (er + 1)) continue;
            if (e instanceof LivingEntity le) le.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            else e.discard();
        }
        lastY = newY - 1;

        if (level instanceof ServerLevel sl && t > CRACK_TICKS + 15 && t < CRACK_TICKS + 110) {
            if (t % 2 == 0) {
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), groundY + 1, getZ(),
                        60, 34, 2.0, 34, 0.05);
            }
            if (t % 8 == 0) {
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                        getX() + (random.nextDouble() - 0.5) * 30, groundY + 1,
                        getZ() + (random.nextDouble() - 0.5) * 30, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Um pedaço do céu caído: painel triangular de lã azul cravado no chão. */
    private void spawnSkyShard(Level level) {
        int cx = Mth.floor(getX());
        int cz = Mth.floor(getZ());
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        BlockState blue = Blocks.LIGHT_BLUE_WOOL.defaultBlockState();
        BlockState white = Blocks.WHITE_WOOL.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        double ang = random.nextDouble() * Math.PI * 2;
        double dist = 40 + random.nextDouble() * 70;
        int bx = cx + (int) (Math.cos(ang) * dist);
        int bz = cz + (int) (Math.sin(ang) * dist);
        pos.set(bx, 0, bz);
        if (!level.isLoaded(pos)) return;
        int by = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 3;

        double ha = random.nextDouble() * Math.PI * 2;
        double lenA = 12 + random.nextDouble() * 18;
        double lenB = 16 + random.nextDouble() * 24;
        double ax = Math.cos(ha) * lenA, az = Math.sin(ha) * lenA;
        double la = random.nextDouble() * Math.PI * 2;
        double lx = Math.cos(la) * lenB * 0.35, lz = Math.sin(la) * lenB * 0.35;
        int na = (int) Math.ceil(lenA * 2);
        int nb = (int) Math.ceil(lenB * 2);

        for (int i = 0; i <= na; i++) {
            for (int j = 0; j <= nb; j++) {
                double u = (double) i / na, v = (double) j / nb;
                if (u + v > 1.0) continue;
                int x = bx + (int) Math.round(ax * u + lx * v);
                int y = by + (int) Math.round(lenB * v);
                int z = bz + (int) Math.round(az * u + lz * v);
                BlockState st = (i * 7 + j * 3) % 11 == 0 ? white : blue;
                putBlock(level, pos, x, y, z, st, minY, maxY);
                putBlock(level, pos, x + 1, y, z, st, minY, maxY);
                putBlock(level, pos, x, y, z + 1, st, minY, maxY);
            }
        }
    }

    private void putBlock(Level level, BlockPos.MutableBlockPos pos, int x, int y, int z,
                          BlockState st, int minY, int maxY) {
        if (y < minY || y >= maxY) return;
        pos.set(x, y, z);
        if (!level.isLoaded(pos)) return;
        BlockState cur = level.getBlockState(pos);
        if (cur.isAir() || cur.canBeReplaced()) level.setBlock(pos, st, 2 | 16);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(GROUND_Y, Integer.MIN_VALUE);
    }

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
