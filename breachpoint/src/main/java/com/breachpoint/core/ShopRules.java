package com.breachpoint.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class ShopRules {
    private ShopRules() {}

    public static PurchaseResult check(ShopEntry e, Side side, int money, Loadout l, boolean buyTime, boolean inZone, boolean alive) {
        if (!alive) return PurchaseResult.DEAD;
        if (!buyTime) return PurchaseResult.NOT_BUY_TIME;
        if (!inZone) return PurchaseResult.NOT_IN_BUY_ZONE;
        if (e.team().isPresent() && e.team().get() != side) return PurchaseResult.WRONG_TEAM;
        if (owned(e, l)) return PurchaseResult.ALREADY_OWNED;
        if ("grenade".equals(e.itemKind()) && l.grenades().getOrDefault(e.itemId(), 0) >= e.carryLimit()) return PurchaseResult.CARRY_LIMIT;
        if (money < e.price()) return PurchaseResult.NOT_ENOUGH_MONEY;
        return PurchaseResult.OK;
    }

    private static boolean owned(ShopEntry e, Loadout l) {
        return switch (e.itemKind()) {
            case "gun" -> (e.isSecondary() ? l.secondary() : l.primary()).filter(e.itemId()::equals).isPresent();
            case "armor_vest" -> l.vest();
            case "armor_helmet" -> l.vest() && l.helmet();
            case "defuse_kit" -> l.defuseKit();
            default -> false;
        };
    }

    /** The loadout after buying. A new gun replaces the one in its slot (the caller removes the old one). */
    public static Loadout apply(ShopEntry e, Loadout l) {
        return switch (e.itemKind()) {
            case "gun" -> e.isSecondary()
                    ? new Loadout(l.primary(), Optional.of(e.itemId()), l.vest(), l.helmet(), l.defuseKit(), l.grenades())
                    : new Loadout(Optional.of(e.itemId()), l.secondary(), l.vest(), l.helmet(), l.defuseKit(), l.grenades());
            case "armor_vest" -> new Loadout(l.primary(), l.secondary(), true, l.helmet(), l.defuseKit(), l.grenades());
            case "armor_helmet" -> new Loadout(l.primary(), l.secondary(), true, true, l.defuseKit(), l.grenades());
            case "defuse_kit" -> new Loadout(l.primary(), l.secondary(), l.vest(), l.helmet(), true, l.grenades());
            case "grenade" -> {
                Map<String, Integer> g = new HashMap<>(l.grenades());
                g.merge(e.itemId(), 1, Integer::sum);
                yield new Loadout(l.primary(), l.secondary(), l.vest(), l.helmet(), l.defuseKit(), Map.copyOf(g));
            }
            default -> l;
        };
    }

    /** What a gun is sold for when a bought one replaces it. */
    public static int sellBack(int price) { return Math.max(0, price) / 2; }
}
