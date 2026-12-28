package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.core.PurchaseResult;
import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

import static com.breachpoint.gametest.MatchGameTests.*;

@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class ShopGameTests {
    static long countGun(net.minecraft.server.level.ServerPlayer p, String id) {
        return p.getInventory().items.stream().filter(s -> GunItems.gunId(s).equals(Optional.of(id))).count();
    }

    @GameTest(template = "arena16", batch = "bp_shop_ak")
    public static void buyAk47AsAttackerGivesGunAndAmmo(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 1900);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "buy");
            eq(0, s.m().economy.money(s.atk().getUUID()), "money left");
            eq(1L, countGun(s.atk(), "tacz:ak47"), "has the AK");
            int ammo = RoundFixGameTests.ammo(s.atk(), "tacz:ak47");
            check(ammo >= 60, "two spare magazines of ammo inside the gun, got " + ammo);
            eq(PurchaseResult.WRONG_TEAM, ShopService.buy(s.def(), "ak47"), "defenders can't buy the AK");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_shop_zone")
    public static void buyOutsideZoneRefused(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            BlockPos mid = h.absolutePos(new BlockPos(8, 1, 8));
            s.atk().teleportTo(h.getLevel(), mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, 0, 0);
            eq(PurchaseResult.NOT_IN_BUY_ZONE, ShopService.buy(s.atk(), "p320"), "outside the buy zone");
            eq(800, s.m().economy.money(s.atk().getUUID()), "money unchanged");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_shop_time")
    public static void buyAfter15sOfLiveRefused(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20 + 14);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "p320"), "still buy time 14 s into the round");
            seconds(s.m(), 1);
            eq(PurchaseResult.NOT_BUY_TIME, ShopService.buy(s.atk(), "cz75"), "buy time over after 15 s");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_shop_swap")
    public static void secondPrimaryReplacesTheFirstWithoutDropping(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 9000);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "buy AK");
            int akSlot = slotOf(s.atk(), "tacz:ak47");
            int before = s.m().economy.money(s.atk().getUUID());
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "aug"), "buy AUG");
            eq(before - 3000 + 2700 / 2, s.m().economy.money(s.atk().getUUID()), "the AK is sold for half its price");
            eq(0L, countGun(s.atk(), "tacz:ak47"), "AK no longer carried");
            eq(1L, countGun(s.atk(), "tacz:aug"), "AUG carried");
            eq(akSlot, slotOf(s.atk(), "tacz:aug"), "AUG takes the AK's slot");
            boolean dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, s.atk().getBoundingBox().inflate(8))
                    .stream().anyMatch(e -> GunItems.isGun(e.getItem()) || GunItems.ammoId(e.getItem()).isPresent());
            check(!dropped, "nothing dropped on the ground");
            check(RoundFixGameTests.ammo(s.atk(), "tacz:aug") > 0, "the AUG's spare ammo");
            eq(1L, countGun(s.atk(), "tacz:glock_17"), "pistol kept");
            before = s.m().economy.money(s.atk().getUUID());
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "deagle"), "buy a pistol");
            eq(before - 700 + 200 / 2, s.m().economy.money(s.atk().getUUID()), "the Glock is sold for half its price");
            eq(0L, countGun(s.atk(), "tacz:glock_17"), "Glock replaced");
            check(RoundFixGameTests.ammo(s.atk(), "tacz:aug") > 0, "AUG ammo kept when buying a pistol");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    static int slotOf(net.minecraft.server.level.ServerPlayer p, String id) {
        var items = p.getInventory().items;
        for (int i = 0; i < items.size(); i++) if (GunItems.gunId(items.get(i)).equals(Optional.of(id))) return i;
        return -1;
    }

    @GameTest(template = "arena16", batch = "bp_shop_armor")
    public static void armorIsWorn(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 1000);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "vest_helmet"), "buy vest + helmet");
            check(s.atk().getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "vest worn");
            check(s.atk().getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "helmet worn");
            eq(PurchaseResult.ALREADY_OWNED, ShopService.buy(s.atk(), "vest"), "vest already owned");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_shop_nomatch")
    public static void noMatchNoBuying(GameTestHelper h) {
        var p = TestPlayers.join(h, "lone");
        try {
            eq(PurchaseResult.NOT_BUY_TIME, ShopService.buy(p, "p320"), "no match running");
        } finally {
            cleanup(h, p);
        }
        h.succeed();
    }
}
