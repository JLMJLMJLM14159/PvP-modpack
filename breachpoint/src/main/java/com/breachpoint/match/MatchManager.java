package com.breachpoint.match;

import com.breachpoint.Breachpoint;
import com.breachpoint.arena.Arena;
import com.breachpoint.arena.ArenaStore;
import com.breachpoint.arena.Spawn;
import com.breachpoint.config.BpConfig;
import com.breachpoint.core.*;
import com.breachpoint.mode.ModeHooks;
import com.breachpoint.mode.ModeRegistry;
import com.breachpoint.shop.GunItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The one running match on a server: applies what MatchFlow decides to the players and the world. */
public final class MatchManager {
    private static @Nullable MatchManager current;

    /** Items a dead player drops for others to pick up (guns; grenades and the charge add themselves). */
    public static final List<Predicate<ItemStack>> DROP_ON_DEATH = new ArrayList<>(List.of(GunItems::isGun));
    /** Where kill feed lines go; the HUD replaces this. */
    public static Consumer<KillInfo> killFeed = MatchManager::chatFeed;
    /** Called after every change the HUD shows (phase, clock, money, alive). */
    public static Consumer<MatchManager> onUpdate = m -> {};
    /** Runs when a player in the match dies or leaves, before their inventory is dropped and cleared. */
    public static final List<java.util.function.BiConsumer<MatchManager, ServerPlayer>> BEFORE_DEATH_DROP = new ArrayList<>();
    /** Entities inside the arena removed at the start of each round (dropped items, grenades). */
    public static final List<Class<? extends net.minecraft.world.entity.Entity>> CLEAR_ON_ROUND_START = new ArrayList<>(List.of(ItemEntity.class));

    public final MinecraftServer server;
    public final Arena arena;
    public final MatchFlow flow;
    public final Economy economy;
    public final ModeHooks hooks;
    public final KillCredit credit = new KillCredit();
    private String bombSite = "";
    private final Map<UUID, Side> sides = new LinkedHashMap<>();
    private final Set<UUID> alive = new HashSet<>();
    private final PlayerRules.SavedRules savedRules;
    private final boolean solo;
    private BombState bomb = BombState.NOT_PLANTED;
    private boolean bombWasPlanted;
    private int ticks;
    private int liveSecondsElapsed;
    private boolean switchedSides;
    private final Map<Side, Integer> roundSize = new EnumMap<>(Side.class);
    private final Map<UUID, Long> protectedUntil = new HashMap<>();
    /** How long a respawned player can't be hurt in deathmatch. */
    public static final int SPAWN_PROTECTION_TICKS = 40;

    private MatchManager(MinecraftServer server, Arena arena, GameMode mode, boolean solo, int killTarget) {
        this.server = server;
        this.arena = arena;
        this.flow = new MatchFlow(mode, killTarget > 0 ? BpConfig.match().withKillTarget(killTarget) : BpConfig.match());
        this.economy = new Economy(BpConfig.economy());
        this.hooks = ModeRegistry.hooks(mode.id());
        this.solo = solo;
        this.savedRules = PlayerRules.SavedRules.applyMatchRules(server);
    }

    public static Optional<MatchManager> get() { return Optional.ofNullable(current); }

    public static boolean soloAllowed() { return Boolean.getBoolean("breachpoint.solo"); }

    /** Starts a match, or returns why it can't. */
    public static Optional<String> start(MinecraftServer server, Arena arena, GameMode mode, boolean solo) {
        return start(server, arena, mode, solo, 0);
    }

    /** Starts a match; killTarget is deathmatch's (0: the match.json default). */
    public static Optional<String> start(MinecraftServer server, Arena arena, GameMode mode, boolean solo, int killTarget) {
        if (current != null) return Optional.of("A match is already running (/bp stop)");
        List<String> problems = ArenaRules.problems(arena.shape(), mode);
        if (!problems.isEmpty()) return Optional.of("Arena " + arena.name + " isn't ready: " + String.join("; ", problems));
        Map<UUID, Side> joined = new LinkedHashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Teams.sideOf(p).ifPresent(s -> joined.put(p.getUUID(), s));
        boolean hasA = joined.containsValue(Side.ATTACKERS), hasD = joined.containsValue(Side.DEFENDERS);
        if (!solo && (!hasA || !hasD)) return Optional.of("Both teams need at least one player (/bp join attackers|defenders)");
        if (joined.isEmpty()) return Optional.of("Nobody has joined a team (/bp join attackers|defenders)");
        MatchManager m = new MatchManager(server, arena, mode, solo, killTarget);
        current = m;
        m.sides.putAll(joined);
        m.economy.resetHalf(m.sides.keySet());
        m.apply(m.flow.start(m.startSnapshot()));
        return Optional.empty();
    }

