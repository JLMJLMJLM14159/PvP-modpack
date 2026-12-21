package com.breachpoint.core;

import java.util.Optional;

/**
 * One thing in the buy menu. itemKind is "gun", "armor_vest", "armor_helmet", "defuse_kit" or "grenade";
 * itemId is the TaCZ gun id for guns and the grenade kind ("frag", "smoke", "flash") for grenades.
 */
public record ShopEntry(String id, String name, ShopCategory category, int price, Optional<Side> team,
                        String itemKind, String itemId, int spareMagazines, WeaponCategory killCategory, int carryLimit) {
    public boolean isGun() { return "gun".equals(itemKind); }

    public boolean isSecondary() { return isGun() && category == ShopCategory.PISTOLS; }
}
