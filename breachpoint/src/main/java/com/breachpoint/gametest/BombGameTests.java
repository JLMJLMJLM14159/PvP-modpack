package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.BpItems;
import com.breachpoint.bomb.BombService;
import com.breachpoint.core.BombState;
import com.breachpoint.core.Phase;
import com.breachpoint.core.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.breachpoint.gametest.MatchGameTests.*;

/** The Breach Charge: plant, defuse, explode, carry. One match per server, so one batch per test. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class BombGameTests {

    static boolean hasCharge(ServerPlayer p) {
        return p.getInventory().items.stream().anyMatch(s -> s.is(BpItems.BREACH_CHARGE.get()));
    }

    /** Puts the charge in the attacker's hand and stands them at a spot in the test structure, on the ground. */
    static void holdChargeAt(GameTestHelper h, ServerPlayer p, BlockPos rel) {
        var inv = p.getInventory();
        for (int i = 0; i < 9; i++) if (inv.getItem(i).is(BpItems.BREACH_CHARGE.get())) inv.selected = i;
        check(p.getMainHandItem().is(BpItems.BREACH_CHARGE.get()), "attacker should be holding the charge");
        Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(rel));
        p.teleportTo(v.x, v.y, v.z);
        p.setOnGround(true);
    }

    /** Live phase, attacker standing in site A, charge planted. */
    static void plantAtA(GameTestHelper h, Setup s) {
        seconds(s.m(), 20);
        check(hasCharge(s.atk()), "the only attacker carries the charge");
        holdChargeAt(h, s.atk(), new BlockPos(13, 1, 2));
        eq(java.util.Optional.empty(), BombService.startPlant(s.atk()), "plant refusal");
        for (int i = 0; i < 80; i++) BombService.plantTick(s.atk());
        eq(BombState.PLANTED, s.m().bomb(), "bomb state after 4 s of planting");
        defenderAtCharge(h, s);
    }

    static void defenderAtCharge(GameTestHelper h, Setup s) {
        Vec3 v = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 3)));
        s.def().teleportTo(v.x, v.y, v.z);
    }

    static void holdDefuse(MatchManagerTicks t, ServerPlayer def, int ticks) {
        for (int i = 0; i < ticks; i++) {
            BombService.defuseInteract(def);
            t.tick();
        }
    }

    @FunctionalInterface interface MatchManagerTicks { void tick(); }

    @GameTest(template = "arena16", batch = "bp_plant_outside")
    public static void plantOutsideSiteRefused(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            holdChargeAt(h, s.atk(), new BlockPos(7, 1, 7));
            check(BombService.startPlant(s.atk()).isPresent(), "planting outside a site is refused");
            for (int i = 0; i < 100; i++) BombService.plantTick(s.atk());
            eq(BombState.NOT_PLANTED, s.m().bomb(), "bomb state");
            check(hasCharge(s.atk()), "still carrying the charge");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_plant_in_site")
    public static void plantInSiteStartsBombClock(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            holdChargeAt(h, s.atk(), new BlockPos(13, 1, 2));
            eq(java.util.Optional.empty(), BombService.startPlant(s.atk()), "plant refusal");
            for (int i = 0; i < 79; i++) BombService.plantTick(s.atk());
            eq(BombState.NOT_PLANTED, s.m().bomb(), "not planted before 4 s");
            BombService.plantTick(s.atk());
            eq(BombState.PLANTED, s.m().bomb(), "planted after 4 s");
            eq(Phase.PLANTED, s.m().flow.phase(), "phase");
            eq(40, s.m().flow.secondsLeft(), "bomb clock");
            eq("A", s.m().bombSite(), "site");
            check(BombService.chargePos().isPresent(), "charge block placed");
            check(h.getLevel().getBlockState(BombService.chargePos().get()).is(BpItems.CHARGE_BLOCK.get()), "charge block in the world");
            check(!hasCharge(s.atk()), "charge item used up");
            eq(800 + 300, s.m().economy.money(s.atk().getUUID()), "planter bonus");
            // defenders defuse; the attackers lose but still get the plant money
            defenderAtCharge(h, s);
            holdDefuse(s.m()::tick, s.def(), 200);
            eq(BombState.DEFUSED, s.m().bomb(), "defused after 10 s without a kit");
            eq(1, s.m().flow.score(Side.DEFENDERS), "defenders win");
            eq(800 + 300 + 1400 + 800, s.m().economy.money(s.atk().getUUID()), "loss bonus + plant team bonus");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_defuse_kit")
    public static void defuseWithKitTakes5s(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            plantAtA(h, s);
            s.def().getInventory().add(new ItemStack(BpItems.DEFUSE_KIT.get()));
            holdDefuse(s.m()::tick, s.def(), 99);
            eq(BombState.PLANTED, s.m().bomb(), "still planted after 4.95 s");
            holdDefuse(s.m()::tick, s.def(), 1);
            eq(BombState.DEFUSED, s.m().bomb(), "defused after 5 s with a kit");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_defuse_kit_used")
    public static void defuseKitIsUsedUpByADefuse(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            plantAtA(h, s);
            s.def().getInventory().add(new ItemStack(BpItems.DEFUSE_KIT.get()));
            holdDefuse(s.m()::tick, s.def(), 30);
            check(s.def().getInventory().contains(new ItemStack(BpItems.DEFUSE_KIT.get())), "the kit stays while defusing");
            holdDefuse(s.m()::tick, s.def(), 100);
            eq(BombState.DEFUSED, s.m().bomb(), "defused");
            check(!s.def().getInventory().contains(new ItemStack(BpItems.DEFUSE_KIT.get())), "the kit is used up");
            seconds(s.m(), 5);
            s.m().economy.add(s.def().getUUID(), 1000);
            eq(com.breachpoint.core.PurchaseResult.OK, com.breachpoint.shop.ShopService.buy(s.def(), "defuse_kit"), "can buy a new one");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_defuse_move")
    public static void defuseCancelledByMoving(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            plantAtA(h, s);
            holdDefuse(s.m()::tick, s.def(), 150);
            s.def().teleportTo(s.def().getX() + 1, s.def().getY(), s.def().getZ());
            holdDefuse(s.m()::tick, s.def(), 60);
            eq(BombState.PLANTED, s.m().bomb(), "moving restarts the defuse");
            check(BombService.defuseTicks() <= 60, "progress was reset, is " + BombService.defuseTicks());
            // letting go also stops it
            for (int i = 0; i < 20; i++) s.m().tick();
            eq(0, BombService.defuseTicks(), "released: no progress");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_explode")
    public static void explosionKillsNearbyAndAttackersWin(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            plantAtA(h, s);
            BlockPos charge = BombService.chargePos().orElseThrow();
            var floor = h.getLevel().getBlockState(charge.below()).getBlock();
            Vec3 near = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 12))); // 10 blocks from the charge
            s.def().teleportTo(near.x, near.y, near.z);
            // the planter runs to the far corner: ~18 blocks away, hurt but alive
            Vec3 far = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 1, 15)));
            s.atk().teleportTo(far.x, far.y, far.z);
            peaceful(h, () -> { for (int i = 0; i < 40 * 20 + 2; i++) s.m().tick(); });
            check(s.m().isAlive(s.atk().getUUID()), "attacker 18 blocks away survives");
            check(s.atk().getHealth() < 20, "but is hurt, health " + s.atk().getHealth());
            eq(BombState.EXPLODED, s.m().bomb(), "bomb state");
            eq(1, s.m().flow.score(Side.ATTACKERS), "attackers win");
            check(!s.m().isAlive(s.def().getUUID()), "defender 10 blocks away is dead");
            check(!h.getLevel().getBlockState(charge).is(BpItems.CHARGE_BLOCK.get()), "charge gone");
            eq(net.minecraft.world.level.block.Blocks.STONE, floor, "charge sat on the stone floor");
            eq(floor, h.getLevel().getBlockState(charge.below()).getBlock(), "floor not broken");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_pickup")
    public static void defenderCannotPickUpCharge(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            s.atk().getInventory().clearContent();
            ItemEntity item = new ItemEntity(h.getLevel(), s.def().getX(), s.def().getY(), s.def().getZ(), new ItemStack(BpItems.BREACH_CHARGE.get()));
            item.setNoPickUpDelay();
            h.getLevel().addFreshEntity(item);
            item.playerTouch(s.def());
            check(!hasCharge(s.def()) && item.isAlive(), "defender cannot pick up the charge");
            item.teleportTo(s.atk().getX(), s.atk().getY(), s.atk().getZ());
            item.playerTouch(s.atk());
            check(hasCharge(s.atk()), "attacker picks it up");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_carrier_leaves")
    public static void carrierLeavingDropsBomb(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            check(hasCharge(s.atk()), "attacker carries the charge");
            Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 1, 7)));
            s.atk().teleportTo(at.x, at.y, at.z);
            s.m().onLeave(s.atk());
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, s.m().arena.bounds.aabb(), e -> e.getItem().is(BpItems.BREACH_CHARGE.get()));
            eq(1, drops.size(), "charge dropped in the arena");
            check(drops.get(0).blockPosition().closerThan(h.absolutePos(new BlockPos(7, 1, 7)), 1.5), "dropped where the carrier was, at " + drops.get(0).blockPosition());
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_carrier_falls")
    public static void carrierFallingOutDropsBombAtSpawn(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            s.atk().teleportTo(s.atk().getX(), s.atk().getY() - 30, s.atk().getZ());
            s.m().tick();
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, s.m().arena.bounds.aabb(), e -> e.getItem().is(BpItems.BREACH_CHARGE.get()));
            eq(1, drops.size(), "charge back in the arena");
            check(drops.get(0).blockPosition().closerThan(h.absolutePos(new BlockPos(2, 1, 2)), 1.5), "at the attacker spawn, was " + drops.get(0).blockPosition());
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_defuse_tie")
    public static void defuseBeatsExplosionSameTick(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            plantAtA(h, s);
            s.def().getInventory().add(new ItemStack(BpItems.DEFUSE_KIT.get()));
            while (BombService.ticksLeft() > 100) s.m().tick();
            holdDefuse(s.m()::tick, s.def(), 100);
            eq(0, BombService.ticksLeft(), "timer ran out on the same tick");
            eq(BombState.DEFUSED, s.m().bomb(), "defuse wins the tie");
            eq(1, s.m().flow.score(Side.DEFENDERS), "defenders win");
            check(s.m().isAlive(s.def().getUUID()), "defender survives");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }
}
