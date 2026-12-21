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
            boolean waiting = MatchManager.get().map(m -> m.sideOf(player.getUUID()).isPresent() && m.flow.phase() == Phase.BUY).orElse(false);
            if (waiting) {
                player.displayClientMessage(Component.literal("Wait for the round to start").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResultHolder.fail(stack);
            }
            GrenadeEntity g = GrenadeEntity.create(level, player, kind);
            g.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, VELOCITY, 1.0f);
            level.addFreshEntity(g);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6f, 0.6f);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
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
