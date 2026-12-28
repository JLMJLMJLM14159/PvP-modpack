package com.breachpoint.match;

import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The fixed loadout in a match: slot 1 primary, 2 secondary, 3 knife. Grenades, the charge and the kit are carried
 * off the hotbar (used with their keys); ammo is kept inside each gun. Run every tick for players in a match.
 */
public final class Slots {
    private Slots() {}
    public static final int PRIMARY = 0, SECONDARY = 1, KNIFE = 2, HOTBAR = 3;
    static final int STORE = -1, DISCARD = -2, POCKET_START = 9;

    /** Where an item belongs: a hotbar slot, the pockets (STORE), or nowhere (DISCARD: ammo items). */
    public static int slotFor(ItemStack s) {
        if (GunItems.isKnife(s)) return KNIFE;
        var gun = GunItems.gunId(s);
        if (gun.isPresent()) return ShopService.isPistol(gun.get()) ? SECONDARY : PRIMARY;
        if (GunItems.ammoId(s).isPresent()) return DISCARD;
        return STORE;
    }

    public static void arrange(ServerPlayer p) {
        var inv = p.getInventory();
        List<ItemStack> loose = new ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s.isEmpty()) continue;
            int want = slotFor(s);
            boolean ok = i < 9 ? want == i : want == STORE;
            if (!ok) {
                loose.add(s);
                inv.items.set(i, ItemStack.EMPTY);
            }
        }
        if (!inv.offhand.get(0).isEmpty()) {
            loose.add(inv.offhand.get(0));
            inv.offhand.set(0, ItemStack.EMPTY);
        }
        for (ItemStack s : loose) {
            int want = slotFor(s);
            if (want == DISCARD) continue;
            if (want >= 0) {
                if (inv.items.get(want).isEmpty()) inv.items.set(want, s);
                else p.drop(s, false, false); // a second primary: it goes on the floor (F to swap)
            } else {
                int free = -1;
                for (int i = POCKET_START; i < inv.items.size() && free < 0; i++) if (inv.items.get(i).isEmpty()) free = i;
                if (free >= 0) inv.items.set(free, s);
            }
        }
        if (inv.selected > KNIFE) select(p, !inv.items.get(PRIMARY).isEmpty() ? PRIMARY : !inv.items.get(SECONDARY).isEmpty() ? SECONDARY : KNIFE);
    }

    public static void select(ServerPlayer p, int slot) {
        p.getInventory().selected = slot;
        if (p.connection != null) p.connection.send(new ClientboundSetCarriedItemPacket(slot));
    }

    /** Players this applies to: on a side in the current match. */
    public static boolean applies(ServerPlayer p) {
        return MatchManager.get().map(m -> m.sideOf(p.getUUID()).isPresent()).orElse(false);
    }
}
