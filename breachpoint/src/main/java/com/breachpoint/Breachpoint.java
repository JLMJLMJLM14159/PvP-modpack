package com.breachpoint;

import com.breachpoint.arena.ArenaCommands;
import com.breachpoint.arena.Outlines;
import com.breachpoint.config.BpConfig;
import com.breachpoint.match.MatchCommands;
import com.breachpoint.match.MatchEvents;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(Breachpoint.MOD_ID)
public class Breachpoint {
    public static final String MOD_ID = "breachpoint";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Breachpoint(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> BpConfig.load());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> {
            LiteralArgumentBuilder<CommandSourceStack> bp = Commands.literal("bp");
            ArenaCommands.register(bp);
            MatchCommands.register(bp);
            e.getDispatcher().register(bp);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> Outlines.tick());
        MatchEvents.register();
    }
}
