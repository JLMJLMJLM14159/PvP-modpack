package com.breachpoint.core;

import java.util.EnumMap;
import java.util.Map;

public record EconomySettings(int start, int cap, int winElimination, int winBomb, int lossBase, int lossStep, int lossMax,
                              int plantTeamBonus, int plantPlanterBonus, Map<WeaponCategory, Integer> killReward,
                              int teamKillPenalty) {
    public static EconomySettings defaults() {
        Map<WeaponCategory, Integer> kill = new EnumMap<>(WeaponCategory.class);
        for (WeaponCategory c : WeaponCategory.values()) kill.put(c, 300);
        kill.put(WeaponCategory.SMG, 600);
        kill.put(WeaponCategory.SHOTGUN, 900);
        kill.put(WeaponCategory.SNIPER, 100);
        kill.put(WeaponCategory.MELEE, 1500);
        return new EconomySettings(800, 9000, 3250, 3500, 1400, 500, 3400, 800, 300, Map.copyOf(kill), 300);
    }

    public int killReward(WeaponCategory c) { return killReward.getOrDefault(c, 300); }
}
