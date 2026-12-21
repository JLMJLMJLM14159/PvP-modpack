package com.breachpoint.grenade;

import com.breachpoint.BpItems;
import com.breachpoint.core.FlashMath;
import com.breachpoint.core.WeaponCategory;
import com.breachpoint.match.KillCredit;
import com.breachpoint.match.MatchManager;
import com.breachpoint.net.FlashPayload;
import com.breachpoint.net.Net;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A thrown grenade. Bounces off blocks (0.4 restitution) and comes to rest on the ground; passes through players.
 * Frag goes off after 40 ticks, flash after 30, smoke when it rests (or after 60 ticks) and then burns for 15 s.
 */
public class GrenadeEntity extends ThrowableItemProjectile {
    public static final int FRAG_FUSE = 40, FLASH_FUSE = 30, SMOKE_MAX_WAIT = 60, SMOKE_TICKS = 300;
    public static final double FRAG_RADIUS = 6, SMOKE_RADIUS = 5;
    public static final float FRAG_MAX_DAMAGE = 30;
    static final double RESTITUTION = 0.4, FRICTION = 0.7;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(GrenadeEntity.class, EntityDataSerializers.BYTE);
    /** Burning smokes on the server, for the HUD (name tags) and the tests. */
    private static final Set<GrenadeEntity> SMOKES = new LinkedHashSet<>();

    private int age, smokeAge;
    private boolean resting, burning;

    public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) { super(type, level); }

    public static GrenadeEntity create(Level level, LivingEntity thrower, GrenadeKind kind) {
        GrenadeEntity g = new GrenadeEntity(BpItems.GRENADE.get(), level);
        g.setOwner(thrower);
        g.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        g.entityData.set(KIND, (byte) kind.ordinal());
        g.setItem(new ItemStack(BpItems.grenadeItem(kind)));
        return g;
    }

    public static List<GrenadeEntity> activeSmokes() {
        SMOKES.removeIf(e -> e.isRemoved());
        return new ArrayList<>(SMOKES);
    }

    /** Centre of the smoke sphere: a block above where the grenade lies. */
    public Vec3 smokeCentre() { return position().add(0, 1, 0); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, (byte) 0);
    }

    public GrenadeKind kind() { return GrenadeKind.values()[entityData.get(KIND)]; }

    @Override protected Item getDefaultItem() { return BpItems.FRAG.get(); }

    @Override protected boolean canHitEntity(Entity e) { return false; }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        Vec3 v = getDeltaMovement();
        Direction face = hit.getDirection();
        Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
        setPos(hit.getLocation().add(n.scale(0.02)));
        if (face == Direction.UP && Math.abs(v.y) < 0.15) {
            rest();
            return;
        }
        Vec3 bounced = switch (face.getAxis()) {
            case X -> new Vec3(-v.x * RESTITUTION, v.y * FRICTION, v.z * FRICTION);
            case Y -> new Vec3(v.x * FRICTION, -v.y * RESTITUTION, v.z * FRICTION);
            case Z -> new Vec3(v.x * FRICTION, v.y * FRICTION, -v.z * RESTITUTION);
        };
        setDeltaMovement(bounced);
        if (!level().isClientSide && v.length() > 0.2) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5f, 1.6f);
        }
    }

    private void rest() {
        resting = true;
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void tick() {
        if (resting) {
            setOldPosAndRot();
        } else {
            super.tick();
        }
        if (level().isClientSide || isRemoved()) return;
        age++;
        switch (kind()) {
            case FRAG -> { if (age >= FRAG_FUSE) detonate(); }
            case FLASH -> { if (age >= FLASH_FUSE) detonate(); }
            case SMOKE -> {
                if (!burning && (resting || age >= SMOKE_MAX_WAIT)) detonate();
                else if (burning) burn();
            }
        }
    }

    /** Sets the grenade off now (server side). */
    public void detonate() {
        if (!(level() instanceof ServerLevel level)) return;
        switch (kind()) {
            case FRAG -> frag(level);
            case FLASH -> flash(level);
            case SMOKE -> {
                rest();
                burning = true;
                SMOKES.add(this);
                MatchManager.get().ifPresent(com.breachpoint.net.HudNet::sync);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.6f);
                burn();
            }
        }
    }

    private void frag(ServerLevel level) {
        level.explode(this, getX(), getY(), getZ(), 0f, Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 4, 0.6, 0.3, 0.6, 0);
        Entity owner = getOwner();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double d = p.getBoundingBox().getCenter().distanceTo(position());
            if (d >= FRAG_RADIUS) continue;
            if (owner instanceof ServerPlayer thrower) creditHit(p, thrower, "Frag Grenade");
            p.hurt(com.breachpoint.BpDamage.source(level, com.breachpoint.BpDamage.GRENADE, this, owner), (float) (FRAG_MAX_DAMAGE * (1 - d / FRAG_RADIUS)));
        }
        discard();
    }

    private static void creditHit(ServerPlayer victim, ServerPlayer thrower, String weapon) {
        MatchManager.get().ifPresent(m -> m.credit.record(victim.getUUID(),
                new KillCredit.Hit(thrower.getUUID(), WeaponCategory.GRENADE, Component.literal(weapon), false, victim.level().getGameTime())));
    }

    private void flash(ServerLevel level) {
        level.sendParticles(ParticleTypes.FLASH, getX(), getY() + 0.2, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 0.2, getZ(), 20, 0.1, 0.1, 0.1, 0.15);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 3.0f, 1.4f);
        Vec3 at = position().add(0, 0.2, 0);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            Vec3 eyes = p.getEyePosition();
            double d = eyes.distanceTo(at);
            if (d >= FlashMath.RANGE) continue;
            HitResult wall = level.clip(new ClipContext(eyes, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
            if (wall.getType() == HitResult.Type.BLOCK) continue;
            double dot = p.getLookAngle().dot(at.subtract(eyes).normalize());
            int ticks = FlashMath.flashTicks(dot, d);
            if (ticks <= 0) continue;
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false, false));
            Net.send(p, new FlashPayload(ticks));
        }
        discard();
    }

    private void burn() {
        ServerLevel level = (ServerLevel) level();
        if (smokeAge++ >= SMOKE_TICKS) {
            discard();
            return;
        }
        if (smokeAge % 4 != 1) return;
        // The cloud itself is drawn by each client from the smoke list in the HUD sync (see client.SmokeClouds).
        Vec3 c = smokeCentre();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.getEyePosition().distanceTo(c) < SMOKE_RADIUS) {
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        boolean wasSmoke = SMOKES.remove(this);
        super.remove(reason);
        if (wasSmoke) MatchManager.get().ifPresent(com.breachpoint.net.HudNet::sync);
    }
}
