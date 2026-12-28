package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.BpItems;
import com.breachpoint.core.DeathmatchRules;
import com.breachpoint.core.Phase;
import com.breachpoint.core.PurchaseResult;
import com.breachpoint.core.Side;
import com.breachpoint.core.WeaponCategory;
import com.breachpoint.match.KillCredit;
import com.breachpoint.match.MatchManager;
import com.breachpoint.match.Slots;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.Optional;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Deathmatch: free buying, max grenades, instant respawn with your inventory, refills on a kill, first team to the kill target. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class DeathmatchGameTests {
    static Setup startDeathmatch(GameTestHelper h, int killTarget) {
        ServerPlayer atk = TestPlayers.join(h, "atk");
        ServerPlayer def = TestPlayers.join(h, "def");
        Teams.put(atk, Side.ATTACKERS);
        Teams.put(def, Side.DEFENDERS);
        h.getLevel().getServer().setPvpAllowed(true);
        Optional<String> err = MatchManager.start(h.getLevel().getServer(), arena(h), new DeathmatchRules(), false, killTarget);
        if (err.isPresent()) throw new AssertionError("start failed: " + err.get());
        return new Setup(atk, def, MatchManager.get().orElseThrow());
    }

    static void kill(Setup s, ServerPlayer killer, ServerPlayer victim) {
        s.m().onDeath(victim, new KillCredit.Hit(killer.getUUID(), WeaponCategory.RIFLE, Component.literal("AK-47"), false, 0));
    }

    static Map<String, Integer> grenades(ServerPlayer p) { return ShopService.loadout(p).grenades(); }

    @GameTest(template = "arena16", batch = "bp_dm_start")
    public static void everyoneStartsWithMaxGrenadesAndBuysForFree(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        try {
            eq(Map.of("frag", 1, "smoke", 1, "flash", 2), grenades(s.atk()), "attacker's grenades");
            eq(Map.of("frag", 1, "smoke", 1, "flash", 2), grenades(s.def()), "defender's grenades");
            check(s.atk().getInventory().items.stream().noneMatch(st -> st.is(BpItems.BREACH_CHARGE.get())), "no charge in deathmatch");
            check(s.m().unlimitedMoney(), "money is unlimited");
            int before = s.m().economy.money(s.atk().getUUID());
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ai_awp"), "buy an AWP");
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "swap it for an AK");
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "vest_helmet"), "and armour");
            eq(before, s.m().economy.money(s.atk().getUUID()), "nothing was spent or sold");
            eq(Optional.of("tacz:ak47"), GunItems.gunId(s.atk().getInventory().getItem(Slots.PRIMARY)), "AK in slot 1");
            eq(PurchaseResult.WRONG_TEAM, ShopService.buy(s.def(), "defuse_kit"), "no defuse kits without a bomb");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_buy")
    public static void buyingWorksInSpawnAllMatchButNotOutside(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        try {
            seconds(s.m(), 21);
            eq(Phase.LIVE, s.m().flow.phase(), "live");
            seconds(s.m(), 30);
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "ak47"), "buy in spawn 30 s into the match");
            Vec3 mid = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 8)));
            s.atk().teleportTo(mid.x, mid.y, mid.z);
            eq(PurchaseResult.NOT_IN_BUY_ZONE, ShopService.buy(s.atk(), "ai_awp"), "no buying outside spawn");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_respawn")
    public static void deadPlayersRespawnAtOnceInTheirSpawnKeepingTheirGuns(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        try {
            seconds(s.m(), 21);
            eq(PurchaseResult.OK, ShopService.buy(s.def(), "ak47"), "defender buys an AK");
            Vec3 mid = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 8)));
            s.def().teleportTo(mid.x, mid.y, mid.z);
            s.def().setHealth(4);
            kill(s, s.atk(), s.def());
            check(s.m().isAlive(s.def().getUUID()), "the defender is back in at once");
            eq(GameType.ADVENTURE, s.def().gameMode.getGameModeForPlayer(), "not a spectator");
            check(s.def().position().distanceTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 13)))) < 1.5, "back in the defenders' spawn, was " + s.def().position());
            eq(s.def().getMaxHealth(), s.def().getHealth(), "full health");
            eq(Optional.of("tacz:ak47"), GunItems.gunId(s.def().getInventory().getItem(Slots.PRIMARY)), "kept the AK");
            check(GunItems.isKnife(s.def().getInventory().getItem(Slots.KNIFE)), "kept the knife");
            check(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, s.m().arena.bounds == null
                    ? s.def().getBoundingBox().inflate(20) : s.m().arena.bounds.aabb()).isEmpty(), "nothing dropped");
            check(s.m().spawnProtected(s.def().getUUID()), "spawn protection");
            check(!s.def().hurt(h.getLevel().damageSources().playerAttack(s.atk()), 5), "can't be hurt right after respawning");
            eq(1, s.m().flow.score(Side.ATTACKERS), "the kill scored for the attackers");
            eq(Phase.LIVE, s.m().flow.phase(), "no round end when a whole team is dead");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_refill")
    public static void aKillRefillsTheKillersAmmoAndGrenades(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        try {
            seconds(s.m(), 21);
            ItemStack glock = s.atk().getInventory().getItem(Slots.SECONDARY);
            IGun g = IGun.getIGunOrNull(glock);
            g.setCurrentAmmoCount(glock, 2);
            g.setDummyAmmoAmount(glock, 0);
            for (ItemStack st : s.atk().getInventory().items) if (ShopService.grenadeKind.apply(st).isPresent()) st.setCount(0);
            eq(Map.of(), grenades(s.atk()), "grenades used up");
            kill(s, s.atk(), s.def());
            ItemStack after = s.atk().getInventory().getItem(Slots.SECONDARY);
            eq(17, IGun.getIGunOrNull(after).getCurrentAmmoCount(after), "magazine reloaded");
            check(IGun.getIGunOrNull(after).getDummyAmmoAmount(after) >= 30, "reserve refilled");
            eq(Map.of("frag", 1, "smoke", 1, "flash", 2), grenades(s.atk()), "grenades back to the max");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_falls")
    public static void dyingWithoutAKillerDoesNotScoreOrRefill(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        try {
            seconds(s.m(), 21);
            for (ItemStack st : s.atk().getInventory().items) if (ShopService.grenadeKind.apply(st).isPresent()) st.setCount(0);
            s.m().onDeath(s.def(), null, "fell out of the arena");
            check(s.m().isAlive(s.def().getUUID()), "respawned");
            eq(0, s.m().flow.score(Side.ATTACKERS), "no score");
            eq(0, s.m().flow.score(Side.DEFENDERS), "no score");
            eq(Map.of(), grenades(s.atk()), "nobody got a refill");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_end")
    public static void theFirstTeamToTheKillTargetWins(GameTestHelper h) {
        Setup s = startDeathmatch(h, 2);
        try {
            eq(2, s.m().flow.killTarget(), "kill target from the start command");
            seconds(s.m(), 21);
            kill(s, s.atk(), s.def());
            kill(s, s.def(), s.atk());
            check(MatchManager.get().isPresent(), "1 - 1: still going");
            kill(s, s.atk(), s.def());
            check(MatchManager.get().isEmpty(), "2 kills: the attackers win and the match ends");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_dm_join")
    public static void someoneJoiningMidMatchPlaysStraightAway(GameTestHelper h) {
        Setup s = startDeathmatch(h, 50);
        ServerPlayer late = TestPlayers.join(h, "late");
        try {
            seconds(s.m(), 30);
            s.m().addPlayer(late, Side.ATTACKERS);
            check(s.m().isAlive(late.getUUID()), "in the game at once");
            eq(GameType.ADVENTURE, late.gameMode.getGameModeForPlayer(), "not a spectator");
            eq(Optional.of("tacz:glock_17"), GunItems.gunId(late.getInventory().getItem(Slots.SECONDARY)), "starter pistol");
            eq(Map.of("frag", 1, "smoke", 1, "flash", 2), grenades(late), "max grenades");
        } finally {
            cleanup(h, s.atk(), s.def(), late);
        }
        h.succeed();
    }
}
