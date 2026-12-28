package com.breachpoint.client;

import com.breachpoint.BpItems;
import com.breachpoint.grenade.GrenadeItem;
import com.breachpoint.grenade.GrenadeKind;
import com.breachpoint.net.LoadoutKeyPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Valorant-style loadout on the client, while on a side in a match: three weapon slots (1 primary, 2 secondary,
 * 3 knife), grenades on Q / E / X, the charge or kit on 4 (hold), F to swap for a weapon on the floor.
 * No inventory screen and no off hand; Y drops the gun in your hands for a teammate.
 */
public final class LoadoutClient {
    private LoadoutClient() {}

    static final String CAT = "key.categories.breachpoint";
    public static final KeyMapping PICKUP = key("pickup", GLFW.GLFW_KEY_F);
    public static final KeyMapping FRAG = key("frag", GLFW.GLFW_KEY_Q);
    public static final KeyMapping SMOKE = key("smoke", GLFW.GLFW_KEY_E);
    public static final KeyMapping FLASH = key("flash", GLFW.GLFW_KEY_X);
    public static final KeyMapping BOMB = key("bomb", GLFW.GLFW_KEY_4);
    public static final KeyMapping DROP = key("drop", GLFW.GLFW_KEY_Y);
    public static final KeyMapping[] ALL = {PICKUP, FRAG, SMOKE, FLASH, BOMB, DROP};
    private static boolean bombDown;

    private static KeyMapping key(String name, int glfw) {
        return new KeyMapping("key.breachpoint." + name, InputConstants.Type.KEYSYM, glfw, CAT);
    }

    /** On a side in a match (the server keeps the slots fixed; this keeps the client in step). */
    public static boolean active() {
        return ClientState.hud.active() && !ClientState.hud.side().isEmpty() && Minecraft.getInstance().player != null;
    }

    /** Before vanilla handles keys: our keys share Q, E, F and 4 with vanilla's drop, inventory, off hand and slot 4. */
    public static void preTick(ClientTickEvent.Pre e) {
        if (!active()) {
            if (bombDown) send(LoadoutKeyPayload.BOMB, false);
            bombDown = false;
            return;
        }
        var o = Minecraft.getInstance().options;
        while (o.keyDrop.consumeClick()) {} // Q is the frag key in a match; guns are dropped with Y
        while (o.keyInventory.consumeClick()) {}
        while (o.keySwapOffhand.consumeClick()) {}
        for (int i = 3; i < 9; i++) while (o.keyHotbarSlots[i].consumeClick()) {}
    }

