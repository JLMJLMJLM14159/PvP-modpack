package com.breachpoint.client;

import com.breachpoint.net.HudSyncPayload;
import net.minecraft.client.Minecraft;

/** The latest HUD state from the server, and when the last money change arrived. */
public final class ClientState {
    private ClientState() {}

    public static HudSyncPayload hud = HudSyncPayload.NONE;
    private static int lastChangeId = -1;
    /** Client game time (ms) when the last money change arrived; 0 = none to show. */
    public static long changeShownAt;

    /** When the last flash hit (ms) and how long it lasts (ms); 0 = none. */
    public static long flashAt, flashMs;

    public static void onFlash(com.breachpoint.net.FlashPayload p) {
        Minecraft.getInstance().execute(() -> {
            long now = System.currentTimeMillis();
            long left = flashAt + flashMs - now;
            long ms = p.ticks() * 50L;
            if (ms > left) {
                flashAt = now;
                flashMs = ms;
            }
        });
    }

    public static void onHud(HudSyncPayload p) {
        Minecraft.getInstance().execute(() -> {
            if (p.active() && p.changeId() != lastChangeId && lastChangeId != -1 && p.lastChange() != 0) changeShownAt = System.currentTimeMillis();
            lastChangeId = p.active() ? p.changeId() : -1;
            if (!p.active()) KillFeed.clear();
            hud = p;
        });
    }
}
