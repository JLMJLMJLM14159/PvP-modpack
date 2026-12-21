package com.breachpoint.mode;

import com.breachpoint.BpItems;
import com.breachpoint.bomb.BombService;
import com.breachpoint.core.Side;
import com.breachpoint.match.MatchManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Mode A, Minecraft side: one attacker gets the Breach Charge each round; the charge's clock runs in BombService. */
public final class BombDefusalMode implements ModeHooks {
    @Override
    public void onRoundStart(MatchManager m) {
        BombService.reset(m);
        List<ServerPlayer> attackers = m.online(Side.ATTACKERS).stream().filter(p -> m.isAlive(p.getUUID())).toList();
        if (attackers.isEmpty()) return;
        ServerPlayer carrier = attackers.get(m.server.overworld().getRandom().nextInt(attackers.size()));
        ItemStack charge = new ItemStack(BpItems.BREACH_CHARGE.get());
        if (!carrier.getInventory().add(charge)) BombService.dropCharge(m, carrier.position());
        carrier.displayClientMessage(Component.literal("You carry the Breach Charge: plant it at site A or B").withStyle(ChatFormatting.RED), false);
    }

    @Override public void onRoundEnd(MatchManager m) { BombService.stopActions(); }

    @Override public void onMatchEnd(MatchManager m) { BombService.reset(m); }

    @Override public void tick(MatchManager m) { BombService.tick(m); }
}