    public static void postTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!active()) {
            for (KeyMapping k : ALL) while (k.consumeClick()) {}
            return;
        }
        while (PICKUP.consumeClick()) send(LoadoutKeyPayload.PICKUP, true);
        while (DROP.consumeClick()) send(LoadoutKeyPayload.DROP, true);
        while (FRAG.consumeClick()) send(LoadoutKeyPayload.FRAG, true);
        while (SMOKE.consumeClick()) send(LoadoutKeyPayload.SMOKE, true);
        while (FLASH.consumeClick()) send(LoadoutKeyPayload.FLASH, true);
        while (BOMB.consumeClick()) {}
        boolean down = BOMB.isDown() && mc.screen == null;
        if (down != bombDown) {
            bombDown = down;
            send(LoadoutKeyPayload.BOMB, down);
        }
        Inventory inv = mc.player.getInventory();
        if (inv.selected > 2) inv.selected = 0;
    }

    /** The mouse wheel cycles the three weapons. */
    public static void onScroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.screen != null || mc.player.isSpectator() || e.getScrollDeltaY() == 0) return;
        e.setCanceled(true);
        Inventory inv = mc.player.getInventory();
        int step = e.getScrollDeltaY() > 0 ? -1 : 1;
        int sel = inv.selected;
        for (int i = 0; i < 3; i++) {
            sel = Math.floorMod(sel + step, 3);
            if (!inv.items.get(sel).isEmpty()) break;
        }
        inv.selected = sel;
    }

    public static void onScreen(ScreenEvent.Opening e) {
        if (active() && e.getNewScreen() instanceof InventoryScreen) e.setCanceled(true);
    }

    public static void onLayer(RenderGuiLayerEvent.Pre e) {
        if (active() && e.getName().equals(VanillaGuiLayers.HOTBAR) && !Minecraft.getInstance().player.isSpectator()) {
            e.setCanceled(true);
            render(e.getGuiGraphics());
        }
    }

    private static void send(int key, boolean down) {
        var c = Minecraft.getInstance().getConnection();
        if (c != null && c.hasChannel(LoadoutKeyPayload.TYPE)) PacketDistributor.sendToServer(new LoadoutKeyPayload(key, down));
    }

    // ---- the HUD: three weapon slots bottom centre, grenades and charge/kit beside them ----

    static final int SLOT = 22;

    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        Font font = mc.font;
        Inventory inv = mc.player.getInventory();
        int w = g.guiWidth(), H = g.guiHeight();
        int x0 = w / 2 - (3 * SLOT + 4) / 2, y = H - SLOT - 1;
        for (int i = 0; i < 3; i++) {
            int x = x0 + i * (SLOT + 2);
            boolean sel = inv.selected == i;
            g.fill(x, y, x + SLOT, y + SLOT, sel ? 0xD0303C48 : 0xA0101418);
            g.renderOutline(x, y, SLOT, SLOT, sel ? 0xFFFFFFFF : 0x60FFFFFF);
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty()) g.renderItem(s, x + 3, y + 3);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, String.valueOf(i + 1), x + 2, y + 1, sel ? 0xFFFFD060 : 0xFFB0B8C0, true);
            g.pose().popPose();
        }
        int gx = x0 + 3 * (SLOT + 2) + 6;
        gx = pocket(g, font, gx, y, BpItems.FRAG.get().getDefaultInstance(), count(inv, GrenadeKind.FRAG), FRAG);
        gx = pocket(g, font, gx, y, BpItems.SMOKE.get().getDefaultInstance(), count(inv, GrenadeKind.SMOKE), SMOKE);
        gx = pocket(g, font, gx, y, BpItems.FLASH.get().getDefaultInstance(), count(inv, GrenadeKind.FLASH), FLASH);
        ItemStack special = find(inv, BpItems.BREACH_CHARGE.get().getDefaultInstance());
        if (special.isEmpty()) special = find(inv, BpItems.DEFUSE_KIT.get().getDefaultInstance());
        if (!special.isEmpty()) {
            int sx = x0 - SLOT - 8;
            g.fill(sx, y, sx + SLOT, y + SLOT, bombDown ? 0xD0503020 : 0xA0101418);
            g.renderOutline(sx, y, SLOT, SLOT, 0x80FFD060);
            g.renderItem(special, sx + 3, y + 3);
            keyLabel(g, font, sx, y, BOMB);
        }
    }

    private static int pocket(GuiGraphics g, Font font, int x, int y, ItemStack icon, int n, KeyMapping key) {
        int s = SLOT;
        g.fill(x, y, x + s, y + s, 0xA0101418);
        g.renderOutline(x, y, s, s, n > 0 ? 0x60FFFFFF : 0x30FFFFFF);
        g.renderItem(icon, x + 3, y + 3);
        if (n == 0) g.fill(x + 1, y + 1, x + s - 1, y + s - 1, 0xB0101418);
        if (n > 1) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, String.valueOf(n), x + s - 1 - font.width(String.valueOf(n)), y + s - 9, 0xFFFFFFFF, true);
            g.pose().popPose();
        }
        keyLabel(g, font, x, y, key);
        return x + s + 2;
    }

    private static void keyLabel(GuiGraphics g, Font font, int x, int y, KeyMapping key) {
        String k = key.getTranslatedKeyMessage().getString();
        if (k.length() > 3) k = k.substring(0, 3);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // above the item icon
        g.drawString(font, k, x + 2, y + 1, 0xFFFFD060, true);
        g.pose().popPose();
    }

    private static int count(Inventory inv, GrenadeKind kind) {
        int n = 0;
        for (ItemStack s : inv.items) if (s.getItem() instanceof GrenadeItem gi && gi.kind == kind) n += s.getCount();
        return n;
    }

    private static ItemStack find(Inventory inv, ItemStack like) {
        for (ItemStack s : inv.items) if (s.is(like.getItem())) return s;
        return ItemStack.EMPTY;
    }
}
