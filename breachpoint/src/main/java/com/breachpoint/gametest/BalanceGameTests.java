package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.config.BpConfig;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.lang3.tuple.Pair;

import static com.breachpoint.gametest.MatchGameTests.*;

/** Guns hurt players less than TaCZ's numbers, so a fight lasts longer than a blink. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class BalanceGameTests {
    static float shoot(GameTestHelper h, ServerPlayer from, ServerPlayer to, float amount) {
        var ds = h.getLevel().damageSources().playerAttack(from);
        ResourceLocation ak = ResourceLocation.parse("tacz:ak47");
        var e = new EntityHurtByGunEvent.Pre(null, from, to, ak, ak, amount, Pair.of(ds, ds), false, 1.5f, LogicalSide.SERVER);
        NeoForge.EVENT_BUS.post(e);
        return e.getBaseAmount();
    }

    @GameTest(template = "arena16", batch = "bp_gun_damage")
    public static void gunDamageToPlayersIsScaledInAMatch(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            float want = 9f * BpConfig.match().gunDamagePercent() / 100f;
            float got = shoot(h, s.atk(), s.def(), 9f);
            check(Math.abs(got - want) < 1e-4, "AK body shot: expected " + want + " but was " + got);
            check(want < 9f, "less than TaCZ's damage");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_gun_damage_lobby")
    public static void gunDamageUnchangedOutsideAMatch(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, "a"), b = TestPlayers.join(h, "b");
        try {
            eq(9f, shoot(h, a, b, 9f), "no match, TaCZ's damage");
        } finally {
            TestPlayers.leave(a);
            TestPlayers.leave(b);
        }
        h.succeed();
    }
}
