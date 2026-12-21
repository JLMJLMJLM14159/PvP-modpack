package com.breachpoint.match;

import com.breachpoint.core.Side;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

import java.util.Optional;

/** Vanilla scoreboard teams: coloured names, no friendly fire, enemy name tags hidden. */
public final class Teams {
    public static final String ATTACKERS = "bp_attackers", DEFENDERS = "bp_defenders", SPECTATORS = "bp_spectators";

    private Teams() {}

    public static PlayerTeam team(MinecraftServer server, String name) {
        Scoreboard sb = server.getScoreboard();
        PlayerTeam t = sb.getPlayerTeam(name);
        if (t == null) {
            t = sb.addPlayerTeam(name);
            switch (name) {
                case ATTACKERS -> { t.setColor(ChatFormatting.RED); t.setDisplayName(Component.literal("Attackers")); }
                case DEFENDERS -> { t.setColor(ChatFormatting.AQUA); t.setDisplayName(Component.literal("Defenders")); }
                default -> { t.setColor(ChatFormatting.GRAY); t.setDisplayName(Component.literal("Spectators")); }
            }
            t.setAllowFriendlyFire(false);
            t.setSeeFriendlyInvisibles(true);
            t.setNameTagVisibility(Team.Visibility.HIDE_FOR_OTHER_TEAMS);
            t.setCollisionRule(Team.CollisionRule.PUSH_OTHER_TEAMS);
        }
        return t;
    }

    public static String teamName(Side s) { return s == Side.ATTACKERS ? ATTACKERS : DEFENDERS; }

    public static void put(ServerPlayer p, Side s) { put(p, teamName(s)); }

    public static void putSpectator(ServerPlayer p) { put(p, SPECTATORS); }

    private static void put(ServerPlayer p, String team) {
        MinecraftServer server = p.getServer();
        server.getScoreboard().addPlayerToTeam(p.getScoreboardName(), team(server, team));
    }

    public static void remove(ServerPlayer p) {
        PlayerTeam t = p.getServer().getScoreboard().getPlayersTeam(p.getScoreboardName());
        if (t != null && t.getName().startsWith("bp_")) p.getServer().getScoreboard().removePlayerFromTeam(p.getScoreboardName(), t);
    }

    /** The side a player has joined, if any. */
    public static Optional<Side> sideOf(ServerPlayer p) {
        PlayerTeam t = p.getServer().getScoreboard().getPlayersTeam(p.getScoreboardName());
        if (t == null) return Optional.empty();
        return switch (t.getName()) {
            case ATTACKERS -> Optional.of(Side.ATTACKERS);
            case DEFENDERS -> Optional.of(Side.DEFENDERS);
            default -> Optional.empty();
        };
    }

    public static Component sideName(Side s) {
        return s == Side.ATTACKERS ? Component.literal("Attackers").withStyle(ChatFormatting.RED)
                : Component.literal("Defenders").withStyle(ChatFormatting.AQUA);
    }
}
