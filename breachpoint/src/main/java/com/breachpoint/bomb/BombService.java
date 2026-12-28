package com.breachpoint.bomb;

import com.breachpoint.BpItems;
import com.breachpoint.arena.Spawn;
import com.breachpoint.core.BombState;
import com.breachpoint.core.Phase;
import com.breachpoint.core.Side;
import com.breachpoint.match.MatchManager;
import com.breachpoint.shop.ShopService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.util.TriState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.*;

/**
 * The Breach Charge's state: who is planting, where it is planted, its clock and the defuse.
 * Everything runs from the match tick, so a round's bomb is one deterministic sequence.
 * Within a tick the clock goes down first, then the defuse moves on, and a defuse that completes on the tick the
 * clock reaches 0 wins.
 */
public final class BombService {
    private BombService() {}

    public static final int PLANT_TICKS = 80;
    public static final int DEFUSE_TICKS = 200, DEFUSE_TICKS_KIT = 100;
    /** Right-click on a block repeats every 4 ticks while held; a longer gap means the player let go (with room for jitter). */
    static final int RELEASE_GAP = 10;
    static final double MAX_MOVE = 0.1, REACH = 4.5;
    static final double KILL_RADIUS = 15, DAMAGE_RADIUS = 25;
    static final float EDGE_DAMAGE = 20;

    private static final class Plant {
        final Vec3 start;
        final String site;
        int ticks;
        Plant(Vec3 start, String site) { this.start = start; this.site = site; }
    }

    private static final Map<UUID, Plant> planting = new HashMap<>();
    private static final List<ItemEntity> dropped = new ArrayList<>();
    @Nullable private static BlockPos chargePos;
    private static BlockState replaced = Blocks.AIR.defaultBlockState();
    private static int ticksLeft;
    @Nullable private static UUID defuser;
    private static Vec3 defuseStart = Vec3.ZERO;
    private static int defuseTicks;
    private static long now, lastInteract;

