package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.BpItems;
import com.breachpoint.bomb.BombService;
import com.breachpoint.core.BombState;
import com.breachpoint.core.PurchaseResult;
import com.breachpoint.grenade.GrenadeEntity;
import com.breachpoint.grenade.GrenadeItem;
import com.breachpoint.grenade.GrenadeKind;
import com.breachpoint.match.Slots;
import com.breachpoint.match.WeaponPickup;
import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Valorant-style loadout: primary, secondary, knife in fixed slots; ammo inside the gun; keys for grenades and the charge; F swaps guns. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class LoadoutGameTests {
    static Optional<String> gunIn(ServerPlayer p, int slot) { return GunItems.gunId(p.getInventory().getItem(slot)); }

    static boolean anyAmmoItems(ServerPlayer p) {
        return p.getInventory().items.stream().anyMatch(s -> GunItems.ammoId(s).isPresent());
    }

    @GameTest(template = "arena16", batch = "bp_slots_kit")
    public static void starterKitIsInFixedSlotsWithAmmoInTheGun(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            eq(Optional.of("tacz:glock_17"), gunIn(s.atk(), Slots.SECONDARY), "pistol in slot 2");
            check(GunItems.isKnife(s.atk().getInventory().getItem(Slots.KNIFE)), "knife in slot 3");
            check(s.atk().getInventory().getItem(Slots.PRIMARY).isEmpty(), "no primary yet");
            for (int i = Slots.HOTBAR; i < 9; i++) check(s.atk().getInventory().getItem(i).isEmpty(), "hotbar slot " + (i + 1) + " is empty");
            check(!anyAmmoItems(s.atk()), "no ammo items: the reserve is inside the gun");
            ItemStack glock = s.atk().getInventory().getItem(Slots.SECONDARY);
            IGun g = IGun.getIGunOrNull(glock);
            check(g.useDummyAmmo(glock), "the gun keeps its own reserve");
            check(g.getDummyAmmoAmount(glock) >= 30, "two spare magazines in reserve, got " + g.getDummyAmmoAmount(glock));
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_buy")
    public static void boughtItemsGoToTheirPlace(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 9000);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "buy AK");
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "frag"), "buy frag");
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "cz75"), "buy CZ");
            eq(Optional.of("tacz:ak47"), gunIn(s.atk(), Slots.PRIMARY), "AK in slot 1");
            eq(Optional.of("tacz:cz75"), gunIn(s.atk(), Slots.SECONDARY), "CZ replaced the Glock in slot 2");
            check(GunItems.isKnife(s.atk().getInventory().getItem(Slots.KNIFE)), "knife still in slot 3");
            for (int i = Slots.HOTBAR; i < 9; i++) check(s.atk().getInventory().getItem(i).isEmpty(), "hotbar slot " + (i + 1) + " is empty");
            check(!anyAmmoItems(s.atk()), "no ammo items");
            eq(1, ShopService.loadout(s.atk()).grenades().getOrDefault("frag", 0), "the frag is carried, off the hotbar");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_arrange")
    public static void strayItemsAndSlotsAreFixed(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            var inv = s.atk().getInventory();
            ItemStack glock = inv.getItem(Slots.SECONDARY).copy();
            inv.setItem(Slots.SECONDARY, ItemStack.EMPTY);
            inv.setItem(6, glock);
            inv.setItem(4, new ItemStack(BpItems.FLASH.get()));
            inv.selected = 7;
            Slots.arrange(s.atk());
            eq(Optional.of("tacz:glock_17"), gunIn(s.atk(), Slots.SECONDARY), "the pistol is put back in slot 2");
            check(inv.getItem(4).isEmpty() && inv.getItem(6).isEmpty(), "hotbar cleared");
            eq(1, ShopService.loadout(s.atk()).grenades().getOrDefault("flash", 0), "the flash is kept off the hotbar");
            check(inv.selected <= Slots.KNIFE, "the selected slot is one of the three, got " + inv.selected);
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_refill")
    public static void refillRestoresTheReserveInsideTheGun(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            ItemStack glock = s.atk().getInventory().getItem(Slots.SECONDARY);
            IGun g = IGun.getIGunOrNull(glock);
            int full = g.getDummyAmmoAmount(glock);
            g.setDummyAmmoAmount(glock, 0);
            g.setCurrentAmmoCount(glock, 0);
            ShopService.refillAmmo(s.atk());
            glock = s.atk().getInventory().getItem(Slots.SECONDARY);
            eq(full, g.getDummyAmmoAmount(glock), "reserve refilled");
            check(g.getCurrentAmmoCount(glock) > 0, "magazine refilled");
            check(!anyAmmoItems(s.atk()), "no ammo items");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_pickup")
    public static void pickupKeySwapsForTheGunOnTheFloor(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            ItemStack awp = GunItems.gunWithAmmo("tacz:ai_awp", 1).get(0);
            ItemStack ak = GunItems.gunWithAmmo("tacz:ak47", 1).get(0);
            s.atk().getInventory().setItem(Slots.PRIMARY, ak);
            Vec3 at = s.atk().position();
            ItemEntity floor = new ItemEntity(h.getLevel(), at.x + 1, at.y, at.z, awp);
            h.getLevel().addFreshEntity(floor);
            eq(Optional.empty(), WeaponPickup.tryPickup(s.atk()), "pickup refusal");
            eq(Optional.of("tacz:ai_awp"), gunIn(s.atk(), Slots.PRIMARY), "now holding the AWP in slot 1");
            eq(Slots.PRIMARY, s.atk().getInventory().selected, "switched to it");
            check(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(at)).inflate(3),
                    e -> GunItems.gunId(e.getItem()).equals(Optional.of("tacz:ak47"))).size() == 1, "the AK is on the floor");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_nopickup")
    public static void walkingOverAGunDoesNotPickItUp(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            ItemStack awp = GunItems.gunWithAmmo("tacz:ai_awp", 1).get(0);
            ItemEntity floor = new ItemEntity(h.getLevel(), s.atk().getX(), s.atk().getY(), s.atk().getZ(), awp);
            floor.setNoPickUpDelay();
            h.getLevel().addFreshEntity(floor);
            floor.playerTouch(s.atk());
            check(floor.isAlive(), "the gun stays on the floor");
            check(s.atk().getInventory().getItem(Slots.PRIMARY).isEmpty(), "no primary picked up");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_throw")
    public static void grenadeKeyThrowsOnlyOnceTheRoundIsLive(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 1000);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "smoke"), "buy smoke");
            check(GrenadeItem.throwFrom(s.atk(), GrenadeKind.SMOKE).isPresent(), "refused in the buy phase");
            seconds(s.m(), 20);
            check(GrenadeItem.throwFrom(s.atk(), GrenadeKind.FRAG).isPresent(), "refused: no frag carried");
            eq(Optional.empty(), GrenadeItem.throwFrom(s.atk(), GrenadeKind.SMOKE), "smoke thrown");
            eq(0, ShopService.loadout(s.atk()).grenades().getOrDefault("smoke", 0), "smoke used up");
            check(!h.getLevel().getEntitiesOfClass(GrenadeEntity.class, s.atk().getBoundingBox().inflate(5)).isEmpty(), "a grenade is in the air");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_bombkey")
    public static void holdingTheBombKeyPlantsAndDefuses(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 2)));
            s.atk().teleportTo(v.x, v.y, v.z);
            s.atk().setOnGround(true);
            check(s.atk().getInventory().getItem(s.atk().getInventory().selected).isEmpty() || !BombService.isCharge(s.atk().getMainHandItem()), "not holding the charge");
            BombService.bombKey(s.atk(), true);
            for (int i = 0; i < 80; i++) s.m().tick();
            eq(BombState.PLANTED, s.m().bomb(), "planted by holding the key for 4 s");
            BombService.bombKey(s.atk(), false);
            Vec3 d = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 3)));
            s.def().teleportTo(d.x, d.y, d.z);
            BombService.bombKey(s.def(), true);
            for (int i = 0; i < BombService.DEFUSE_TICKS + 2; i++) s.m().tick();
            eq(BombState.DEFUSED, s.m().bomb(), "defused by holding the key");
        } finally {
            BombService.bombKey(s.def(), false);
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_slots_drop")
    public static void gunsCanBeDroppedForATeammateButNotTheKnife(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            var inv = s.atk().getInventory();
            Slots.select(s.atk(), Slots.KNIFE);
            s.atk().drop(true);
            check(GunItems.isKnife(inv.getItem(Slots.KNIFE)), "the knife stays");
            Slots.select(s.atk(), Slots.SECONDARY);
            s.atk().drop(true);
            check(inv.getItem(Slots.SECONDARY).isEmpty(), "the pistol was dropped");
            check(!h.getLevel().getEntitiesOfClass(ItemEntity.class, s.atk().getBoundingBox().inflate(4), e -> GunItems.isGun(e.getItem())).isEmpty(),
                    "the pistol is on the floor for a teammate");
            int before = ShopService.loadout(s.atk()).grenades().getOrDefault("flash", 0);
            s.atk().drop(new ItemStack(BpItems.FLASH.get()), false); // what /give does for its pickup animation
            inv.add(new ItemStack(BpItems.FLASH.get()));
            eq(before + 1, ShopService.loadout(s.atk()).grenades().getOrDefault("flash", 0), "a given grenade is not doubled");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }
}
