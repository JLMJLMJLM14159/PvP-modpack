package com.breachpoint.shop;

import com.breachpoint.Breachpoint;
import com.breachpoint.config.BpConfig;
import com.breachpoint.core.*;
import com.breachpoint.match.MatchManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Server side of the buy menu: checks a purchase, takes the money, hands out the items. */
public final class ShopService {
    /** Item makers for kinds added by later features ("defuse_kit", "grenade"), keyed by kind. */
    public static final Map<String, Function<ShopEntry, ItemStack>> MAKERS = new HashMap<>();
    /** Recognises a carried defuse kit. */
    public static Predicate<ItemStack> isDefuseKit = s -> false;
    /** Recognises a carried grenade and its kind ("frag", "smoke", "flash"). */
    public static Function<ItemStack, Optional<String>> grenadeKind = s -> Optional.empty();
    /** Called after a purchase so the client's open menu can refresh. */
    public static java.util.function.Consumer<ServerPlayer> afterPurchase = p -> {};

    private static List<ShopEntry> available = List.of();

    private ShopService() {}

    /** Drops entries whose TaCZ gun isn't loaded (a removed gun pack, a typo in shop.json). Call once the server has started. */
    public static void validate() {
        List<ShopEntry> ok = new ArrayList<>();
        for (ShopEntry e : BpConfig.shop()) {
            if (e.isGun() && !GunItems.gunExists(e.itemId())) {
                Breachpoint.LOGGER.warn("Shop entry {} skipped: TaCZ has no gun {}", e.id(), e.itemId());
                continue;
            }
            ok.add(e);
        }
        available = List.copyOf(ok);
    }

    public static List<ShopEntry> entries() { return available.isEmpty() ? BpConfig.shop() : available; }

    public static Optional<ShopEntry> entry(String id) { return entries().stream().filter(e -> e.id().equals(id)).findFirst(); }

    public static PurchaseResult buy(ServerPlayer p, String entryId) {
        Optional<MatchManager> mm = MatchManager.get();
        Optional<ShopEntry> oe = entry(entryId);
        if (mm.isEmpty() || oe.isEmpty()) return PurchaseResult.NOT_BUY_TIME;
        MatchManager m = mm.get();
        ShopEntry e = oe.get();
        Optional<Side> side = m.sideOf(p.getUUID());
        if (side.isEmpty()) return PurchaseResult.DEAD;
        Loadout l = loadout(p);
        PurchaseResult r = ShopRules.check(e, side.get(), m.economy.money(p.getUUID()), l, m.isBuyTime(), m.inBuyZone(p), m.isAlive(p.getUUID()));
        if (r != PurchaseResult.OK) return r;
        List<ItemStack> items = make(e);
        if (items.isEmpty()) {
            Breachpoint.LOGGER.warn("Could not make the items for shop entry {}", e.id());
            return PurchaseResult.NOT_BUY_TIME;
        }
        if (!m.economy.spend(p.getUUID(), e.price())) return PurchaseResult.NOT_ENOUGH_MONEY;
        give(p, e, items);
        afterPurchase.accept(p);
        MatchManager.onUpdate.accept(m);
        return PurchaseResult.OK;
    }

