package com.breachpoint.match;

import com.breachpoint.arena.Arena;
import com.breachpoint.arena.ArenaCommands;
import com.breachpoint.arena.ArenaStore;
import com.breachpoint.core.GameMode;
import com.breachpoint.core.Modes;
import com.breachpoint.core.Side;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.Optional;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /bp join, /bp start, /bp stop, /bp status. */
public final class MatchCommands {
    private MatchCommands() {}

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bp) {
        var join = literal("join");
        for (Side s : Side.values()) join.then(literal(s == Side.ATTACKERS ? "attackers" : "defenders").executes(ctx -> join(ctx, s)));
        join.then(literal("auto").executes(ctx -> join(ctx, autoSide(ctx))));
        join.then(literal("spectators").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            MatchManager.get().ifPresent(m -> m.removePlayer(p));
            Teams.putSpectator(p);
            if (MatchManager.get().isPresent()) p.setGameMode(GameType.SPECTATOR);
            ctx.getSource().sendSuccess(() -> Component.literal("You are spectating"), false);
            return 1;
        }));
        bp.then(join);

        bp.then(literal("start").requires(s -> s.hasPermission(2))
                .then(argument("arena", StringArgumentType.word()).suggests(ArenaCommands.ARENAS)
                        .executes(ctx -> start(ctx, "bomb", 0))
                        .then(argument("mode", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Modes.all().stream().map(GameMode::id), b))
                                .executes(ctx -> start(ctx, StringArgumentType.getString(ctx, "mode"), 0))
                                .then(argument("kills", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1000))
                                        .executes(ctx -> start(ctx, StringArgumentType.getString(ctx, "mode"),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "kills")))))));
        bp.then(literal("stop").requires(s -> s.hasPermission(2)).executes(ctx -> {
            var m = MatchManager.get();
            if (m.isEmpty()) return fail(ctx, "No match is running");
            m.get().stop();
            return 1;
        }));
        // dev-only (-Dbreachpoint.solo=true): plant a charge where you stand, to test defusing alone
        bp.then(literal("devplant").requires(src -> src.hasPermission(2) && MatchManager.soloAllowed()).executes(ctx -> {
            var m = MatchManager.get();
            if (m.isEmpty()) return 0;
            String err = com.breachpoint.bomb.BombService.devPlant(m.get(), ctx.getSource().getPlayerOrException());
            ctx.getSource().sendSuccess(() -> Component.literal(err.isEmpty() ? "Charge planted" : err), false);
            return err.isEmpty() ? 1 : 0;
        }));
        bp.then(literal("status").executes(ctx -> {
            var m = MatchManager.get();
            if (m.isEmpty()) {
                ctx.getSource().sendSuccess(() -> Component.literal("No match running"), false);
                return 0;
            }
            MatchManager mm = m.get();
            ctx.getSource().sendSuccess(() -> Component.literal(mm.arena.name + " (" + mm.flow.mode().id() + "), round " + mm.flow.round()
                    + ", " + mm.flow.phase().name().toLowerCase() + " " + mm.flow.secondsLeft() + "s, attackers "
                    + mm.flow.score(Side.ATTACKERS) + " - " + mm.flow.score(Side.DEFENDERS) + " defenders"), false);
            return 1;
        }));
    }

    private static Side autoSide(CommandContext<CommandSourceStack> ctx) {
        int a = 0, d = 0;
        for (ServerPlayer p : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            Optional<Side> s = Teams.sideOf(p);
            if (s.isPresent() && s.get() == Side.ATTACKERS) a++;
            if (s.isPresent() && s.get() == Side.DEFENDERS) d++;
        }
        try {
            Optional<Side> mine = Teams.sideOf(ctx.getSource().getPlayerOrException());
            if (mine.isPresent()) { if (mine.get() == Side.ATTACKERS) a--; else d--; }
        } catch (CommandSyntaxException ignored) {}
        return a <= d ? Side.ATTACKERS : Side.DEFENDERS;
    }

    private static int join(CommandContext<CommandSourceStack> ctx, Side side) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Teams.put(p, side);
        var m = MatchManager.get();
        if (m.isPresent()) {
            m.get().addPlayer(p, side);
            p.sendSystemMessage(Component.literal("You join the ").append(Teams.sideName(side)).append(" from the next round"));
        } else {
            p.sendSystemMessage(Component.literal("You joined the ").append(Teams.sideName(side)));
        }
        return 1;
    }

    /** kills: deathmatch's kill target (0: the match.json default). */
    private static int start(CommandContext<CommandSourceStack> ctx, String modeId, int kills) {
        Optional<Arena> arena = ArenaStore.get(ctx.getSource().getServer()).arena(StringArgumentType.getString(ctx, "arena"));
        if (arena.isEmpty()) return fail(ctx, "No arena with that name (/bp arena list)");
        Optional<GameMode> mode = Modes.byId(modeId);
        if (mode.isEmpty()) return fail(ctx, "Unknown mode " + modeId);
        Optional<String> error = MatchManager.start(ctx.getSource().getServer(), arena.get(), mode.get(), MatchManager.soloAllowed(), kills);
        if (error.isPresent()) return fail(ctx, error.get());
        ctx.getSource().sendSuccess(() -> Component.literal((mode.get().rounds() ? "Match" : "Deathmatch to " + MatchManager.get().map(m -> m.flow.killTarget()).orElse(kills) + " kills") + " started on " + arena.get().name).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
