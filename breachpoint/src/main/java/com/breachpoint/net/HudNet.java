package com.breachpoint.net;

import com.breachpoint.core.Phase;
import com.breachpoint.core.Side;
import com.breachpoint.match.KillInfo;
import com.breachpoint.match.MatchManager;
import com.breachpoint.match.Teams;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** HUD and kill feed packets. */
public final class HudNet {
    private HudNet() {}

    /** Client-side handlers, set by the client setup. */
    public static Consumer<HudSyncPayload> onHud = p -> {};
    public static Consumer<KillFeedPayload> onKill = p -> {};
    public static Consumer<FlashPayload> onFlash = p -> {};
    public static Consumer<ShakePayload> onShake = p -> {};
    /** Smoke clouds to send with the HUD (filled in by the grenades). */
    public static Supplier<List<HudSyncPayload.Smoke>> smokes = List::of;

    static void register(PayloadRegistrar r) {
        r.playToClient(HudSyncPayload.TYPE, HudSyncPayload.CODEC, (p, ctx) -> onHud.accept(p));
        r.playToClient(KillFeedPayload.TYPE, KillFeedPayload.CODEC, (p, ctx) -> onKill.accept(p));
        r.playToClient(FlashPayload.TYPE, FlashPayload.CODEC, (p, ctx) -> onFlash.accept(p));
        r.playToClient(ShakePayload.TYPE, ShakePayload.CODEC, (p, ctx) -> onShake.accept(p));
    }

    /** Hooks the HUD into the match. Called once at mod setup. */
    public static void install() {
        MatchManager.onUpdate = HudNet::sync;
        MatchManager.killFeed = HudNet::kill;
    }

    static String sideId(Side s) { return s == null ? "" : s.name().toLowerCase(Locale.ROOT); }

    /** Who sees the match HUD: everyone playing, plus the match spectators team. */
    static List<ServerPlayer> audience(MatchManager m) {
        List<ServerPlayer> out = new ArrayList<>(m.onlineAll());
        for (ServerPlayer p : m.server.getPlayerList().getPlayers()) {
            if (!out.contains(p) && p.getTeam() != null && Teams.SPECTATORS.equals(p.getTeam().getName())) out.add(p);
        }
        return out;
    }

    public static void sync(MatchManager m) {
        if (MatchManager.get().orElse(null) != m || m.flow.phase() == Phase.MATCH_END) {
            clear(m.server);
            return;
        }
        List<HudSyncPayload.Smoke> sm = smokes.get();
        int atkTotal = m.online(Side.ATTACKERS).size(), defTotal = m.online(Side.DEFENDERS).size();
        for (ServerPlayer p : audience(m)) {
            var id = p.getUUID();
            Side side = m.sideOf(id).orElse(null);
            Net.send(p, new HudSyncPayload(true, m.flow.phase().name(), m.flow.secondsLeft(), m.flow.round(),
                    m.flow.score(Side.ATTACKERS), m.flow.score(Side.DEFENDERS),
                    m.aliveCount(Side.ATTACKERS), Math.max(atkTotal, m.aliveCount(Side.ATTACKERS)),
                    m.aliveCount(Side.DEFENDERS), Math.max(defTotal, m.aliveCount(Side.DEFENDERS)),
                    side == null ? 0 : m.economy.money(id), m.economy.lastChange(id), m.economy.changes(id),
                    sideId(side), m.bombSite(), m.deathmatch() ? m.flow.killTarget() : 0, sm));
        }
    }

    public static void clear(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.send(p, HudSyncPayload.NONE);
    }

    public static void kill(KillInfo k) {
        MatchManager m = MatchManager.get().orElse(null);
        if (m == null) return;
        KillFeedPayload payload = new KillFeedPayload(k.killer() == null ? "" : k.killer(), k.victim(), k.weapon().getString(),
                k.headshot(), sideId(k.killerSide()), sideId(k.victimSide()));
        for (ServerPlayer p : audience(m)) Net.send(p, payload);
    }
}
