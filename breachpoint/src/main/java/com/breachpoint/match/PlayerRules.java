package com.breachpoint.match;

import com.breachpoint.Breachpoint;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.server.MinecraftServer;

/** Freezing in the buy phase, healing, and the game rules a match needs. */
public final class PlayerRules {
    static final ResourceLocation FREEZE = ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "buy_phase_freeze");

    private PlayerRules() {}

    public static void freeze(ServerPlayer p, boolean frozen) {
        for (var attr : new AttributeInstance[]{p.getAttribute(Attributes.MOVEMENT_SPEED), p.getAttribute(Attributes.JUMP_STRENGTH)}) {
            if (attr == null) continue;
            attr.removeModifier(FREEZE);
            if (frozen) attr.addTransientModifier(new AttributeModifier(FREEZE, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static boolean isFrozen(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        return a != null && a.hasModifier(FREEZE);
    }

    public static void heal(ServerPlayer p) {
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5);
        p.setRemainingFireTicks(0);
        p.fallDistance = 0;
    }

    /** No hunger in this pack: food stays full (and the client hides the bar). */
    public static void noHunger(ServerPlayer p) {
        var food = p.getFoodData();
        if (food.getFoodLevel() < 20) food.setFoodLevel(20);
        if (food.getSaturationLevel() < 5) food.setSaturation(5);
    }

    /** Game rule values a match changes, kept to put back afterwards. */
    public record SavedRules(boolean naturalRegeneration, boolean keepInventory, boolean showDeathMessages) {
        public static SavedRules applyMatchRules(MinecraftServer server) {
            GameRules r = server.getGameRules();
            SavedRules saved = new SavedRules(r.getBoolean(GameRules.RULE_NATURAL_REGENERATION), r.getBoolean(GameRules.RULE_KEEPINVENTORY),
                    r.getBoolean(GameRules.RULE_SHOWDEATHMESSAGES));
            r.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
            r.getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
            r.getRule(GameRules.RULE_SHOWDEATHMESSAGES).set(false, server);
            return saved;
        }

        public void restore(MinecraftServer server) {
            GameRules r = server.getGameRules();
            r.getRule(GameRules.RULE_NATURAL_REGENERATION).set(naturalRegeneration, server);
            r.getRule(GameRules.RULE_KEEPINVENTORY).set(keepInventory, server);
            r.getRule(GameRules.RULE_SHOWDEATHMESSAGES).set(showDeathMessages, server);
        }
    }
}
