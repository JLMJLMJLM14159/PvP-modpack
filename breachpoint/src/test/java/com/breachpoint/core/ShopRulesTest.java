package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ShopRulesTest {
    static ShopEntry gun(String id, ShopCategory c, int price, Optional<Side> team) {
        return new ShopEntry(id, id, c, price, team, "gun", "tacz:" + id, 2, WeaponCategory.RIFLE, 1);
    }
    static final ShopEntry AK = gun("ak47", ShopCategory.RIFLES, 2700, Optional.of(Side.ATTACKERS));
    static final ShopEntry M4 = gun("m4a1", ShopCategory.RIFLES, 2900, Optional.of(Side.DEFENDERS));
    static final ShopEntry AUG = gun("aug", ShopCategory.RIFLES, 3000, Optional.empty());
    static final ShopEntry DEAGLE = gun("deagle", ShopCategory.PISTOLS, 700, Optional.empty());
    static final ShopEntry KIT = new ShopEntry("defuse_kit", "Defuse Kit", ShopCategory.GEAR, 400, Optional.of(Side.DEFENDERS), "defuse_kit", "", 0, WeaponCategory.OTHER, 1);
    static final ShopEntry VEST = new ShopEntry("vest", "Kevlar Vest", ShopCategory.GEAR, 650, Optional.empty(), "armor_vest", "", 0, WeaponCategory.OTHER, 1);
    static final ShopEntry HELMET = new ShopEntry("vest_helmet", "Kevlar + Helmet", ShopCategory.GEAR, 1000, Optional.empty(), "armor_helmet", "", 0, WeaponCategory.OTHER, 1);
    static final ShopEntry FLASH = new ShopEntry("flash", "Flash", ShopCategory.GRENADES, 200, Optional.empty(), "grenade", "flash", 0, WeaponCategory.GRENADE, 2);

    static final Loadout EMPTY = Loadout.empty();

    private PurchaseResult check(ShopEntry e, Side side, int money, Loadout l) {
        return ShopRules.check(e, side, money, l, true, true, true);
    }

    @Test void okWithMoneyInZoneInBuyTime() { assertEquals(PurchaseResult.OK, check(AUG, Side.ATTACKERS, 5000, EMPTY)); }

    @Test void exactMoneyOk() { assertEquals(PurchaseResult.OK, check(AUG, Side.ATTACKERS, 3000, EMPTY)); }

    @Test void notEnoughMoney() { assertEquals(PurchaseResult.NOT_ENOUGH_MONEY, check(AUG, Side.ATTACKERS, 2999, EMPTY)); }

    @Test void defuseKitDefendersOnly() {
        assertEquals(PurchaseResult.WRONG_TEAM, check(KIT, Side.ATTACKERS, 5000, EMPTY));
        assertEquals(PurchaseResult.OK, check(KIT, Side.DEFENDERS, 5000, EMPTY));
    }

    @Test void akAttackersOnly() { assertEquals(PurchaseResult.WRONG_TEAM, check(AK, Side.DEFENDERS, 5000, EMPTY)); }

    @Test void notBuyTime() { assertEquals(PurchaseResult.NOT_BUY_TIME, ShopRules.check(AUG, Side.ATTACKERS, 5000, EMPTY, false, true, true)); }

    @Test void notInZone() { assertEquals(PurchaseResult.NOT_IN_BUY_ZONE, ShopRules.check(AUG, Side.ATTACKERS, 5000, EMPTY, true, false, true)); }

    @Test void deadCannotBuy() { assertEquals(PurchaseResult.DEAD, ShopRules.check(AUG, Side.ATTACKERS, 5000, EMPTY, true, true, false)); }

    @Test void secondPrimaryReplacesFirst() {
        Loadout l = ShopRules.apply(AK, EMPTY);
        assertEquals(Optional.of("tacz:ak47"), l.primary());
        assertEquals(PurchaseResult.OK, check(AUG, Side.ATTACKERS, 5000, l));
        assertEquals(Optional.of("tacz:aug"), ShopRules.apply(AUG, l).primary());
    }

    @Test void pistolGoesToSecondaryAndKeepsPrimary() {
        Loadout l = ShopRules.apply(DEAGLE, ShopRules.apply(AK, EMPTY));
        assertEquals(Optional.of("tacz:ak47"), l.primary());
        assertEquals(Optional.of("tacz:deagle"), l.secondary());
    }

    @Test void samePrimaryAlreadyOwned() {
        assertEquals(PurchaseResult.ALREADY_OWNED, check(AK, Side.ATTACKERS, 5000, ShopRules.apply(AK, EMPTY)));
    }

    @Test void thirdFlashRefused() {
        Loadout l = ShopRules.apply(FLASH, ShopRules.apply(FLASH, EMPTY));
        assertEquals(Map.of("flash", 2), l.grenades());
        assertEquals(PurchaseResult.CARRY_LIMIT, check(FLASH, Side.ATTACKERS, 5000, l));
    }

    @Test void helmetBundleWhenVestOwned() {
        Loadout vest = ShopRules.apply(VEST, EMPTY);
        assertTrue(vest.vest());
        assertFalse(vest.helmet());
        assertEquals(PurchaseResult.ALREADY_OWNED, check(VEST, Side.ATTACKERS, 5000, vest));
        assertEquals(PurchaseResult.OK, check(HELMET, Side.ATTACKERS, 1000, vest));
        Loadout both = ShopRules.apply(HELMET, vest);
        assertTrue(both.vest() && both.helmet());
        assertEquals(PurchaseResult.ALREADY_OWNED, check(HELMET, Side.ATTACKERS, 5000, both));
    }

    @Test void kitOwnedOnce() {
        assertEquals(PurchaseResult.ALREADY_OWNED, check(KIT, Side.DEFENDERS, 5000, ShopRules.apply(KIT, EMPTY)));
    }

    @Test void aReplacedGunSellsForHalfItsPrice() {
        assertEquals(1350, ShopRules.sellBack(2700));
        assertEquals(100, ShopRules.sellBack(200));
        assertEquals(112, ShopRules.sellBack(225));
        assertEquals(0, ShopRules.sellBack(0));
    }
}
