package com.breachpoint.arena;

import com.breachpoint.core.ArenaRules;
import com.breachpoint.core.GameMode;
import com.breachpoint.core.Modes;
import com.breachpoint.core.Side;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /bp arena ... and /bp lobby ... (operators). */
public final class ArenaCommands {
    private ArenaCommands() {}

    public static final SuggestionProvider<CommandSourceStack> ARENAS = (ctx, b) ->
            SharedSuggestionProvider.suggest(ArenaStore.get(ctx.getSource().getServer()).arenas().stream().map(a -> a.name), b);

    private static final SimpleCommandExceptionType IN_PLAY = new SimpleCommandExceptionType(Component.literal("That arena is being played: /bp stop first"));
    private static final SimpleCommandExceptionType NO_ARENA = new SimpleCommandExceptionType(Component.literal("No arena with that name (/bp arena list)"));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bp) {
        LiteralArgumentBuilder<CommandSourceStack> arena = literal("arena");
        arena.requires(s -> s.hasPermission(2));
        arena.then(literal("create").then(argument("name", StringArgumentType.word()).executes(ctx -> {
            String name = StringArgumentType.getString(ctx, "name");
            ArenaStore store = store(ctx);
            if (store.arena(name).isPresent()) return fail(ctx, "Arena " + name + " already exists");
            store.create(name);
            return ok(ctx, "Created arena " + name.toLowerCase(Locale.ROOT) + ". Next: spawns, sites, buy zones and bounds (/bp arena info " + name + ")");
        })));
        arena.then(literal("delete").then(argument("name", StringArgumentType.word()).suggests(ARENAS).executes(ctx -> {
            String name = StringArgumentType.getString(ctx, "name");
            editable(ctx);
            if (!store(ctx).delete(name)) throw NO_ARENA.create();
            return ok(ctx, "Deleted arena " + name);
        })));
        arena.then(literal("list").executes(ctx -> {
            var all = store(ctx).arenas();
            if (all.isEmpty()) return ok(ctx, "No arenas yet (/bp arena create <name>)");
            for (Arena a : all) ok(ctx, a.name + ": " + readiness(a));
            return all.size();
        }));
        arena.then(literal("info").then(argument("name", StringArgumentType.word()).suggests(ARENAS).executes(ctx -> {
            Arena a = arena(ctx);
            ok(ctx, a.name + ": " + a.spawns.get(Side.ATTACKERS).size() + " attacker spawns, " + a.spawns.get(Side.DEFENDERS).size()
                    + " defender spawns, sites " + (a.sites.isEmpty() ? "none" : String.join(", ", a.sites.keySet())));
            for (GameMode m : Modes.all()) {
                List<String> problems = ArenaRules.problems(a.shape(), m);
                if (problems.isEmpty()) ok(ctx, "Ready for " + m.id());
                else {
                    fail(ctx, "Not ready for " + m.id() + ":");
                    problems.forEach(p -> fail(ctx, "  " + p));
                }
            }
            showAll(ctx, a);
            return 1;
        })));
        for (Side side : Side.values()) {
            String key = side.name().toLowerCase(Locale.ROOT);
            arena.then(literal("spawn").then(argument("name", StringArgumentType.word()).suggests(ARENAS).then(literal(key).executes(ctx -> {
                Arena a = editable(ctx);
                // where the command runs from: the player, or "execute positioned ... rotated ..." in a function
                var src = ctx.getSource();
                List<Spawn> list = a.spawns.get(side);
                if (list.size() >= ArenaRules.MAX_SPAWNS) return fail(ctx, "Already " + ArenaRules.MAX_SPAWNS + " " + key + " spawns (/bp arena clearspawns " + a.name + " " + key + ")");
                list.add(new Spawn(src.getPosition(), src.getRotation().y));
                store(ctx).setDirty();
                return ok(ctx, "Added " + key + " spawn " + list.size() + " of " + ArenaRules.MAX_SPAWNS);
            }))));
            arena.then(literal("clearspawns").then(argument("name", StringArgumentType.word()).suggests(ARENAS).then(literal(key).executes(ctx -> {
                Arena a = editable(ctx);
                a.spawns.get(side).clear();
                store(ctx).setDirty();
                return ok(ctx, "Removed all " + key + " spawns");
            }))));
            arena.then(literal("buyzone").then(argument("name", StringArgumentType.word()).suggests(ARENAS).then(literal(key)
                    .then(argument("from", BlockPosArgument.blockPos()).then(argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                        Arena a = editable(ctx);
                        Box b = box(ctx);
                        a.buyZones.put(side, b);
                        store(ctx).setDirty();
                        Outlines.show(ctx.getSource().getLevel(), b, side == Side.ATTACKERS ? 0xFF5555 : 0x5555FF);
                        return ok(ctx, "Set the " + key + " buy zone");
                    }))))));
        }
        for (String site : ArenaRules.SITES) {
            arena.then(literal("site").then(argument("name", StringArgumentType.word()).suggests(ARENAS).then(literal(site)
                    .then(argument("from", BlockPosArgument.blockPos()).then(argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                        Arena a = editable(ctx);
                        Box b = box(ctx);
                        a.sites.put(site, b);
                        store(ctx).setDirty();
                        Outlines.show(ctx.getSource().getLevel(), b, 0xFFAA00);
                        return ok(ctx, "Set site " + site);
                    }))))));
        }
        arena.then(literal("bounds").then(argument("name", StringArgumentType.word()).suggests(ARENAS)
                .then(argument("from", BlockPosArgument.blockPos()).then(argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                    Arena a = editable(ctx);
                    a.bounds = box(ctx);
                    store(ctx).setDirty();
                    Outlines.show(ctx.getSource().getLevel(), a.bounds, 0xFFFFFF);
                    return ok(ctx, "Set the bounds. Anyone outside them during a round dies.");
                })))));
        bp.then(arena);

        bp.then(literal("lobby").then(literal("set").requires(s -> s.hasPermission(2)).executes(ctx -> {
            var src = ctx.getSource();
            store(ctx).setLobby(new Spawn(src.getPosition(), src.getRotation().y));
            return ok(ctx, "Lobby set here");
        })).then(literal("tp").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            var lobby = store(ctx).lobby();
            if (lobby.isEmpty()) return fail(ctx, "No lobby set (/bp lobby set)");
            p.teleportTo(ctx.getSource().getServer().overworld(), lobby.get().pos().x, lobby.get().pos().y, lobby.get().pos().z, lobby.get().yaw(), 0);
            return 1;
        })));
    }

    public static String readiness(Arena a) {
        StringBuilder sb = new StringBuilder();
        for (GameMode m : Modes.all()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(ArenaRules.problems(a.shape(), m).isEmpty() ? "ready for " + m.id() : "not ready for " + m.id());
        }
        return sb.toString();
    }

    private static void showAll(CommandContext<CommandSourceStack> ctx, Arena a) {
        var level = ctx.getSource().getLevel();
        a.sites.values().forEach(b -> Outlines.show(level, b, 0xFFAA00));
        a.buyZones.forEach((s, b) -> Outlines.show(level, b, s == Side.ATTACKERS ? 0xFF5555 : 0x5555FF));
        if (a.bounds != null) Outlines.show(level, a.bounds, 0xFFFFFF);
    }

    private static ArenaStore store(CommandContext<CommandSourceStack> ctx) { return ArenaStore.get(ctx.getSource().getServer()); }

    /** The named arena, unless a match is being played on it (editing it then would break the running match). */
    private static Arena editable(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name").toLowerCase(Locale.ROOT);
        if (com.breachpoint.match.MatchManager.get().filter(m -> m.arena.name.equals(name)).isPresent()) throw IN_PLAY.create();
        return arena(ctx);
    }

    private static Arena arena(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return store(ctx).arena(StringArgumentType.getString(ctx, "name")).orElseThrow(NO_ARENA::create);
    }

    private static Box box(CommandContext<CommandSourceStack> ctx) {
        return Box.of(BlockPosArgument.getBlockPos(ctx, "from"), BlockPosArgument.getBlockPos(ctx, "to"));
    }

    static int ok(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    static int fail(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