    public static void registerEvents() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(BombService::onPickup);
        bus.addListener(BombService::onJoinLevel);
        bus.addListener((LivingDamageEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getNewDamage() > 0) {
                if (p.getUUID().equals(defuser)) cancelDefuse("Defuse interrupted: you were hit");
                cancelPlant(p, "Planting interrupted: you were hit");
            }
        });
        MatchManager.BEFORE_DEATH_DROP.add(BombService::onDeath);
    }

    public static boolean isCharge(ItemStack s) { return s.is(BpItems.BREACH_CHARGE.get()); }

    public static Optional<BlockPos> chargePos() { return Optional.ofNullable(chargePos); }

    public static int ticksLeft() { return chargePos == null ? 0 : ticksLeft; }

    public static int defuseTicks() { return defuser == null ? 0 : defuseTicks; }

    // ---- planting ----

    /** Players holding the bomb key (4). */
    private static final java.util.Set<UUID> keyHeld = new java.util.HashSet<>();

    /** The bomb key went down or up. Attackers hold it to plant, defenders to defuse. */
    public static void bombKey(ServerPlayer p, boolean down) {
        if (!down) {
            if (keyHeld.remove(p.getUUID())) cancelPlant(p, null);
            return;
        }
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null) return;
        Side side = m.sideOf(p.getUUID()).orElse(null);
        if (side == Side.ATTACKERS) {
            if (!hasCharge(p)) return;
            Optional<String> refusal = startPlant(p);
            if (refusal.isPresent()) {
                p.displayClientMessage(Component.literal(refusal.get()).withStyle(ChatFormatting.YELLOW), true);
                return;
            }
        }
        if (side != null) keyHeld.add(p.getUUID());
    }

    /** One tick for everyone holding the bomb key: planting, or holding the defuse. */
    private static void keyTick(MatchManager m) {
        for (var it = keyHeld.iterator(); it.hasNext(); ) {
            ServerPlayer p = m.server.getPlayerList().getPlayer(it.next());
            if (p == null) { it.remove(); continue; }
            Side side = m.sideOf(p.getUUID()).orElse(null);
            if (side == Side.ATTACKERS) {
                if (!plantTick(p)) it.remove();
            } else if (side == Side.DEFENDERS) {
                defuseInteract(p).ifPresent(msg -> p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.YELLOW), true));
            } else it.remove();
        }
    }

    static boolean hasCharge(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (isCharge(inv.getItem(i))) return true;
        return false;
    }

    /** Starts planting, or says why not. */
    public static Optional<String> startPlant(ServerPlayer p) {
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null) return Optional.of("The charge can only be planted during a match");
        Optional<String> why = plantProblem(m, p);
        if (why.isPresent()) return why;
        Optional<String> site = m.arena.siteAt(p.position());
        if (site.isEmpty()) return Optional.of("Plant the charge inside site A or B");
        if (!p.onGround()) return Optional.of("Stand on the ground to plant");
        planting.put(p.getUUID(), new Plant(p.position(), site.get()));
        return Optional.empty();
    }

    private static Optional<String> plantProblem(MatchManager m, ServerPlayer p) {
        if (!m.flow.mode().usesBomb()) return Optional.of("This mode has no charge");
        if (m.sideOf(p.getUUID()).orElse(null) != Side.ATTACKERS) return Optional.of("Only attackers can plant the charge");
        if (!m.isAlive(p.getUUID())) return Optional.of("You are not alive this round");
        if (m.bomb() != BombState.NOT_PLANTED) return Optional.of("The charge is already planted");
        if (m.flow.phase() != Phase.LIVE) return Optional.of("Wait for the round to start");
        if (!hasCharge(p)) return Optional.of("You don't have the charge");
        return Optional.empty();
    }

    /** One tick of holding use. Returns false once planting stopped (finished or cancelled). */
    public static boolean plantTick(ServerPlayer p) {
        Plant pl = planting.get(p.getUUID());
        if (pl == null) return false;
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null) { planting.remove(p.getUUID()); return false; }
        Optional<String> why = plantProblem(m, p);
        if (why.isPresent()) { cancelPlant(p, why.get()); return false; }
        if (p.position().distanceTo(pl.start) > MAX_MOVE) { cancelPlant(p, "Planting cancelled: you moved"); return false; }
        pl.ticks++;
        p.displayClientMessage(progress("Planting", pl.ticks, PLANT_TICKS, ChatFormatting.RED), true);
        if (pl.ticks < PLANT_TICKS) return true;
        planting.remove(p.getUUID());
        plant(m, p, pl.site);
        return false;
    }

    public static void cancelPlant(ServerPlayer p, @Nullable String why) {
        if (planting.remove(p.getUUID()) != null && why != null) p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.YELLOW), true);
    }

    /** Dev-only (solo testing): plants a charge where the player stands, whatever their side. Returns an error or "". */
    public static String devPlant(MatchManager m, ServerPlayer p) {
        if (m.flow.phase() != Phase.LIVE || m.bomb() != BombState.NOT_PLANTED) return "Only while the round is live and nothing is planted";
        Optional<String> site = m.arena.siteAt(p.position());
        if (site.isEmpty()) return "Stand inside a site";
        placeCharge(m, p, site.get());
        return "";
    }

    private static void plant(MatchManager m, ServerPlayer p, String site) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isCharge(inv.getItem(i))) {
                inv.getItem(i).shrink(1);
                break;
            }
        }
        m.economy.payPlant(p.getUUID());
        placeCharge(m, p, site);
    }

    private static void placeCharge(MatchManager m, ServerPlayer p, String site) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        if (!level.getBlockState(pos).canBeReplaced()) pos = pos.above();
        replaced = level.getBlockState(pos);
        level.setBlockAndUpdate(pos, BpItems.CHARGE_BLOCK.get().defaultBlockState());
        chargePos = pos;
        ticksLeft = m.flow.settings().bombSeconds() * 20;
        defuser = null;
        level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0f, 1.4f);
        m.reportBomb(BombState.PLANTED, site);
        Component msg = Component.literal("Charge planted at site " + site).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        for (ServerPlayer o : m.onlineAll()) {
            o.displayClientMessage(msg, false);
            MatchManager.title(o, Component.empty(), msg);
        }
    }

    // ---- defusing ----

    /** The player is holding use on the charge. Returns a message to show them, if any. */
    public static Optional<String> defuseInteract(ServerPlayer p) {
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null || chargePos == null || m.bomb() != BombState.PLANTED || m.flow.phase() != Phase.PLANTED) return Optional.empty();
        if (m.sideOf(p.getUUID()).orElse(null) != Side.DEFENDERS) return Optional.of("Defenders defuse the charge");
        if (!m.isAlive(p.getUUID())) return Optional.empty();
        if (p.getEyePosition().distanceTo(Vec3.atCenterOf(chargePos)) > REACH) return Optional.of("Get closer to defuse");
        if (defuser != null && !defuser.equals(p.getUUID()) && now - lastInteract <= RELEASE_GAP) return Optional.of("Someone is already defusing");
        if (!p.getUUID().equals(defuser) || p.position().distanceTo(defuseStart) > MAX_MOVE) {
            defuser = p.getUUID();
            defuseStart = p.position();
            defuseTicks = 0;
        }
        lastInteract = now;
        return Optional.empty();
    }

    private static void cancelDefuse(@Nullable String why) {
        MatchManager m = MatchManager.get().orElse(null);
        if (defuser != null && why != null && m != null) {
            ServerPlayer p = m.server.getPlayerList().getPlayer(defuser);
            if (p != null) p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.YELLOW), true);
        }
        defuser = null;
        defuseTicks = 0;
    }

    private static boolean hasKit(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (ShopService.isDefuseKit.test(inv.getItem(i))) return true;
        return false;
    }

    /** A defuse kit is good for one defuse. */
    private static void useUpKit(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ShopService.isDefuseKit.test(inv.getItem(i))) {
                inv.getItem(i).shrink(1);
                return;
            }
        }
    }

    // ---- the clock ----

    public static void tick(MatchManager m) {
        now++;
        keyTick(m);
        keepDropsInBounds(m);
        if (chargePos == null || m.bomb() != BombState.PLANTED || m.flow.phase() != Phase.PLANTED) return;
        ServerLevel level = m.server.overworld();
        ticksLeft--;
        effects(level);
        ServerPlayer d = defuser == null ? null : m.server.getPlayerList().getPlayer(defuser);
        if (d != null) {
            if (!m.isAlive(d.getUUID())) cancelDefuse(null);
            else if (now - lastInteract > RELEASE_GAP) cancelDefuse("Defuse stopped");
            else if (d.position().distanceTo(defuseStart) > MAX_MOVE) cancelDefuse("Defuse cancelled: you moved");
            else {
                defuseTicks++;
                int need = hasKit(d) ? DEFUSE_TICKS_KIT : DEFUSE_TICKS;
                d.displayClientMessage(progress("Defusing", defuseTicks, need, ChatFormatting.AQUA), true);
                if (defuseTicks >= need) {
                    defused(m, level, d);
                    return;
                }
            }
        } else if (defuser != null) {
            cancelDefuse(null);
        }
        if (ticksLeft <= 0) explode(m, level);
    }

    private static void effects(ServerLevel level) {
        int interval = ticksLeft > 400 ? 20 : ticksLeft > 100 ? 10 : 4;
        Vec3 c = Vec3.atBottomCenterOf(chargePos);
        if (ticksLeft % interval == 0) {
            level.playSound(null, chargePos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 2.0f, 1.8f);
            level.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.1f, 0.1f), 1.2f), c.x, c.y + 0.45, c.z, 2, 0.05, 0.02, 0.05, 0);
        }
    }

    private static void defused(MatchManager m, ServerLevel level, ServerPlayer d) {
        useUpKit(d);
        level.playSound(null, chargePos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5f, 1.2f);
        defuser = null;
        Component msg = Component.literal(d.getScoreboardName() + " defused the charge").withStyle(ChatFormatting.AQUA);
        for (ServerPlayer o : m.onlineAll()) o.displayClientMessage(msg, false);
        m.reportBomb(BombState.DEFUSED);
    }

    private static void explode(MatchManager m, ServerLevel level) {
        Vec3 c = Vec3.atCenterOf(chargePos);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.playSound(null, chargePos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 6.0f, 0.7f);
        removeBlock(level);
        cancelDefuse(null);
        m.reportBomb(BombState.EXPLODED);
        for (ServerPlayer p : m.onlineAll()) {
            if (!m.isAlive(p.getUUID())) continue;
            double dist = p.position().distanceTo(c);
            if (dist <= KILL_RADIUS) m.onDeath(p, null, "Breach Charge");
            else if (dist < DAMAGE_RADIUS) p.hurt(com.breachpoint.BpDamage.source(level, com.breachpoint.BpDamage.BREACH_CHARGE, null, null), (float) (EDGE_DAMAGE * (DAMAGE_RADIUS - dist) / (DAMAGE_RADIUS - KILL_RADIUS)));
        }
    }

    private static void removeBlock(ServerLevel level) {
        if (chargePos != null && level.getBlockState(chargePos).is(BpItems.CHARGE_BLOCK.get())) level.setBlockAndUpdate(chargePos, replaced);
    }

    // ---- carrying ----

    /** Before a dead (or leaving) player's inventory is cleared: their charge drops, back into the arena if needed. */
    private static void onDeath(MatchManager m, ServerPlayer p) {
        cancelPlant(p, null);
        if (p.getUUID().equals(defuser)) cancelDefuse(null);
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isCharge(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
                dropCharge(m, p.position());
            }
        }
    }

    /** Drops a charge at a spot, or at the attacker spawn nearest to it if the spot is outside the arena. */
    public static void dropCharge(MatchManager m, Vec3 at) {
        Vec3 pos = m.arena.inBounds(at) ? at : nearestAttackerSpawn(m, at);
        ItemEntity e = new ItemEntity(m.server.overworld(), pos.x, pos.y + 0.2, pos.z, new ItemStack(BpItems.BREACH_CHARGE.get()), 0, 0, 0);
        e.setPickUpDelay(10);
        m.server.overworld().addFreshEntity(e);
    }

    private static Vec3 nearestAttackerSpawn(MatchManager m, Vec3 at) {
        return m.arena.spawns.get(Side.ATTACKERS).stream().map(Spawn::pos).min(Comparator.comparingDouble(v -> v.distanceToSqr(at))).orElse(at);
    }

    private static void onJoinLevel(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof ItemEntity item) || !isCharge(item.getItem())) return;
        item.setUnlimitedLifetime();
        item.setGlowingTag(true);
        dropped.add(item);
    }

    private static void keepDropsInBounds(MatchManager m) {
        dropped.removeIf(e -> !e.isAlive());
        for (ItemEntity e : dropped) {
            if (!m.arena.inBounds(e.position())) {
                Vec3 s = nearestAttackerSpawn(m, e.position());
                e.teleportTo(s.x, s.y + 0.2, s.z);
                e.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    private static void onPickup(ItemEntityPickupEvent.Pre e) {
        if (!isCharge(e.getItemEntity().getItem())) return;
        MatchManager.get().ifPresent(m -> {
            var id = e.getPlayer().getUUID();
            if (m.sideOf(id).orElse(null) != Side.ATTACKERS || !m.isAlive(id)) e.setCanPickup(TriState.FALSE);
        });
    }

    // ---- rounds ----

    /** Stops planting and defusing (round over). The charge block stays until the next round. */
    public static void stopActions() {
        planting.clear();
        keyHeld.clear();
        defuser = null;
        defuseTicks = 0;
    }

    /** New round or match over: no charge anywhere. */
    public static void reset(MatchManager m) {
        stopActions();
        removeBlock(m.server.overworld());
        chargePos = null;
        ticksLeft = 0;
        for (ItemEntity e : dropped) e.discard();
        dropped.clear();
        for (ServerPlayer p : m.server.getPlayerList().getPlayers()) {
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (isCharge(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        }
    }

    private static Component progress(String what, int done, int total, ChatFormatting color) {
        int bars = 20, filled = Math.min(bars, done * bars / total);
        double secs = Math.max(0, (total - done) / 20.0);
        return Component.literal(what + " ").withStyle(color)
                .append(Component.literal("|".repeat(filled)).withStyle(color))
                .append(Component.literal("|".repeat(bars - filled)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(String.format(Locale.ROOT, " %.1fs", secs)).withStyle(ChatFormatting.WHITE));
    }
}
