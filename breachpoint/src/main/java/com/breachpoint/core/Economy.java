package com.breachpoint.core;

import java.util.*;

/** Everyone's money for one match. */
public final class Economy {
    private final EconomySettings s;
    private final Map<UUID, Integer> money = new HashMap<>();
    private final Map<UUID, Integer> lastChange = new HashMap<>();
    private final Map<UUID, Integer> changes = new HashMap<>();
    private final EnumMap<Side, Integer> lossStreak = new EnumMap<>(Side.class);

    public Economy(EconomySettings settings) {
        this.s = settings;
        lossStreak.put(Side.ATTACKERS, 0);
        lossStreak.put(Side.DEFENDERS, 0);
    }

    public EconomySettings settings() { return s; }

    public void resetHalf(Collection<UUID> players) {
        money.clear();
        lastChange.clear();
        for (UUID p : players) money.put(p, s.start());
        lossStreak.put(Side.ATTACKERS, 0);
        lossStreak.put(Side.DEFENDERS, 0);
    }

    /** Whether this player has had money in this match (they get the start money only once). */
    public boolean knows(UUID p) { return money.containsKey(p); }

    public int money(UUID p) { return money.getOrDefault(p, 0); }

    public int lastChange(UUID p) { return lastChange.getOrDefault(p, 0); }

    public int lossStreak(Side side) { return lossStreak.get(side); }

    public boolean spend(UUID p, int amount) {
        if (amount < 0 || money(p) < amount) return false;
        set(p, money(p) - amount);
        return true;
    }

    /** Adds (or with a negative amount, takes) money, kept between 0 and the cap. */
    public void add(UUID p, int amount) {
        set(p, Math.max(0, Math.min(s.cap(), money(p) + amount)));
    }

    /** How many times money was added or taken by the game (buying included): the HUD flashes each one. */
    public int changes(UUID p) { return changes.getOrDefault(p, 0); }

    private void set(UUID p, int value) {
        lastChange.put(p, value - money(p));
        changes.merge(p, 1, Integer::sum);
        money.put(p, value);
    }

    public void payKill(UUID killer, WeaponCategory c) { add(killer, s.killReward(c)); }

    public void payTeamKill(UUID killer) { add(killer, -s.teamKillPenalty()); }

    public void payPlant(UUID planter) { add(planter, s.plantPlanterBonus()); }

    public void payRound(RoundResult r, Map<UUID, Side> sides, Set<UUID> alive, boolean bombWasPlanted) {
        Side winner = r.winner();
        Side loser = winner.other();
        boolean bombEnd = r.reason() == RoundEndReason.BOMB_EXPLODED || r.reason() == RoundEndReason.BOMB_DEFUSED;
        int winPay = bombEnd ? s.winBomb() : s.winElimination();
        int streak = lossStreak.get(loser);
        int lossPay = Math.min(s.lossBase() + s.lossStep() * streak, s.lossMax());
        for (Map.Entry<UUID, Side> e : sides.entrySet()) {
            UUID p = e.getKey();
            if (e.getValue() == winner) {
                add(p, winPay);
                continue;
            }
            int pay = lossPay;
            // Attackers who hid until the clock ran out saved their gear instead of playing for the plant.
            if (loser == Side.ATTACKERS && r.reason() == RoundEndReason.TIME_EXPIRED && alive.contains(p)) pay = 0;
            if (loser == Side.ATTACKERS && bombWasPlanted) pay += s.plantTeamBonus();
            add(p, pay);
        }
        lossStreak.put(winner, 0);
        lossStreak.put(loser, streak + 1);
    }
}
