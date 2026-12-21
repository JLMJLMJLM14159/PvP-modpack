package com.breachpoint.match;

import com.breachpoint.arena.ArenaStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/** Where players land when they log in. */
public final class Lobby {
    private static final String WELCOMED = "breachpoint.welcomed";

    private Lobby() {}

    /**
     * Called before a running match sees the login.
     * First login: to the lobby, facing the team signs (vanilla always spawns new players facing south).
     * A Breachpoint player still in Spectator mode with no match running (they left mid-match and came back after it
     * ended): back to Adventure, in the lobby.
     */
    public static void onLogin(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        boolean first = !kept.getBoolean(WELCOMED);
        if (first) {
            kept.putBoolean(WELCOMED, true);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        }
        boolean stuck = MatchManager.get().isEmpty() && p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR
                && p.getTeam() != null && p.getTeam().getName().startsWith("bp_");
        if (stuck) p.setGameMode(GameType.ADVENTURE);
        if (first || stuck) ArenaStore.get(p.server).lobby().ifPresent(l ->
                p.teleportTo(p.server.overworld(), l.pos().x, l.pos().y, l.pos().z, l.yaw(), 0));
    }
}
