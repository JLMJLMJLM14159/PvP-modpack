package com.breachpoint.core;

import java.util.ArrayList;
import java.util.List;

public final class ArenaRules {
    public static final int MAX_SPAWNS = 5;
    public static final List<String> SITES = List.of("A", "B");

    private ArenaRules() {}

    /** Everything missing for the mode, as messages that say how to fix it. Empty = ready. */
    public static List<String> problems(ArenaShape a, GameMode mode) {
        List<String> out = new ArrayList<>();
        if (a.attackerSpawns() == 0) out.add("No attacker spawns (/bp arena spawn <name> attackers)");
        if (a.defenderSpawns() == 0) out.add("No defender spawns (/bp arena spawn <name> defenders)");
        if (!a.buyZones().contains(Side.ATTACKERS)) out.add("No attacker buy zone (/bp arena buyzone <name> attackers <from> <to>)");
        if (!a.buyZones().contains(Side.DEFENDERS)) out.add("No defender buy zone (/bp arena buyzone <name> defenders <from> <to>)");
        if (!a.hasBounds()) out.add("No bounds (/bp arena bounds <name> <from> <to>)");
        if (mode.usesBomb()) {
            for (String site : SITES) {
                if (!a.sites().contains(site)) out.add("No site " + site + " (/bp arena site <name> " + site + " <from> <to>)");
            }
        }
        return out;
    }
}
