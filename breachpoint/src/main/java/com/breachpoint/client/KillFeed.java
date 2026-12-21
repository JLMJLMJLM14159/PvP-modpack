package com.breachpoint.client;

import com.breachpoint.net.KillFeedPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayDeque;
import java.util.Deque;

/** Top-right kill feed: the last 5 kills, 6 seconds each. */
public final class KillFeed {
    private KillFeed() {}

    static final int MAX = 5;
    static final long SHOW_MS = 6000;
    private record Entry(KillFeedPayload kill, long at) {}
    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();

    public static void onKill(KillFeedPayload p) {
        Minecraft.getInstance().execute(() -> {
            ENTRIES.addLast(new Entry(p, System.currentTimeMillis()));
            while (ENTRIES.size() > MAX) ENTRIES.removeFirst();
        });
    }

    static void clear() { ENTRIES.clear(); }

    static int sideColor(String side) {
        return switch (side) {
            case "attackers" -> 0xFFFF6A5A;
            case "defenders" -> 0xFF5AC8FF;
            default -> 0xFFDDDDDD;
        };
    }

    static void render(GuiGraphics g, Font font, int screenW) {
        long now = System.currentTimeMillis();
        ENTRIES.removeIf(e -> now - e.at > SHOW_MS);
        int y = 6;
        String self = Minecraft.getInstance().player == null ? "" : Minecraft.getInstance().player.getScoreboardName();
        for (Entry e : ENTRIES) {
            KillFeedPayload k = e.kill;
            boolean nobody = k.killer().isEmpty();
            String weapon = nobody ? k.weapon() : k.weapon() + (k.headshot() ? " ◎" : "");
            int w = (nobody ? 0 : font.width(k.killer()) + 6) + font.width("[" + weapon + "]") + 6 + font.width(k.victim());
            int x = screenW - 6 - w - 8;
            boolean mine = self.equals(k.killer()) || self.equals(k.victim());
            g.fill(x, y, x + w + 8, y + 13, 0x90000000);
            if (mine) g.renderOutline(x, y, w + 8, 13, self.equals(k.killer()) ? 0xC0FFFFFF : 0xC0FF4040);
            int cx = x + 4;
            if (!nobody) {
                g.drawString(font, k.killer(), cx, y + 3, sideColor(k.killerSide()));
                cx += font.width(k.killer()) + 6;
            }
            if (nobody) {
                g.drawString(font, k.victim(), cx, y + 3, sideColor(k.victimSide()));
                cx += font.width(k.victim()) + 6;
                g.drawString(font, weapon, cx, y + 3, 0xFFB0B0B0);
            } else {
                g.drawString(font, "[" + weapon + "]", cx, y + 3, 0xFFE8E8E8);
                cx += font.width("[" + weapon + "]") + 6;
                g.drawString(font, k.victim(), cx, y + 3, sideColor(k.victimSide()));
            }
            y += 15;
        }
    }
}
