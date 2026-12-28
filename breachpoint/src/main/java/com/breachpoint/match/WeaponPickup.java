package com.breachpoint.match;

import com.breachpoint.shop.GunItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Optional;

/** The pickup key (F): swap the gun in that slot for the gun on the floor you're nearest to and looking at. */
public final class WeaponPickup {
    private WeaponPickup() {}
    public static final double REACH = 2.5;

    public static Optional<String> tryPickup(ServerPlayer p) {
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null || m.sideOf(p.getUUID()).isEmpty()) return Optional.of("Weapons are picked up in a match");
        if (!m.isAlive(p.getUUID())) return Optional.of("You are not alive this round");
        Optional<ItemEntity> near = nearestGun(p);
        if (near.isEmpty()) return Optional.of("No weapon nearby");
        ItemEntity floor = near.get();
        ItemStack gun = floor.getItem().copy();
        int slot = Slots.slotFor(gun);
        var inv = p.getInventory();
        ItemStack old = inv.items.get(slot);
        inv.items.set(slot, gun);
        floor.discard();
        if (!old.isEmpty()) p.drop(old, false, false);
        Slots.select(p, slot);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        return Optional.empty();
    }

    /** The drop key (Y): the gun in your hands goes on the floor, for a teammate to pick up. */
    public static Optional<String> dropHeld(ServerPlayer p) {
        if (!Slots.applies(p)) return Optional.empty();
        if (!GunItems.isGun(p.getMainHandItem())) return Optional.of("Only guns can be dropped");
        p.drop(true);
        p.inventoryMenu.sendAllDataToRemote(); // vanilla assumes the client removed it already (it didn't: this came from our key)
        return Optional.empty();
    }

    /** The gun on the floor within reach that is closest to where the player looks. */
    public static Optional<ItemEntity> nearestGun(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(REACH),
                        e -> e.isAlive() && GunItems.isGun(e.getItem()) && e.position().distanceTo(p.position()) <= REACH + 0.5)
                .stream().min(Comparator.comparingDouble(e -> {
                    Vec3 to = e.position().add(0, 0.2, 0).subtract(eye).normalize();
                    return -to.dot(look) + 0.1 * e.distanceTo(p);
                }));
    }
}