    /** Deathmatch: buying is free. */
    public boolean unlimitedMoney() { return deathmatch(); }

    /** Deathmatch: no rounds; dead players respawn at once and kills score. */
    public boolean deathmatch() { return !flow.mode().rounds(); }

    /** Deathmatch: just respawned, can't be hurt yet. */
    public boolean spawnProtected(UUID p) {
        Long until = protectedUntil.get(p);
        return until != null && server.overworld().getGameTime() < until;
    }

    public void stop() { finish(Optional.empty(), true); }

    // ---- state ----

    public Map<UUID, Side> sides() { return Collections.unmodifiableMap(sides); }

    public Optional<Side> sideOf(UUID p) { return Optional.ofNullable(sides.get(p)); }

    public boolean isAlive(UUID p) { return alive.contains(p); }

    public Set<UUID> alive() { return Collections.unmodifiableSet(alive); }

    public BombState bomb() { return bomb; }

    /** The site the charge is planted on, or "". */
    public String bombSite() { return bombSite; }

    public List<ServerPlayer> online(Side side) {
        List<ServerPlayer> out = new ArrayList<>();
        sides.forEach((id, s) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && s == side) out.add(p);
        });
        return out;
    }

    public List<ServerPlayer> onlineAll() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : sides.keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) out.add(p);
        }
        return out;
    }

    public int aliveCount(Side side) {
        int n = 0;
        for (UUID id : alive) if (sides.get(id) == side) n++;
        return n;
    }

    public RoundSnapshot snapshot() {
        int a = aliveCount(Side.ATTACKERS), d = aliveCount(Side.DEFENDERS);
        if (solo) { // a side with nobody on it would end every round at once; pretend one player is hiding there
            if (online(Side.ATTACKERS).isEmpty()) a = Math.max(a, 1);
            if (online(Side.DEFENDERS).isEmpty()) d = Math.max(d, 1);
        }
        return new RoundSnapshot(a, d, false, bomb);
    }

    private RoundSnapshot startSnapshot() {
        int a = online(Side.ATTACKERS).size(), d = online(Side.DEFENDERS).size();
        if (solo) { a = Math.max(a, 1); d = Math.max(d, 1); }
        return new RoundSnapshot(a, d, false, BombState.NOT_PLANTED);
    }

    /** Buying is allowed in the buy phase and the first 15 seconds of the round. */
    public boolean isBuyTime() {
        if (deathmatch()) return flow.phase() == Phase.BUY || flow.phase() == Phase.LIVE; // in your spawn, any time
        return flow.phase() == Phase.BUY || (flow.phase() == Phase.LIVE && liveSecondsElapsed < 15);
    }

    /** How much of an enemy's damage this player takes: less on the smaller team (team sizes at round start). */
    public float damageTaken(UUID victim) {
        Side s = sides.get(victim);
        if (s == null || solo) return 1f;
        return Handicap.damageTaken(roundSize.getOrDefault(s, 0), roundSize.getOrDefault(s.other(), 0));
    }

    public boolean inBuyZone(ServerPlayer p) {
        Side s = sides.get(p.getUUID());
        return s != null && arena.buyZones.containsKey(s) && arena.buyZones.get(s).contains(p.position());
    }

    // ---- events from the game ----

    public void tick() {
        ticks++;
        for (ServerPlayer p : onlineAll()) {
            if (!alive.contains(p.getUUID())) continue;
            p.getFoodData().setFoodLevel(20);
            if (flow.phase() != Phase.ROUND_END && !arena.inBounds(p.position())) {
                onDeath(p, null, "fell out of the arena");
            }
        }
        hooks.tick(this);
        if (current != this) return;
        if (ticks % 20 == 0) {
            if (flow.phase() == Phase.LIVE) liveSecondsElapsed++;
            apply(flow.tickSecond(snapshot()));
            onUpdate.accept(this);
        }
    }

    /** A player in the match died (or left, or fell out of the arena). */
    public void onDeath(ServerPlayer victim, @Nullable KillCredit.Hit cause) { onDeath(victim, cause, "died"); }

    public void onDeath(ServerPlayer victim, @Nullable KillCredit.Hit cause, String howIfNobody) {
        UUID id = victim.getUUID();
        if (!alive.remove(id)) return;
        Side vSide = sides.get(id);
        KillCredit.Hit hit = cause != null ? cause : credit.creditFor(id, server.overworld().getGameTime()).orElse(null);
        if (deathmatch()) {
            deathmatchDeath(victim, vSide, hit, howIfNobody);
            return;
        }
        for (var h : BEFORE_DEATH_DROP) h.accept(this, victim);
        dropAndClear(victim);
        victim.setGameMode(GameType.SPECTATOR);
        PlayerRules.heal(victim);
        PlayerRules.freeze(victim, false);
        String killerName = null;
        Side kSide = null;
        Component weapon = Component.literal(howIfNobody);
        boolean headshot = false;
        if (hit != null) {
            kSide = sides.get(hit.attacker());
            ServerPlayer killer = server.getPlayerList().getPlayer(hit.attacker());
            killerName = killer != null ? killer.getScoreboardName() : null;
            weapon = hit.weapon();
            headshot = hit.headshot();
            if (kSide != null) {
                if (kSide == vSide) economy.payTeamKill(hit.attacker());
                else economy.payKill(hit.attacker(), hit.category());
            }
        }
        killFeed.accept(new KillInfo(killerName, kSide, victim.getScoreboardName(), vSide, weapon, headshot));
        changed();
    }

    /** Deathmatch: keep everything, respawn in your spawn at once; a kill scores and refills the killer. */
    private void deathmatchDeath(ServerPlayer victim, Side vSide, @Nullable KillCredit.Hit hit, String howIfNobody) {
        credit.forget(victim.getUUID());
        String killerName = null;
        Side kSide = null;
        ServerPlayer killer = null;
        Component weapon = Component.literal(howIfNobody);
        boolean headshot = false;
        if (hit != null) {
            kSide = sides.get(hit.attacker());
            killer = server.getPlayerList().getPlayer(hit.attacker());
            killerName = killer != null ? killer.getScoreboardName() : null;
            weapon = hit.weapon();
            headshot = hit.headshot();
        }
        killFeed.accept(new KillInfo(killerName, kSide, victim.getScoreboardName(), vSide, weapon, headshot));
        if (server.getPlayerList().getPlayer(victim.getUUID()) != null && !victim.hasDisconnected()) respawn(victim, vSide);
        if (kSide != null && kSide != vSide) {
            if (killer != null && alive.contains(killer.getUUID())) {
                com.breachpoint.shop.ShopService.refillAmmo(killer);
                com.breachpoint.shop.ShopService.topUpGrenades(killer);
            }
            apply(flow.onKill(kSide));
        }
        if (current == this) onUpdate.accept(this);
    }

    /** Deathmatch: back into the match at one of your side's spawns, healed, with full ammo and a moment of protection. */
    private void respawn(ServerPlayer p, Side s) {
        List<Spawn> spawns = arena.spawns.get(s);
        Spawn sp = spawns.get(server.overworld().getRandom().nextInt(spawns.size()));
        Teams.put(p, s);
        p.setGameMode(GameType.ADVENTURE);
        p.teleportTo(server.overworld(), sp.pos().x, sp.pos().y, sp.pos().z, sp.yaw(), 0);
        PlayerRules.heal(p);
        PlayerRules.freeze(p, flow.phase() == Phase.BUY);
        giveStarterKit(p, s);
        com.breachpoint.shop.ShopService.refillAmmo(p);
        protectedUntil.put(p.getUUID(), server.overworld().getGameTime() + SPAWN_PROTECTION_TICKS);
        alive.add(p.getUUID());
    }

    public void onLeave(ServerPlayer p) {
        if (alive.contains(p.getUUID())) onDeath(p, null, "left the game");
    }

    /** A player logged in: back in their team as a spectator until the next round, or out of the match. */
    public void onJoin(ServerPlayer p) {
        if (deathmatch() && sides.containsKey(p.getUUID()) && (flow.phase() == Phase.BUY || flow.phase() == Phase.LIVE)) {
            respawn(p, sides.get(p.getUUID()));
            com.breachpoint.shop.ShopService.topUpGrenades(p);
            changed();
            return;
        }
        if (sides.containsKey(p.getUUID())) {
            p.setGameMode(GameType.SPECTATOR);
            PlayerRules.freeze(p, false);
        }
    }

    /** A player joined a team mid-match with /bp join: they play from the next round. */
    public void addPlayer(ServerPlayer p, Side side) {
        if (alive.contains(p.getUUID())) onDeath(p, null); // switching sides mid-round: drops, round check
        sides.put(p.getUUID(), side);
        if (!economy.knows(p.getUUID())) economy.add(p.getUUID(), economy.settings().start());
        alive.remove(p.getUUID());
        p.getInventory().clearContent();
        p.setGameMode(GameType.SPECTATOR);
        if (deathmatch() && (flow.phase() == Phase.BUY || flow.phase() == Phase.LIVE)) {
            roundSize.merge(side, 1, Integer::sum);
            respawn(p, side);
            com.breachpoint.shop.ShopService.topUpGrenades(p);
        }
        changed();
    }

    public void removePlayer(ServerPlayer p) {
        if (alive.contains(p.getUUID())) onDeath(p, null);
        sides.remove(p.getUUID());
        changed();
    }

    public void reportBomb(BombState state) { reportBomb(state, bombSite); }

    /** The bomb changed; site is "A" or "B" when it was planted. */
    public void reportBomb(BombState state, String site) {
        if (state == BombState.PLANTED) bombWasPlanted = true;
        bomb = state;
        bombSite = state == BombState.NOT_PLANTED ? "" : site;
        changed();
    }

    private void changed() {
        if (current != this) return;
        apply(flow.onChange(snapshot()));
        onUpdate.accept(this);
    }

    // ---- applying the flow's decisions ----

    private void apply(List<FlowEvent> events) {
        for (FlowEvent e : events) {
            switch (e) {
                case RoundStarted r -> roundStarted(r.round());
                case LivePhaseStarted l -> livePhase();
                case RoundEnded r -> roundEnded(r);
                case HalfTime h -> halfTime();
                case MatchEnded m -> finish(m.winner(), false);
            }
        }
    }

    private void roundStarted(int round) {
        for (Side s : Side.values()) {
            if (!solo && online(s).isEmpty()) {
                apply(flow.forfeit(s));
                return;
            }
        }
        bomb = BombState.NOT_PLANTED;
        bombSite = "";
        bombWasPlanted = false;
        liveSecondsElapsed = 0;
        credit.clear();
        ServerLevel level = server.overworld();
        if (arena.bounds != null) {
            for (var type : CLEAR_ON_ROUND_START) level.getEntitiesOfClass(type, arena.bounds.aabb()).forEach(net.minecraft.world.entity.Entity::discard);
        }
        alive.clear();
        for (Side s : Side.values()) roundSize.put(s, online(s).size());
        announceHandicap();
        for (Side s : Side.values()) {
            List<ServerPlayer> players = online(s);
            List<Spawn> spawns = arena.spawns.get(s);
            for (int i = 0; i < players.size(); i++) {
                ServerPlayer p = players.get(i);
                Spawn sp = spawns.get(i % spawns.size());
                Teams.put(p, s);
                p.setGameMode(GameType.ADVENTURE);
                p.teleportTo(level, sp.pos().x, sp.pos().y, sp.pos().z, sp.yaw(), 0);
                PlayerRules.heal(p);
                PlayerRules.freeze(p, true);
                giveStarterKit(p, s);
                com.breachpoint.shop.ShopService.refillAmmo(p);
                if (deathmatch()) com.breachpoint.shop.ShopService.topUpGrenades(p);
                alive.add(p.getUUID());
                if (deathmatch()) {
                    title(p, Component.literal("Deathmatch"), Component.literal("First team to " + flow.killTarget() + " kills. Press B to buy").withStyle(ChatFormatting.YELLOW));
                    continue;
                }
                Component sub = switchedSides
                        ? Component.literal("Sides switched: you are now ").append(Teams.sideName(s))
                        : Component.literal("Buy phase: press B").withStyle(ChatFormatting.YELLOW);
                title(p, Component.literal(switchedSides ? "Half time" : "Round " + round), sub);
            }
        }
        switchedSides = false;
        hooks.onRoundStart(this);
        for (ServerPlayer p : onlineAll()) Slots.arrange(p); // the charge and any leftovers off the hotbar
    }

    private void announceHandicap() {
        if (solo) return;
        int a = roundSize.get(Side.ATTACKERS), d = roundSize.get(Side.DEFENDERS);
        if (a == d || a == 0 || d == 0) return;
        Side small = a < d ? Side.ATTACKERS : Side.DEFENDERS;
        int pct = Handicap.percent(roundSize.get(small), roundSize.get(small.other()));
        Component msg = Component.empty().append(Teams.sideName(small))
                .append(Component.literal(" are outnumbered " + Math.min(a, d) + " v " + Math.max(a, d) + ": they take " + pct + "% damage this round")
                        .withStyle(ChatFormatting.GRAY));
        for (ServerPlayer p : onlineAll()) p.sendSystemMessage(msg);
    }

    private void giveStarterKit(ServerPlayer p, Side s) {
        var inv = p.getInventory();
        Slots.arrange(p);
        if (!GunItems.isKnife(inv.items.get(Slots.KNIFE))) inv.items.set(Slots.KNIFE, GunItems.knife());
        if (inv.items.get(Slots.SECONDARY).isEmpty()) {
            GunItems.gunWithAmmo(s == Side.ATTACKERS ? "tacz:glock_17" : "tacz:p320", 2).forEach(g -> inv.items.set(Slots.SECONDARY, g));
        }
        Slots.select(p, inv.items.get(Slots.PRIMARY).isEmpty() ? Slots.SECONDARY : Slots.PRIMARY);
    }

    private void livePhase() {
        for (ServerPlayer p : onlineAll()) {
            PlayerRules.freeze(p, false);
            if (alive.contains(p.getUUID())) title(p, Component.literal("GO").withStyle(ChatFormatting.GREEN), Component.empty());
        }
    }

    private void roundEnded(RoundEnded r) {
        economy.payRound(r.result(), sides, alive, bombWasPlanted);
        Component t = Component.empty().append(Teams.sideName(r.result().winner())).append(" win");
        Component sub = Component.literal(reasonText(r.result().reason()) + "   " + r.attackersScore() + " - " + r.defendersScore());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) title(p, t, sub);
        hooks.onRoundEnd(this);
    }

    static String reasonText(RoundEndReason r) {
        return switch (r) {
            case ATTACKERS_ELIMINATED -> "All attackers eliminated";
            case DEFENDERS_ELIMINATED -> "All defenders eliminated";
            case TIME_EXPIRED -> "Time ran out";
            case BOMB_EXPLODED -> "The charge went off";
            case BOMB_DEFUSED -> "The charge was defused";
        };
    }

    private void halfTime() {
        Map<UUID, Side> swapped = new LinkedHashMap<>();
        sides.forEach((id, s) -> swapped.put(id, s.other()));
        sides.clear();
        sides.putAll(swapped);
        for (ServerPlayer p : onlineAll()) {
            p.getInventory().clearContent();
            Teams.put(p, sides.get(p.getUUID()));
            p.sendSystemMessage(Component.literal("Half time: switching sides. You are now on the ").append(Teams.sideName(sides.get(p.getUUID()))));
        }
        economy.resetHalf(sides.keySet());
        switchedSides = true;
    }

    private void finish(Optional<Side> winner, boolean stopped) {
        if (current != this) return;
        current = null;
        hooks.onMatchEnd(this);
        Component t = stopped ? Component.literal("Match stopped")
                : winner.map(w -> Component.empty().append(Teams.sideName(w)).append(" win the match")).orElse(Component.literal("Draw"));
        Component sub = Component.literal(flow.score(Side.ATTACKERS) + " - " + flow.score(Side.DEFENDERS));
        Optional<Spawn> lobby = ArenaStore.get(server).lobby();
        for (ServerPlayer p : onlineAll()) {
            p.getInventory().clearContent();
            PlayerRules.freeze(p, false);
            PlayerRules.heal(p);
            p.setGameMode(GameType.ADVENTURE);
            lobby.ifPresent(l -> p.teleportTo(server.overworld(), l.pos().x, l.pos().y, l.pos().z, l.yaw(), 0));
        }
        // those who chose /bp join spectators during the match were put in Spectator mode too
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getTeam() == null || !Teams.SPECTATORS.equals(p.getTeam().getName())) continue;
            if (p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) continue;
            p.setGameMode(GameType.ADVENTURE);
            lobby.ifPresent(l -> p.teleportTo(server.overworld(), l.pos().x, l.pos().y, l.pos().z, l.yaw(), 0));
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) title(p, t, sub);
        savedRules.restore(server);
        onUpdate.accept(this);
    }

    // ---- helpers ----

    private void dropAndClear(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) continue;
            if (DROP_ON_DEATH.stream().anyMatch(pr -> pr.test(st))) p.drop(st.copy(), true, false);
        }
        inv.clearContent();
    }

    public static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    private static void chatFeed(KillInfo k) {
        MatchManager m = current;
        if (m == null) return;
        Component line = k.killer() == null
                ? Component.literal(k.victim() + " ").append(k.weapon())
                : Component.literal(k.killer() + " [").append(k.weapon()).append(k.headshot() ? " ◎" : "").append("] " + k.victim());
        m.server.getPlayerList().broadcastSystemMessage(line, false);
    }
}
