package com.breachpoint.match;

import com.breachpoint.core.Phase;
import com.breachpoint.shop.GunItems;
import com.breachpoint.core.Side;

import com.breachpoint.config.BpConfig;
import com.breachpoint.core.ShopEntry;
import com.breachpoint.core.WeaponCategory;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Wires game events to the running match. */
public final class MatchEvents {
    private MatchEvents() {}

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerTickEvent.Post e) -> MatchManager.get().ifPresent(MatchManager::tick));
        bus.addListener((ServerTickEvent.Post e) -> e.getServer().getPlayerList().getPlayers().forEach(PlayerRules::noHunger));
        bus.addListener((ServerStoppingEvent e) -> MatchManager.get().ifPresent(MatchManager::stop));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) MatchManager.get().ifPresent(m -> m.onLeave(p));
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            Lobby.onLogin(p);
            MatchManager.get().ifPresent(m -> m.onJoin(p));
        });
        bus.addListener((ServerTickEvent.Post e) -> e.getServer().getPlayerList().getPlayers().forEach(p -> { if (Slots.applies(p)) Slots.arrange(p); }));
        // guns are picked up with the pickup key (WeaponPickup), not by walking over them
        bus.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre e) -> {
            if (e.getPlayer() instanceof ServerPlayer p && Slots.applies(p) && com.breachpoint.shop.GunItems.isGun(e.getItemEntity().getItem()))
                e.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
        });
        // Q drops the gun in your hands (for a teammate to pick up with F); the knife stays
        bus.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {
            if (!(e.getPlayer() instanceof ServerPlayer p) || !Slots.applies(p)) return;
            net.minecraft.world.item.ItemStack st = e.getEntity().getItem();
            if (!com.breachpoint.shop.GunItems.isKnife(st)) return;
            e.setCanceled(true);
            if (p.getInventory().items.get(Slots.KNIFE).isEmpty()) p.getInventory().items.set(Slots.KNIFE, st.copy());
        });
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands e) -> {
            if (e.getEntity() instanceof ServerPlayer p && Slots.applies(p)) e.setCanceled(true);
        });
        bus.addListener(MatchEvents::onDeath);
        bus.addListener(MatchEvents::onIncomingDamage);
        bus.addListener(MatchEvents::onGunHit);
    }

    /** Players in a match never really die: they become spectators until the next round. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            soloMobKill(e);
            return;
        }
        MatchManager.get().ifPresent(m -> {
            if (!m.isAlive(p.getUUID())) return;
            e.setCanceled(true);
            m.onDeath(p, null);
        });
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer victim)) return;
        MatchManager.get().ifPresent(m -> {
            if (!m.isAlive(victim.getUUID())) return;
            if (!(e.getSource().getEntity() instanceof ServerPlayer attacker) || attacker == victim) return;
            if (m.spawnProtected(victim.getUUID())) {
                e.setCanceled(true);
                return;
            }
            if (m.flow.phase() == Phase.BUY) { // everyone is frozen in spawn; Dustline's spawns can see each other
                e.setCanceled(true);
                return;
            }
            boolean explosion = e.getSource().is(DamageTypeTags.IS_EXPLOSION);
            // No friendly fire from guns or knives; grenades still hurt teammates.
            if (!explosion && m.sideOf(attacker.getUUID()).equals(m.sideOf(victim.getUUID()))) {
                e.setCanceled(true);
                return;
            }
            // uneven teams: the smaller side takes less damage from the other
            if (!m.sideOf(attacker.getUUID()).equals(m.sideOf(victim.getUUID()))) e.setAmount(e.getAmount() * m.damageTaken(victim.getUUID()));
            if (e.getSource().getDirectEntity() == attacker) { // a melee hit: the knife, or hitting with a gun
                var held = attacker.getMainHandItem();
                if (GunItems.isKnife(held)) {
                    m.credit.record(victim.getUUID(), new KillCredit.Hit(attacker.getUUID(), WeaponCategory.MELEE,
                            Component.literal("Knife"), false, victim.level().getGameTime()));
                } else {
                    GunItems.gunId(held).ifPresent(gun -> m.credit.record(victim.getUUID(), new KillCredit.Hit(attacker.getUUID(),
                            BpConfig.entryForGun(gun).map(ShopEntry::killCategory).orElse(WeaponCategory.RIFLE),
                            held.getHoverName(), false, victim.level().getGameTime())));
                }
            }
        });
    }

    private static void onGunHit(EntityHurtByGunEvent.Pre e) {
        if (e.getLogicalSide() != LogicalSide.SERVER) return;
        if (!(e.getAttacker() instanceof ServerPlayer attacker)) return;
        if (!(e.getHurtEntity() instanceof ServerPlayer victim)) {
            // dev-only: with -Dbreachpoint.solo=true, shooting a mob shows in the kill feed (for testing alone)
            if (MatchManager.soloAllowed() && e.getHurtEntity() instanceof net.minecraft.world.entity.LivingEntity mob) {
                MatchManager.get().ifPresent(m -> m.credit.record(mob.getUUID(), new KillCredit.Hit(attacker.getUUID(), WeaponCategory.RIFLE,
                        attacker.getMainHandItem().getHoverName(), e.isHeadShot(), mob.level().getGameTime())));
            }
            return;
        }
        MatchManager.get().ifPresent(m -> {
            // TaCZ's damage is tuned for mobs: at full strength a rifle kills a player in a fifth of a second
            if (m.isAlive(victim.getUUID())) e.setBaseAmount(e.getBaseAmount() * m.flow.settings().gunDamagePercent() / 100f);
            WeaponCategory cat = BpConfig.entryForGun(e.getGunId().toString()).map(ShopEntry::killCategory).orElse(WeaponCategory.RIFLE);
            Component name = attacker.getMainHandItem().getHoverName();
            m.credit.record(victim.getUUID(), new KillCredit.Hit(attacker.getUUID(), cat, name, e.isHeadShot(), victim.level().getGameTime()));
        });
    }

    private static void soloMobKill(LivingDeathEvent e) {
        if (!MatchManager.soloAllowed()) return;
        MatchManager.get().ifPresent(m -> m.credit.creditFor(e.getEntity().getUUID(), e.getEntity().level().getGameTime()).ifPresent(hit -> {
            ServerPlayer killer = m.server.getPlayerList().getPlayer(hit.attacker());
            if (killer == null) return;
            MatchManager.killFeed.accept(new KillInfo(killer.getScoreboardName(), m.sideOf(killer.getUUID()).orElse(null),
                    e.getEntity().getName().getString(), m.sideOf(killer.getUUID()).map(Side::other).orElse(Side.DEFENDERS), hit.weapon(), hit.headshot()));
        }));
    }
}
