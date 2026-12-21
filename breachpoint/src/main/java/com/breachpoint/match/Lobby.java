package com.breachpoint.match;

import com.breachpoint.arena.ArenaStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Where players land when they first join: the lobby, facing the team signs (vanilla always spawns new players facing south). */
public final class Lobby {
    private static final String WELCOMED = "breachpoint.welcomed";

    private Lobby() {}

    /** On a player's first login only: move them to the lobby with its rotation. Called before a running match sees the login. */
    public static void onLogin(ServerPlayer p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(WELCOMED)) return;
        kept.putBoolean(WELCOMED, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        ArenaStore.get(p.server).lobby().ifPresent(l ->
                p.teleportTo(p.server.overworld(), l.pos().x, l.pos().y, l.pos().z, l.yaw(), 0));
    }
}
