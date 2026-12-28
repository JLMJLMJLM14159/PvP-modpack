package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.grenade.GrenadeEntity;
import com.breachpoint.grenade.GrenadeKind;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Frag, smoke and flash effects. One match per server, so one batch per test. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class GrenadeGameTests {

    static GrenadeEntity grenadeAt(GameTestHelper h, ServerPlayer thrower, GrenadeKind kind, Vec3 at) {
        GrenadeEntity g = GrenadeEntity.create(h.getLevel(), thrower, kind);
        g.setPos(at.x, at.y, at.z);
        h.getLevel().addFreshEntity(g);
        return g;
    }

    /** Clears the middle of the test area (the template has cover there), so a blast sees the player. */
    static void openGround(GameTestHelper h) {
        for (int x = 2; x <= 13; x++) for (int y = 1; y <= 3; y++) for (int z = 4; z <= 12; z++)
            h.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
    }

    static void stand(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, pitch);
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
    }

    @GameTest(template = "arena16", batch = "bp_frag_kill")
    public static void fragKillsWithinTwoBlocks(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            openGround(h);
            stand(s.def(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 8))), 0, 0);
            Vec3 d = s.def().position();
            peaceful(h, () -> grenadeAt(h, s.atk(), GrenadeKind.FRAG, d.add(1.5, 0, 0)).detonate());
            check(!s.m().isAlive(s.def().getUUID()), "defender 1.5 blocks from a frag dies");
            eq(800 + 225 + 2400, s.m().economy.money(s.atk().getUUID()), "thrower gets the kill reward and the round");
            check(s.m().isAlive(s.atk().getUUID()), "thrower far away is fine");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_frag_falloff")
    public static void fragHurtsLessFarAway(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            openGround(h);
            stand(s.def(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 8))), 0, 0);
            grenadeAt(h, s.atk(), GrenadeKind.FRAG, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 8))).add(4.5, 0, 0)).detonate();
            check(s.m().isAlive(s.def().getUUID()), "4.5 blocks away survives");
            check(s.def().getHealth() < 20 && s.def().getHealth() > 5, "but is hurt, health " + s.def().getHealth());
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_frag_blocks")
    public static void fragNoBlockDamage(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            h.setBlock(new BlockPos(8, 2, 8), Blocks.STONE);
            h.setBlock(new BlockPos(9, 2, 8), Blocks.GLASS);
            grenadeAt(h, s.atk(), GrenadeKind.FRAG, Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 3, 8)))).detonate();
            h.assertBlockPresent(Blocks.STONE, new BlockPos(8, 2, 8));
            h.assertBlockPresent(Blocks.GLASS, new BlockPos(9, 2, 8));
            h.assertBlockPresent(Blocks.STONE, new BlockPos(8, 1, 8));
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_smoke")
    public static void smokeBlindsInside(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            GrenadeEntity smoke = grenadeAt(h, s.atk(), GrenadeKind.SMOKE, s.def().position());
            smoke.detonate();
            for (int i = 0; i < 4; i++) smoke.tick();
            check(s.def().hasEffect(MobEffects.BLINDNESS), "player inside the smoke is blinded");
            check(!s.atk().hasEffect(MobEffects.BLINDNESS), "player far away is not");
            check(GrenadeEntity.activeSmokes().size() == 1, "smoke is listed for the HUD");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_flash")
    public static void flashBlindsOnlyThoseLookingAtIt(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            Vec3 flash = Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 2, 8)));
            stand(s.def(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 4))), 0, 0);     // yaw 0 faces +z: towards the flash
            stand(s.atk(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 12))), 0, 0);    // facing +z: away from it
            grenadeAt(h, s.def(), GrenadeKind.FLASH, flash).detonate();
            check(s.def().hasEffect(MobEffects.BLINDNESS), "looking at the flash: blinded");
            check(!s.atk().hasEffect(MobEffects.BLINDNESS), "looking away: not blinded");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_grenade_wall")
    public static void fragDoesNotHurtThroughAWall(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            openGround(h);
            stand(s.def(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 10))), 0, 0);
            for (int x = 5; x <= 11; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 9), net.minecraft.world.level.block.Blocks.STONE);
            float before = s.def().getHealth();
            grenadeAt(h, s.atk(), GrenadeKind.FRAG, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 8)))).detonate();
            eq(before, s.def().getHealth(), "a wall between: no damage");
        } finally {
            for (int x = 5; x <= 11; x++) for (int y = 1; y <= 3; y++) h.setBlock(new BlockPos(x, y, 9), net.minecraft.world.level.block.Blocks.AIR);
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_grenade_flashsmoke")
    public static void flashDoesNotBlindThroughASmoke(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            stand(s.def(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 1))), 0, 0);   // facing +z, towards the flash
            stand(s.atk(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(14, 1, 14))), 0, 0);
            grenadeAt(h, s.atk(), GrenadeKind.SMOKE, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 7)))).detonate();
            s.def().removeEffect(MobEffects.BLINDNESS);
            grenadeAt(h, s.atk(), GrenadeKind.FLASH, Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 2, 13)))).detonate();
            check(!s.def().hasEffect(MobEffects.BLINDNESS), "the smoke is between: not flashed");
        } finally {
            GrenadeEntity.activeSmokes().forEach(GrenadeEntity::discard);
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }
}
