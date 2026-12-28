package com.breachpoint.shop;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;

import java.util.List;
import java.util.Optional;

/** Building TaCZ guns and ammo, and our knife. */
public final class GunItems {
    private GunItems() {}

    public static boolean gunExists(String gunId) {
        ResourceLocation id = ResourceLocation.tryParse(gunId);
        return id != null && TimelessAPI.getCommonGunIndex(id).isPresent();
    }

    /** A gun with a full magazine; its spare magazines are kept inside it (TaCZ's own reserve). Empty if TaCZ doesn't know the gun. */
    public static List<ItemStack> gunWithAmmo(String gunId, int spareMagazines) {
        ResourceLocation id = ResourceLocation.tryParse(gunId);
        if (id == null) return List.of();
        var index = TimelessAPI.getCommonGunIndex(id);
        if (index.isEmpty()) return List.of();
        GunData data = index.get().getGunData();
        int mag = Math.max(1, data.getAmmoAmount());
        List<FireMode> modes = data.getFireModeSet();
        FireMode mode = modes.contains(FireMode.AUTO) ? FireMode.AUTO : modes.isEmpty() ? FireMode.SEMI : modes.get(0);
        ItemStack gun = GunItemBuilder.create().setId(id).setAmmoCount(mag).setAmmoInBarrel(true).setFireMode(mode).build();
        if (gun.isEmpty()) return List.of();
        setReserve(gun, mag * spareMagazines);
        return List.of(gun);
    }

    /** The rounds a gun carries besides its magazine. */
    public static void setReserve(ItemStack gun, int rounds) {
        IGun g = IGun.getIGunOrNull(gun);
        if (g == null) return;
        g.setMaxDummyAmmoAmount(gun, rounds);
        g.setDummyAmmoAmount(gun, rounds);
    }

    public static int magazineSize(String gunId) {
        ResourceLocation id = ResourceLocation.tryParse(gunId);
        if (id == null) return 0;
        return TimelessAPI.getCommonGunIndex(id).map(i -> Math.max(1, i.getGunData().getAmmoAmount())).orElse(0);
    }

    /** A full magazine and a round in the chamber. */
    public static void fillMagazine(ItemStack gun) {
        IGun g = IGun.getIGunOrNull(gun);
        if (g == null) return;
        TimelessAPI.getCommonGunIndex(g.getGunId(gun)).ifPresent(i -> {
            g.setCurrentAmmoCount(gun, Math.max(1, i.getGunData().getAmmoAmount()));
            g.setBulletInBarrel(gun, true);
        });
    }

    public static Optional<String> gunId(ItemStack stack) {
        IGun g = IGun.getIGunOrNull(stack);
        return g == null ? Optional.empty() : Optional.of(g.getGunId(stack).toString());
    }

    public static boolean isGun(ItemStack stack) { return IGun.getIGunOrNull(stack) != null; }

    /** The ammo type of a TaCZ ammo item, or empty for anything else. */
    public static Optional<ResourceLocation> ammoId(ItemStack stack) {
        IAmmo a = IAmmo.getIAmmoOrNull(stack);
        return a == null ? Optional.empty() : Optional.of(a.getAmmoId(stack));
    }

    /** The ammo type a gun fires. */
    public static Optional<ResourceLocation> ammoIdOfGun(String gunId) {
        ResourceLocation id = ResourceLocation.tryParse(gunId);
        if (id == null) return Optional.empty();
        return TimelessAPI.getCommonGunIndex(id).map(i -> i.getGunData().getAmmoId());
    }

    public static ItemStack knife() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Knife"));
        s.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        return s;
    }

    public static boolean isKnife(ItemStack s) {
        return s.is(Items.IRON_SWORD) && s.has(DataComponents.UNBREAKABLE);
    }
}
