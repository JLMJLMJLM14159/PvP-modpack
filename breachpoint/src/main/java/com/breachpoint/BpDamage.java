package com.breachpoint;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Our damage types. Vanilla explosion damage scales with difficulty (zero on Peaceful, halved on Easy), and PvP
 * servers often run on Peaceful; these never scale, and are tagged as explosions so armor still counts.
 */
public final class BpDamage {
    private BpDamage() {}

    public static final ResourceKey<DamageType> GRENADE = key("grenade");
    public static final ResourceKey<DamageType> BREACH_CHARGE = key("breach_charge");

    private static ResourceKey<DamageType> key(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, id));
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity cause) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), direct, cause);
    }
}
