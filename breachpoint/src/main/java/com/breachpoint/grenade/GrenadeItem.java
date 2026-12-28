package com.breachpoint.grenade;

import com.breachpoint.core.Phase;
import com.breachpoint.match.MatchManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A grenade: use throws it. */
public class GrenadeItem extends Item {
    public static final float VELOCITY = 1.2f;
    public static final int COOLDOWN = 10;

    public final GrenadeKind kind;

    public GrenadeItem(GrenadeKind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            // no throwing before the round starts (players are frozen in their spawn)
            if (waiting(player)) {
                player.displayClientMessage(Component.literal("Wait for the round to start").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResultHolder.fail(stack);
            }
            launch(level, player, kind);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static boolean waiting(Player player) {
        return MatchManager.get().map(m -> m.sideOf(player.getUUID()).isPresent() && m.flow.phase() == Phase.BUY).orElse(false);
    }

    private static void launch(Level level, Player player, GrenadeKind kind) {
        GrenadeEntity g = GrenadeEntity.create(level, player, kind);
        g.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, VELOCITY, 1.0f);
        level.addFreshEntity(g);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIPWIRE_CLICK_OFF, SoundSource.PLAYERS, 0.8f, 1.7f); // the pin
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7f, 0.6f);
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    /** The grenade keys: throws one of this kind from the player's pockets. Returns why not, if not. */
    public static java.util.Optional<String> throwFrom(net.minecraft.server.level.ServerPlayer p, GrenadeKind kind) {
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null || m.sideOf(p.getUUID()).isEmpty()) return java.util.Optional.of("Grenades are thrown in a match");
        if (!m.isAlive(p.getUUID())) return java.util.Optional.of("You are not alive this round");
        if (waiting(p)) return java.util.Optional.of("Wait for the round to start");
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s.getItem() instanceof GrenadeItem gi && gi.kind == kind) {
                if (p.getCooldowns().isOnCooldown(gi)) return java.util.Optional.of("");
                launch(p.level(), p, kind);
                p.getCooldowns().addCooldown(gi, COOLDOWN);
                s.shrink(1);
                return java.util.Optional.empty();
            }
        }
        return java.util.Optional.of("No " + kind.displayName + " left");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        String text = switch (kind) {
            case FRAG -> "Explodes after 2 s: heavy damage up close";
            case SMOKE -> "Lands, then blocks vision for 15 s";
            case FLASH -> "Blinds anyone looking at it after 1.5 s";
        };
        lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
    }
}
