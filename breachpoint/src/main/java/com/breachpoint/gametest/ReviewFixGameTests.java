package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.arena.Arena;
import com.breachpoint.arena.ArenaStore;
import com.breachpoint.BpItems;
import com.breachpoint.core.*;
import com.breachpoint.match.Lobby;
import com.breachpoint.match.MatchManager;
import com.breachpoint.match.Teams;
import com.breachpoint.shop.GunItems;
import com.breachpoint.shop.ShopService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Tests for the findings of the final review. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class ReviewFixGameTests {
    static int run(ServerPlayer p, String cmd) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return p.server.getCommands().getDispatcher().execute(cmd, p.createCommandSourceStack());
    }

    static int runOp(GameTestHelper h, String cmd) {
        try {
            return h.getLevel().getServer().getCommands().getDispatcher().execute(cmd, h.getLevel().getServer().createCommandSourceStack());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return 0;
        }
    }

    @GameTest(template = "arena16", batch = "rv_rejoin_money")
    public static void rejoiningDoesNotGiveStartMoneyAgain(GameTestHelper h) throws Exception {
        Setup s = startMatch(h);
        try {
            run(s.def(), "bp join spectators"); // dies: the round ends, losers get their loss bonus
            run(s.def(), "bp join defenders");
            int after = s.m().economy.money(s.def().getUUID());
            for (int i = 0; i < 3; i++) {
                run(s.def(), "bp join spectators");
                run(s.def(), "bp join defenders");
            }
            eq(after, s.m().economy.money(s.def().getUUID()), "no start money for switching back and forth");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_buy_no_damage")
    public static void noPlayerDamageDuringBuyPhase(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            eq(Phase.BUY, s.m().flow.phase(), "buy phase");
            s.def().hurt(h.getLevel().damageSources().playerAttack(s.atk()), 5f);
            eq(20f, s.def().getHealth(), "defender health while frozen");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_switch_alive")
    public static void switchingSideWhileAliveCountsAsDeath(GameTestHelper h) throws Exception {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            run(s.atk(), "bp join defenders");
            eq(Phase.ROUND_END, s.m().flow.phase(), "round ends: no attackers left");
            eq(1, s.m().flow.score(Side.DEFENDERS), "defenders win the round");
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, s.m().arena.bounds.aabb(), e -> e.getItem().is(BpItems.BREACH_CHARGE.get()));
            eq(1, drops.size(), "the carried charge is dropped, not deleted");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_offhand_flash")
    public static void offhandGrenadesCountTowardTheLimit(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            s.def().setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(BpItems.FLASH.get(), 2));
            eq(PurchaseResult.CARRY_LIMIT, ShopService.buy(s.def(), "flash"), "third flashbang");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_pickup_frag")
    public static void cannotPickUpGrenadesPastTheLimit(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            eq(PurchaseResult.OK, ShopService.buy(s.atk(), "frag"), "buy a frag");
            ItemEntity dropped = new ItemEntity(h.getLevel(), s.atk().getX(), s.atk().getY(), s.atk().getZ(), new ItemStack(BpItems.FRAG.get()));
            dropped.setNoPickUpDelay();
            h.getLevel().addFreshEntity(dropped);
            dropped.playerTouch(s.atk());
            int frags = s.atk().getInventory().countItem(BpItems.FRAG.get());
            eq(1, frags, "frags carried");
            dropped.discard();
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_spectator_reset")
    public static void matchEndResetsPlayersWhoChoseToSpectate(GameTestHelper h) throws Exception {
        Setup s = startMatch(h);
        ServerPlayer watcher = TestPlayers.join(h, "watch");
        try {
            run(watcher, "bp join spectators");
            eq(GameType.SPECTATOR, watcher.gameMode.getGameModeForPlayer(), "spectating during the match");
            s.m().stop();
            eq(GameType.ADVENTURE, watcher.gameMode.getGameModeForPlayer(), "back to adventure after the match");
        } finally {
            cleanup(h, s.atk(), s.def(), watcher);
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_stuck_login")
    public static void loginStuckInSpectatorAfterAMatchIsReset(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "stuck");
        try {
            Teams.put(p, Side.DEFENDERS);
            p.setGameMode(GameType.SPECTATOR); // left mid-match, came back after it ended
            Lobby.onLogin(p);
            eq(GameType.ADVENTURE, p.gameMode.getGameModeForPlayer(), "game mode");
        } finally {
            cleanup(h, p);
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_gun_butt")
    public static void hittingWithAGunIsNotAKnifeKill(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            var inv = s.atk().getInventory();
            for (int i = 0; i < 9; i++) if (GunItems.isGun(inv.items.get(i))) inv.selected = i;
            check(GunItems.isGun(s.atk().getMainHandItem()), "holding the pistol");
            s.def().hurt(h.getLevel().damageSources().playerAttack(s.atk()), 1f);
            s.def().hurt(h.getLevel().damageSources().genericKill(), 1000f);
            eq(800 + 300 + 3250, s.m().economy.money(s.atk().getUUID()), "pistol kill reward, not the knife's");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "rv_edit_running")
    public static void runningArenaCannotBeEdited(GameTestHelper h) {
        ServerPlayer atk = TestPlayers.join(h, "atk");
        ServerPlayer def = TestPlayers.join(h, "def");
        ArenaStore store = ArenaStore.get(h.getLevel().getServer());
        Arena src = arena(h);
        Arena a = store.create("rvtest");
        a.spawns.putAll(src.spawns);
        a.buyZones.putAll(src.buyZones);
        a.sites.putAll(src.sites);
        a.bounds = src.bounds;
        try {
            Teams.put(atk, Side.ATTACKERS);
            Teams.put(def, Side.DEFENDERS);
            check(MatchManager.start(h.getLevel().getServer(), a, BOMB, false).isEmpty(), "match started");
            eq(0, runOp(h, "bp arena clearspawns rvtest attackers"), "clearspawns refused");
            eq(0, runOp(h, "bp arena delete rvtest"), "delete refused");
            check(!a.spawns.get(Side.ATTACKERS).isEmpty(), "spawns kept");
        } finally {
            cleanup(h, atk, def);
            store.delete("rvtest");
        }
        h.succeed();
    }
}
