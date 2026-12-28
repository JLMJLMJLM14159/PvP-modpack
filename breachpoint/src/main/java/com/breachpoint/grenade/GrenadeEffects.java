package com.breachpoint.grenade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What the grenades look and sound like. Only looks: the rules are in GrenadeEntity. */
final class GrenadeEffects {
    private GrenadeEffects() {}

    static final double SHAKE_RANGE = 16;

    static void frag(ServerLevel level, Vec3 c) {
        double x = c.x, y = c.y + 0.3, z = c.z;
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 10, 1.4, 0.8, 1.4, 0);
        level.sendParticles(ParticleTypes.FLAME, x, y, z, 50, 0.4, 0.3, 0.4, 0.25);
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 14, 0.3, 0.2, 0.3, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.6, z, 60, 1.4, 0.9, 1.4, 0.04);
        BlockState ground = level.getBlockState(BlockPos.containing(x, c.y - 0.5, z));
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, y, z, 90, 0.8, 0.4, 0.8, 0.5);
        ring(level, ParticleTypes.CLOUD, x, y, z, 32, 0.55);
        ring(level, ParticleTypes.LARGE_SMOKE, x, y + 0.2, z, 24, 0.35);
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.65f);
        level.playSound(null, x, y, z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.PLAYERS, 2.0f, 0.8f);
    }

    static void flash(ServerLevel level, Vec3 c) {
        double x = c.x, y = c.y + 0.2, z = c.z;
        for (int i = 0; i < 6; i++) level.sendParticles(ParticleTypes.FLASH, x, y + 0.3, z, 1, 0.4, 0.3, 0.4, 0);
        level.sendParticles(ParticleTypes.END_ROD, x, y + 0.3, z, 160, 0.05, 0.05, 0.05, 0.35);
        level.sendParticles(ParticleTypes.FIREWORK, x, y + 0.3, z, 90, 0.05, 0.05, 0.05, 0.45);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 80, 0.4, 0.4, 0.4, 0.8);
        level.sendParticles(ParticleTypes.WAX_OFF, x, y + 0.5, z, 60, 0.8, 0.6, 0.8, 0.6);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y + 0.2, z, 30, 0.3, 0.2, 0.3, 0.05);
        ring(level, ParticleTypes.END_ROD, x, y + 0.1, z, 48, 0.45);
        ring(level, ParticleTypes.FIREWORK, x, y + 0.4, z, 36, 0.6);
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 3.5f, 1.6f);
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 3.0f, 1.2f);
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5f, 1.9f);
    }

    static void smokePop(ServerLevel level, Vec3 c) {
        level.sendParticles(ParticleTypes.POOF, c.x, c.y - 0.6, c.z, 60, 0.8, 0.3, 0.8, 0.12);
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y - 0.4, c.z, 40, 0.6, 0.3, 0.6, 0.18);
        ring(level, ParticleTypes.CLOUD, c.x, c.y - 0.8, c.z, 28, 0.35);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.4f, 0.55f);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.7f);
    }

    /** A flat ring of particles flying outwards. */
    private static void ring(ServerLevel level, ParticleOptions type, double x, double y, double z, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            level.sendParticles(type, x, y, z, 0, Math.cos(a), 0.02, Math.sin(a), speed);
        }
    }

    /** Client side, every tick in the air. */
    static void trail(Level level, GrenadeKind kind, Vec3 at) {
        switch (kind) {
            case FRAG -> level.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.1, at.z, 0, 0.01, 0);
            case FLASH -> level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 0, 0, 0);
            case SMOKE -> level.addParticle(ParticleTypes.WHITE_ASH, at.x, at.y + 0.1, at.z, 0, 0, 0);
        }
    }
}
