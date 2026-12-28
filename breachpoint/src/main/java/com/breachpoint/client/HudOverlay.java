package com.breachpoint.client;

import com.breachpoint.Breachpoint;
import com.breachpoint.net.HudSyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Supplier;

/** The match HUD: scores and clock top centre, money bottom right, kill feed top right. */
public final class HudOverlay {
    private HudOverlay() {}

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "hud");
    /** Icon shown in place of the clock while the charge is planted (the Breach Charge item once it exists). */
    public static Supplier<ItemStack> chargeIcon = () -> new ItemStack(Items.TNT);
    static final long CHANGE_MS = 3000;
    private static final NumberFormat MONEY = NumberFormat.getIntegerInstance(Locale.US);

    public static void register(RegisterGuiLayersEvent e) {
        e.registerAbove(VanillaGuiLayers.HOTBAR, ID, HudOverlay::render);
        e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "flash"), (g, dt) -> flashOverlay(g));
    }

    static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        HudSyncPayload h = ClientState.hud;
        if (!h.active() || mc.options.hideGui) return;
        Font font = mc.font;
        int w = g.guiWidth(), H = g.guiHeight(), cx = w / 2;

        // ---- top centre: [ATK 3]  1:42  [7 DEF]
        boolean planted = "PLANTED".equals(h.phase());
        int clockW = 44, boxW = 40, top = 4;
        g.fill(cx - clockW / 2, top, cx + clockW / 2, top + 18, 0xB0101418);
        if (planted) {
            g.renderItem(chargeIcon.get(), cx - 19, top + 1);
            String s = String.valueOf(h.seconds());
            g.drawString(font, s, cx + 2, top + 5, (System.currentTimeMillis() / 500) % 2 == 0 ? 0xFFFF3030 : 0xFFFF8080);
        } else {
            String clock = h.seconds() / 60 + ":" + String.format("%02d", h.seconds() % 60);
            int col = "LIVE".equals(h.phase()) && h.seconds() <= 10 ? 0xFFFF5050 : 0xFFFFFFFF;
            g.drawCenteredString(font, clock, cx, top + 5, col);
        }
        int atkX = cx - clockW / 2 - 2 - boxW, defX = cx + clockW / 2 + 2;
        scoreBox(g, font, atkX, top, boxW, "ATK", h.atkScore(), 0xFFE05050, true);
        scoreBox(g, font, defX, top, boxW, "DEF", h.defScore(), 0xFF50B0E0, false);
        aliveSquares(g, atkX + boxW, top + 21, h.atkAlive(), h.atkTotal(), 0xFFE05050, true);
        aliveSquares(g, defX, top + 21, h.defAlive(), h.defTotal(), 0xFF50B0E0, false);
        g.drawCenteredString(font, h.killTarget() > 0 ? "First to " + h.killTarget() : "Round " + h.round(), cx, top + 21, 0xFFB0B8C0);

        if ("BUY".equals(h.phase()) && !h.side().isEmpty()) {
            String banner = "BUY PHASE — press B";
            int bw = font.width(banner) + 16;
            g.fill(cx - bw / 2, top + 33, cx + bw / 2, top + 47, 0xB0101418);
            g.drawCenteredString(font, banner, cx, top + 36, 0xFFFFD060);
        }

        // ---- bottom right: money and last change
        if (!h.side().isEmpty()) {
            String money = h.killTarget() > 0 ? "$ ∞" : "$ " + MONEY.format(h.money());
            int mx = w - 8 - font.width(money), my = H - 20;
            g.fill(mx - 5, my - 4, w - 3, my + 12, 0xB0101418);
            g.drawString(font, money, mx, my, 0xFF7CFC00);
            if (h.killTarget() == 0 && ClientState.changeShownAt > 0 && System.currentTimeMillis() - ClientState.changeShownAt < CHANGE_MS && h.lastChange() != 0) {
                String ch = (h.lastChange() > 0 ? "+" : "−") + MONEY.format(Math.abs(h.lastChange()));
                g.drawString(font, ch, w - 8 - font.width(ch), my - 14, h.lastChange() > 0 ? 0xFF7CFC00 : 0xFFFF5050);
            }
        }

        KillFeed.render(g, font, w);
    }

    /** White screen after a flashbang: solid for the first 40%, then fading out. */
    static void flashOverlay(GuiGraphics g) {
        if (ClientState.flashMs <= 0) return;
        double t = (System.currentTimeMillis() - ClientState.flashAt) / (double) ClientState.flashMs;
        if (t >= 1) return;
        double alpha = t < 0.4 ? 1 : 1 - (t - 0.4) / 0.6;
        int a = (int) Math.round(alpha * 255);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), (a << 24) | 0xFFFFFF);
    }

    private static void scoreBox(GuiGraphics g, Font font, int x, int y, int w, String label, int score, int color, boolean labelFirst) {
        g.fill(x, y, x + w, y + 18, 0xB0101418);
        g.fill(x, y + 16, x + w, y + 18, color);
        String s = String.valueOf(score);
        if (labelFirst) {
            g.drawString(font, label, x + 4, y + 5, color);
            g.drawString(font, s, x + w - 4 - font.width(s), y + 5, 0xFFFFFFFF);
        } else {
            g.drawString(font, s, x + 4, y + 5, 0xFFFFFFFF);
            g.drawString(font, label, x + w - 4 - font.width(label), y + 5, color);
        }
    }

    /** Small squares: filled for alive, hollow for dead. Right-aligned for attackers, left-aligned for defenders. */
    private static void aliveSquares(GuiGraphics g, int edgeX, int y, int alive, int total, int color, boolean rightAligned) {
        for (int i = 0; i < total; i++) {
            int x = rightAligned ? edgeX - (i + 1) * 7 : edgeX + i * 7;
            if (i < alive) g.fill(x, y, x + 5, y + 5, color);
            else g.renderOutline(x, y, 5, 5, 0x80FFFFFF);
        }
    }
}
