package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.BpItems;
import com.breachpoint.core.Phase;
import com.breachpoint.core.PurchaseResult;
import com.breachpoint.core.Side;
import com.breachpoint.core.WeaponCategory;
import com.breachpoint.match.KillCredit;
import com.breachpoint.match.Teams;
import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Ammo each round, hunger, half time. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class RoundFixGameTests {
    /** Spare rounds carried for a gun (its ammo items, not what is in the magazine). */
    static int ammo(ServerPlayer p, String gunId) {
        var want = GunItems.ammoIdOfGun(gunId).orElseThrow();
        List<ItemStack> all = new ArrayList<>(p.getInventory().items);
        all.addAll(p.getInventory().offhand);
        return all.stream().filter(s -> GunItems.ammoId(s).equals(Optional.of(want))).mapToInt(ItemStack::getCount).sum();
    }

    static ItemStack gun(ServerPlayer p, String gunId) {
        return p.getInventory().items.stream().filter(s -> GunItems.gunId(s).equals(Optional.of(gunId))).findFirst().orElseThrow();
    }

    static void killDefender(MatchGameTests.Setup s) {
        s.m().onDeath(s.def(), new KillCredit.Hit(s.atk().getUUID(), WeaponCategory.RIFLE, Component.literal("AK-47"), false, 0));
    }

    @GameTest(template = "arena16", batch = "bp_ammo_reset")
    public static void survivorsGetFullAmmoEveryRound(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.m().economy.add(s.atk().getUUID(), 9000);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "buy AK");
            ItemStack ak = gun(s.atk(), "tacz:ak47");
            int mag = IGun.getIGunOrNull(ak).getCurrentAmmoCount(ak);
            int spare = ammo(s.atk(), "tacz:ak47");
            check(mag > 0 && spare > 0, "starts loaded");
            int glockSpare = ammo(s.atk(), "tacz:glock_17");
            // a firefight: 3 rounds left in the magazine, most of the spare ammo gone, the Glock emptied
            IGun.getIGunOrNull(ak).setCurrentAmmoCount(ak, 3);
            IGun.getIGunOrNull(ak).setBulletInBarrel(ak, false);
            for (ItemStack st : s.atk().getInventory().items) if (GunItems.ammoId(st).isPresent()) st.setCount(1);
            ItemStack glock = gun(s.atk(), "tacz:glock_17");
            int glockMag = IGun.getIGunOrNull(glock).getCurrentAmmoCount(glock);
            IGun.getIGunOrNull(glock).setCurrentAmmoCount(glock, 0);
            seconds(s.m(), 20);
            killDefender(s);
            seconds(s.m(), 5);
            eq(2, s.m().flow.round(), "next round");
            ak = gun(s.atk(), "tacz:ak47");
            eq(mag, IGun.getIGunOrNull(ak).getCurrentAmmoCount(ak), "AK magazine full again");
            check(IGun.getIGunOrNull(ak).hasBulletInBarrel(ak), "round in the chamber");
            eq(spare, ammo(s.atk(), "tacz:ak47"), "AK spare ammo back to what the shop gives");
            glock = gun(s.atk(), "tacz:glock_17");
            eq(glockMag, IGun.getIGunOrNull(glock).getCurrentAmmoCount(glock), "Glock magazine full again");
            eq(glockSpare, ammo(s.atk(), "tacz:glock_17"), "Glock spare ammo, not doubled");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_hunger", timeoutTicks = 40)
    public static void hungerStaysFull(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "hungry");
        p.getFoodData().setFoodLevel(4);
        p.getFoodData().setSaturation(0);
        h.runAfterDelay(3, () -> {
            int food = p.getFoodData().getFoodLevel();
            TestPlayers.leave(p);
            if (food != 20) h.fail("food level, outside a match too: expected 20 but was " + food);
            else h.succeed();
        });
    }

    @GameTest(template = "arena16", batch = "bp_half_time")
    public static void sidesSwitchAtHalfTime(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            int half = s.m().flow.settings().roundsPerHalf();
            for (int r = 1; r <= half; r++) {
                eq(r, s.m().flow.round(), "round");
                eq(Side.ATTACKERS, s.m().sideOf(s.atk().getUUID()).orElseThrow(), "first half side in round " + r);
                seconds(s.m(), 20);
                killDefender(s);
                seconds(s.m(), 5);
            }
            eq(half + 1, s.m().flow.round(), "second half started");
            eq(Phase.BUY, s.m().flow.phase(), "buy phase");
            eq(Side.DEFENDERS, s.m().sideOf(s.atk().getUUID()).orElseThrow(), "first attacker now defends");
            eq(Side.ATTACKERS, s.m().sideOf(s.def().getUUID()).orElseThrow(), "first defender now attacks");
            eq(Optional.of(Side.DEFENDERS), Teams.sideOf(s.atk()), "scoreboard team follows");
            check(s.atk().blockPosition().equals(h.absolutePos(new BlockPos(13, 1, 13))), "at the defender spawn, was " + s.atk().blockPosition());
            check(s.def().blockPosition().equals(h.absolutePos(new BlockPos(2, 1, 2))), "at the attacker spawn, was " + s.def().blockPosition());
            eq(half, s.m().flow.score(Side.DEFENDERS), "their score goes with them");
            eq(0, s.m().flow.score(Side.ATTACKERS), "the other team's score");
            eq(800, s.m().economy.money(s.atk().getUUID()), "money reset");
            check(countGun(s.atk(), "tacz:p320") == 1 && countGun(s.atk(), "tacz:glock_17") == 0, "defender pistol now");
            check(s.def().getInventory().items.stream().anyMatch(st -> st.is(BpItems.BREACH_CHARGE.get())), "new attacker carries the charge");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    static long countGun(ServerPlayer p, String id) { return ShopGameTests.countGun(p, id); }
}
