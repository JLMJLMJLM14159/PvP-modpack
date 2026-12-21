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
        ShopService.registerEvents();
        ShopService.MAKERS.put("defuse_kit", e -> new net.minecraft.world.item.ItemStack(BpItems.DEFUSE_KIT.get()));
        ShopService.isDefuseKit = st -> st.is(BpItems.DEFUSE_KIT.get());
        ShopService.MAKERS.put("grenade", e -> com.breachpoint.grenade.GrenadeKind.byId(e.itemId())
                .map(k -> new net.minecraft.world.item.ItemStack(BpItems.grenadeItem(k))).orElse(net.minecraft.world.item.ItemStack.EMPTY));
        ShopService.grenadeKind = st -> st.getItem() instanceof com.breachpoint.grenade.GrenadeItem g ? java.util.Optional.of(g.kind.id) : java.util.Optional.empty();
        MatchManager.DROP_ON_DEATH.add(st -> st.getItem() instanceof com.breachpoint.grenade.GrenadeItem);
        MatchManager.CLEAR_ON_ROUND_START.add(com.breachpoint.grenade.GrenadeEntity.class);
        com.breachpoint.net.HudNet.smokes = () -> com.breachpoint.grenade.GrenadeEntity.activeSmokes().stream()
                .map(g -> new com.breachpoint.net.HudSyncPayload.Smoke(g.smokeCentre().x, g.smokeCentre().y, g.smokeCentre().z,
                        (float) com.breachpoint.grenade.GrenadeEntity.SMOKE_RADIUS)).toList();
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
