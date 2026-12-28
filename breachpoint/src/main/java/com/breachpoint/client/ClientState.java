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
            // ringing ears, louder the harder the flash
            float vol = Math.min(1f, 0.25f + p.ticks() / 60f);
            var sm = Minecraft.getInstance().getSoundManager();
            sm.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BELL_RESONATE, 1.9f, vol * 0.6f));
            sm.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 2.0f, vol * 0.4f));
        });
    }

    /** Camera shake from a nearby frag: when it started (ms) and how hard (0..1). */
    public static long shakeAt;
    public static float shakeStrength;
    static final long SHAKE_MS = 700;

    public static void onShake(com.breachpoint.net.ShakePayload p) {
        Minecraft.getInstance().execute(() -> {
            long now = System.currentTimeMillis();
            float left = now - shakeAt < SHAKE_MS ? shakeStrength * (1 - (now - shakeAt) / (float) SHAKE_MS) : 0;
            if (p.strength() >= left) {
                shakeAt = now;
                shakeStrength = p.strength();
            }
        });
    }

    static void shakeCamera(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        long t = System.currentTimeMillis() - shakeAt;
        if (t >= SHAKE_MS || shakeStrength <= 0) return;
        float amp = shakeStrength * (1 - t / (float) SHAKE_MS) * 4f;
        double s = t / 1000.0;
        e.setPitch(e.getPitch() + (float) (Math.sin(s * 61) * amp * 0.7));
        e.setYaw(e.getYaw() + (float) (Math.sin(s * 47 + 1.3) * amp * 0.5));
        e.setRoll(e.getRoll() + (float) (Math.sin(s * 53 + 2.1) * amp * 0.8));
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
