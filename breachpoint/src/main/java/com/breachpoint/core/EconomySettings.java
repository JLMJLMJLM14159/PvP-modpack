package com.breachpoint.core;

import java.util.EnumMap;
import java.util.Map;

public record EconomySettings(int start, int cap, int winElimination, int winBomb, int lossBase, int lossStep, int lossMax,
                              int plantTeamBonus, int plantPlanterBonus, Map<WeaponCategory, Integer> killReward,
                              int teamKillPenalty) {
    /** About 25% slower than 1.0–1.5, so full buys usually need a win or two. */
    public static EconomySettings defaults() {
        return new EconomySettings(800, 9000, 2400, 2600, 1100, 400, 2700, 600, 200,
            kills(225, 450, 675, 75, 1125), 300);
    }

    /** The 1.0–1.5 defaults (a faster economy). */
    public static EconomySettings previousDefaults() {
        return new EconomySettings(800, 9000, 3250, 3500, 1400, 500, 3400, 800, 300, kills(300, 600, 900, 100, 1500), 300);
    }

    private static Map<WeaponCategory, Integer> kills(int other, int smg, int shotgun, int sniper, int melee) {
        Map<WeaponCategory, Integer> kill = new EnumMap<>(WeaponCategory.class);
        for (WeaponCategory c : WeaponCategory.values()) kill.put(c, other);
        kill.put(WeaponCategory.SMG, smg);
        kill.put(WeaponCategory.SHOTGUN, shotgun);
        kill.put(WeaponCategory.SNIPER, sniper);
        kill.put(WeaponCategory.MELEE, melee);
        return Map.copyOf(kill);
    }

    public int killReward(WeaponCategory c) { return killReward.getOrDefault(c, 225); }
}
