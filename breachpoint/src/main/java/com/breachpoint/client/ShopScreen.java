package com.breachpoint.client;

import com.breachpoint.config.BpConfig;
import com.breachpoint.core.*;
import com.breachpoint.net.BuyPayload;
import com.breachpoint.net.ShopStatePayload;
import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.text.NumberFormat;
import java.util.*;

/** The buy menu: categories on the left, what's for sale on the right. */
public final class ShopScreen extends Screen {
    private static final int W = 380, H = 206, TAB_W = 84, ROW_H = 22;
    private static final Map<String, ItemStack> ICONS = new HashMap<>();
    private static final String[] TAB_NAMES = {"Pistols", "SMGs", "Shotguns", "Rifles", "Snipers", "Heavy", "Gear", "Grenades"};

    private ShopStatePayload state;
    private List<ShopEntry> entries = List.of();
    private ShopCategory tab = ShopCategory.PISTOLS;
    private int left, top;

    private ShopScreen(ShopStatePayload state) {
        super(Component.literal("Buy"));
        setState(state);
    }

    public static void onState(ShopStatePayload p) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen instanceof ShopScreen s) s.setState(p);
            else if (p.open()) mc.setScreen(new ShopScreen(p));
        });
    }

    private void setState(ShopStatePayload p) {
        state = p;
        try {
            entries = BpConfig.parseShopString(p.shopJson());
        } catch (RuntimeException e) {
            entries = List.of();
        }
    }

    @Override protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    private Side side() { return "attackers".equals(state.side()) ? Side.ATTACKERS : Side.DEFENDERS; }

    private Loadout loadout() {
        return new Loadout(opt(state.primary()), opt(state.secondary()), state.vest(), state.helmet(), state.kit(), state.grenades());
    }

    private static Optional<String> opt(String s) { return s.isEmpty() ? Optional.empty() : Optional.of(s); }

    /** Deathmatch: everything is free and both teams can buy every gun (but there's no charge to defuse). */
    private static boolean free() { return ClientState.hud.killTarget() > 0; }

    private PurchaseResult check(ShopEntry e) {
        if (free()) {
            if ("defuse_kit".equals(e.itemKind())) return PurchaseResult.WRONG_TEAM;
            return ShopRules.check(e, e.team().orElse(side()), Integer.MAX_VALUE / 2, loadout(), state.buyTime(), state.inZone(), state.alive());
        }
        return ShopRules.check(e, side(), state.money() + refund(e), loadout(), state.buyTime(), state.inZone(), state.alive());
    }

    /** The gun this entry would replace (same slot), if any. */
    private Optional<ShopEntry> replaces(ShopEntry e) {
        if (!e.isGun()) return Optional.empty();
        String held = e.isSecondary() ? state.secondary() : state.primary();
        return entries.stream().filter(x -> x.isGun() && x.itemId().equals(held)).findFirst();
    }

    /** Buying a gun sells the one it replaces for half its price. */
    private int refund(ShopEntry e) { return free() ? 0 : replaces(e).map(x -> ShopRules.sellBack(x.price())).orElse(0); }

    private List<ShopEntry> shown() { return entries.stream().filter(e -> e.category() == tab).toList(); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.fill(left, top, left + W, top + H, 0xE0101418);
        g.renderOutline(left, top, W, H, 0xFF3A4450);
        int accent = side() == Side.ATTACKERS ? 0xFFE05050 : 0xFF50B0E0;
        g.fill(left, top, left + W, top + 2, accent);
        g.drawString(font, "BUY", left + 8, top + 8, 0xFFFFFF);
        g.drawString(font, side() == Side.ATTACKERS ? "Attackers" : "Defenders", left + 34, top + 8, accent);
        String money = free() ? "$ ∞" : "$" + NumberFormat.getIntegerInstance(Locale.US).format(state.money());
        g.drawString(font, money, left + W - 8 - font.width(money), top + 8, 0x7CFC00);

        // tabs
        ShopCategory[] cats = ShopCategory.values();
        for (int i = 0; i < cats.length; i++) {
            int y = top + 24 + i * 21;
            boolean sel = cats[i] == tab, hover = in(mx, my, left + 6, y, TAB_W, 19);
            g.fill(left + 6, y, left + 6 + TAB_W, y + 19, sel ? 0xFF2C3846 : hover ? 0xFF222A34 : 0xFF181E26);
            if (sel) g.fill(left + 6, y, left + 8, y + 19, accent);
            g.drawString(font, (i + 1) + "  " + TAB_NAMES[i], left + 13, y + 6, sel ? 0xFFFFFF : 0xB0B8C0);
        }

        // rows
        int x0 = left + TAB_W + 14, rowW = W - TAB_W - 22;
        List<ShopEntry> rows = shown();
        Component tooltip = null;
        for (int i = 0; i < rows.size(); i++) {
            ShopEntry e = rows.get(i);
            int y = top + 24 + i * (ROW_H + 3);
            PurchaseResult r = check(e);
            boolean ok = r == PurchaseResult.OK, hover = in(mx, my, x0, y, rowW, ROW_H);
            g.fill(x0, y, x0 + rowW, y + ROW_H, ok ? (hover ? 0xFF2E3B4A : 0xFF1E2731) : 0xFF15191F);
            g.renderItem(icon(e), x0 + 3, y + 3);
            g.drawString(font, e.name(), x0 + 24, y + 7, ok ? 0xFFFFFF : 0x6A7078);
            String price = free() ? "Free" : "$" + NumberFormat.getIntegerInstance(Locale.US).format(e.price());
            g.drawString(font, price, x0 + rowW - 6 - font.width(price), y + 7, ok ? 0x7CFC00 : (r == PurchaseResult.NOT_ENOUGH_MONEY ? 0xC05050 : 0x6A7078));
            Optional<ShopEntry> old = replaces(e);
            if (r != PurchaseResult.ALREADY_OWNED && old.isPresent() && refund(e) > 0) {
                String sell = "sells " + old.get().name() + " +$" + NumberFormat.getIntegerInstance(Locale.US).format(refund(e));
                g.drawString(font, sell, x0 + rowW - 6 - font.width(price) - 8 - font.width(sell), y + 7, ok ? 0x9FC870 : 0x5A6A50);
            }
            if (!ok && r != PurchaseResult.NOT_ENOUGH_MONEY) {
                String why = shortReason(e, r);
                g.drawString(font, why, x0 + rowW - 6 - font.width(price) - 8 - font.width(why), y + 7, 0x8A6A40);
            }
            if (hover && !ok) tooltip = ShopService.describe(r);
        }
        if (rows.isEmpty()) g.drawString(font, "Nothing for sale here", x0 + 6, top + 30, 0x6A7078);

        String footer = !state.message().isEmpty() ? state.message()
                : !state.alive() ? "You can buy again next round"
                : !state.buyTime() ? "Buy time is over"
                : !state.inZone() ? "Go back to your spawn to buy"
                : free() ? "Deathmatch: everything is free   B: close" : "Click to buy (a new gun sells the old one for half)   B: close";
        g.drawString(font, footer, left + 8, top + H - 14, state.message().isEmpty() ? 0x8090A0 : 0xFFD060);
        if (tooltip != null) g.renderTooltip(font, tooltip, mx, my);
    }

    /** A row label short enough to sit between the name and the price; the footer and tooltip give the full reason. */
    private static String shortReason(ShopEntry e, PurchaseResult r) {
        return switch (r) {
            case WRONG_TEAM -> free() ? "No charge" : e.team().map(t -> t == Side.ATTACKERS ? "Attackers only" : "Defenders only").orElse("Other team");
            case ALREADY_OWNED -> "Owned";
            case CARRY_LIMIT -> "Limit reached";
            case NOT_IN_BUY_ZONE -> "Not in spawn";
            case NOT_BUY_TIME -> "Buy time over";
            case DEAD -> "Dead";
            default -> "";
        };
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        ShopCategory[] cats = ShopCategory.values();
        for (int i = 0; i < cats.length; i++) {
            if (in(mx, my, left + 6, top + 24 + i * 21, TAB_W, 19)) { tab = cats[i]; return true; }
        }
        int x0 = left + TAB_W + 14, rowW = W - TAB_W - 22;
        List<ShopEntry> rows = shown();
        for (int i = 0; i < rows.size(); i++) {
            if (in(mx, my, x0, top + 24 + i * (ROW_H + 3), rowW, ROW_H)) {
                PacketDistributor.sendToServer(new BuyPayload(rows.get(i).id()));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (BreachpointClient.SHOP_KEY.matches(key, scan)) { onClose(); return true; }
        if (key >= org.lwjgl.glfw.GLFW.GLFW_KEY_1 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_8) {
            tab = ShopCategory.values()[key - org.lwjgl.glfw.GLFW.GLFW_KEY_1];
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private static ItemStack icon(ShopEntry e) {
        return ICONS.computeIfAbsent(e.id(), k -> switch (e.itemKind()) {
            case "gun" -> GunItems.gunWithAmmo(e.itemId(), 0).stream().findFirst().orElse(new ItemStack(Items.BARRIER));
            case "armor_vest" -> new ItemStack(Items.IRON_CHESTPLATE);
            case "armor_helmet" -> new ItemStack(Items.IRON_HELMET);
            default -> {
                var maker = ShopService.MAKERS.get(e.itemKind());
                yield maker == null ? new ItemStack(Items.BARRIER) : maker.apply(e);
            }
        });
    }
}
