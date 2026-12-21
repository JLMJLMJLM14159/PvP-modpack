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
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import com.breachpoint.shop.ShopService;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import com.breachpoint.net.Net;
import com.breachpoint.match.MatchManager;

@Mod(Breachpoint.MOD_ID)
public class Breachpoint {
    public static final String MOD_ID = "breachpoint";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Breachpoint(IEventBus modBus, ModContainer container) {
        modBus.addListener(Net::register);
        BpItems.register(modBus);
        com.breachpoint.mode.ModeRegistry.register("bomb", new com.breachpoint.mode.BombDefusalMode());
        com.breachpoint.bomb.BombService.registerEvents();
        ShopService.MAKERS.put("defuse_kit", e -> new net.minecraft.world.item.ItemStack(BpItems.DEFUSE_KIT.get()));
        ShopService.isDefuseKit = st -> st.is(BpItems.DEFUSE_KIT.get());
        if (FMLEnvironment.dist == Dist.CLIENT) com.breachpoint.client.BreachpointClient.init(modBus);
        com.breachpoint.net.HudNet.install();
        ShopService.afterPurchase = p -> MatchManager.get().ifPresent(com.breachpoint.net.HudNet::sync);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> BpConfig.load());
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> ShopService.validate());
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