    /** In a match, grenades can't be picked up past the shop's carry limit (drop, buy again, pick up). */
    public static void registerEvents() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre e) -> {
            if (!(e.getPlayer() instanceof ServerPlayer p) || MatchManager.get().isEmpty()) return;
            ItemStack stack = e.getItemEntity().getItem();
            grenadeKind.apply(stack).ifPresent(kind -> {
                int limit = entries().stream().filter(x -> "grenade".equals(x.itemKind()) && x.itemId().equals(kind))
                        .mapToInt(ShopEntry::carryLimit).findFirst().orElse(Integer.MAX_VALUE);
                int held = loadout(p).grenades().getOrDefault(kind, 0);
                if (held + stack.getCount() > limit) e.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
            });
        });
    }

    /** What the player carries, as the shop rules see it. */
    public static Loadout loadout(ServerPlayer p) {
        Optional<String> primary = Optional.empty(), secondary = Optional.empty();
        boolean kit = false;
        Map<String, Integer> grenades = new HashMap<>();
        List<ItemStack> carried = new java.util.ArrayList<>(p.getInventory().items);
        carried.addAll(p.getInventory().offhand); // F swaps an item there: it still counts
        for (ItemStack s : carried) {
            Optional<String> gun = GunItems.gunId(s);
            if (gun.isPresent()) {
                if (isPistol(gun.get())) { if (secondary.isEmpty()) secondary = gun; }
                else if (primary.isEmpty()) primary = gun;
            }
            if (isDefuseKit.test(s)) kit = true;
            ItemStack st = s;
            grenadeKind.apply(s).ifPresent(k -> grenades.merge(k, st.getCount(), Integer::sum));
        }
        boolean vest = p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE);
        boolean helmet = p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET);
        return new Loadout(primary, secondary, vest, helmet, kit, Map.copyOf(grenades));
    }

    static boolean isPistol(String gunId) {
        return entries().stream().anyMatch(e -> e.isGun() && e.itemId().equals(gunId) && e.category() == ShopCategory.PISTOLS);
    }

    private static List<ItemStack> make(ShopEntry e) {
        return switch (e.itemKind()) {
            case "gun" -> GunItems.gunWithAmmo(e.itemId(), e.spareMagazines());
            case "armor_vest" -> List.of(armor(Items.IRON_CHESTPLATE.getDefaultInstance(), "Kevlar Vest"));
            case "armor_helmet" -> List.of(armor(Items.IRON_CHESTPLATE.getDefaultInstance(), "Kevlar Vest"),
                    armor(Items.IRON_HELMET.getDefaultInstance(), "Helmet"));
            default -> {
                Function<ShopEntry, ItemStack> maker = MAKERS.get(e.itemKind());
                yield maker == null ? List.of() : List.of(maker.apply(e));
            }
        };
    }

    private static ItemStack armor(ItemStack s, String name) {
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        s.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        return s;
    }

    private static void give(ServerPlayer p, ShopEntry e, List<ItemStack> items) {
        var inv = p.getInventory();
        List<ItemStack> rest = new ArrayList<>(items);
        if (e.isGun()) {
            // The new gun takes the old one's slot; the old gun and its spare ammo are gone (nothing on the floor).
            for (int i = 0; i < inv.items.size(); i++) {
                Optional<String> gun = GunItems.gunId(inv.items.get(i));
                if (gun.isPresent() && isPistol(gun.get()) == e.isSecondary()) {
                    inv.items.set(i, rest.remove(0));
                    break;
                }
            }
            removeUnusedAmmo(p);
        }
        for (ItemStack s : rest) {
            if (s.is(Items.IRON_CHESTPLATE)) p.setItemSlot(EquipmentSlot.CHEST, s);
            else if (s.is(Items.IRON_HELMET)) p.setItemSlot(EquipmentSlot.HEAD, s);
            else inv.add(s); // a full inventory just doesn't get it: never dropped
        }
    }

    /** Ammo items for guns the player no longer carries. */
    private static void removeUnusedAmmo(ServerPlayer p) {
        var inv = p.getInventory();
        Set<net.minecraft.resources.ResourceLocation> used = new HashSet<>();
        for (ItemStack s : allSlots(p)) GunItems.gunId(s).flatMap(GunItems::ammoIdOfGun).ifPresent(used::add);
        for (var list : List.of(inv.items, inv.offhand)) {
            for (int i = 0; i < list.size(); i++) {
                Optional<net.minecraft.resources.ResourceLocation> a = GunItems.ammoId(list.get(i));
                if (a.isPresent() && !used.contains(a.get())) list.set(i, ItemStack.EMPTY);
            }
        }
    }

    /** Start of a round: every carried gun gets a full magazine and the shop's spare magazines again. */
    public static void refillAmmo(ServerPlayer p) {
        var inv = p.getInventory();
        for (var list : List.of(inv.items, inv.offhand)) {
            for (int i = 0; i < list.size(); i++) if (GunItems.ammoId(list.get(i)).isPresent()) list.set(i, ItemStack.EMPTY);
        }
        List<ItemStack> spare = new ArrayList<>();
        for (ItemStack s : allSlots(p)) {
            Optional<String> gun = GunItems.gunId(s);
            if (gun.isEmpty()) continue;
            GunItems.fillMagazine(s);
            spare.addAll(GunItems.spareAmmo(gun.get(), spareMagazines(gun.get())));
        }
        spare.forEach(inv::add);
    }

    static int spareMagazines(String gunId) {
        return entries().stream().filter(e -> e.isGun() && e.itemId().equals(gunId)).mapToInt(ShopEntry::spareMagazines).findFirst().orElse(2);
    }

    private static List<ItemStack> allSlots(ServerPlayer p) {
        List<ItemStack> all = new ArrayList<>(p.getInventory().items);
        all.addAll(p.getInventory().offhand);
        return all;
    }

    public static Component describe(PurchaseResult r) {
        return Component.literal(switch (r) {
            case OK -> "Bought";
            case NOT_BUY_TIME -> "You can only buy during the buy phase";
            case NOT_IN_BUY_ZONE -> "You can only buy in your spawn";
            case NOT_ENOUGH_MONEY -> "Not enough money";
            case WRONG_TEAM -> "Your team can't buy that";
            case ALREADY_OWNED -> "You already have that";
            case CARRY_LIMIT -> "You can't carry more of those";
            case DEAD -> "You can buy again next round";
        });
    }
}
