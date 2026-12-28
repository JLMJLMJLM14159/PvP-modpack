package com.breachpoint.client;

import com.breachpoint.net.Net;
import com.breachpoint.net.OpenShopRequest;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Client-only setup. Only called on the physical client. */
public final class BreachpointClient {
    public static final KeyMapping SHOP_KEY = new KeyMapping("key.breachpoint.shop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.breachpoint");

    private BreachpointClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(SHOP_KEY);
            for (KeyMapping k : LoadoutClient.ALL) e.register(k);
        });
        NeoForge.EVENT_BUS.addListener(LoadoutClient::preTick);
        NeoForge.EVENT_BUS.addListener(LoadoutClient::postTick);
        NeoForge.EVENT_BUS.addListener(LoadoutClient::onScroll);
        NeoForge.EVENT_BUS.addListener(LoadoutClient::onScreen);
        NeoForge.EVENT_BUS.addListener(LoadoutClient::onLayer);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (SHOP_KEY.consumeClick()) {
                if (Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().hasChannel(OpenShopRequest.TYPE)) {
                    PacketDistributor.sendToServer(new OpenShopRequest());
                }
            }
        });
        Net.onShopState = ShopScreen::onState;
        modBus.addListener(HudOverlay::register);
        HudOverlay.chargeIcon = () -> new net.minecraft.world.item.ItemStack(com.breachpoint.BpItems.BREACH_CHARGE.get());
        com.breachpoint.net.HudNet.onHud = ClientState::onHud;
        com.breachpoint.net.HudNet.onKill = KillFeed::onKill;
        com.breachpoint.net.HudNet.onFlash = ClientState::onFlash;
        com.breachpoint.net.HudNet.onShake = ClientState::onShake;
        NeoForge.EVENT_BUS.addListener(ClientState::shakeCamera);
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(com.breachpoint.BpItems.GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) -> {
            // no hunger on a Breachpoint server (it keeps food full), so no hunger bar
            var c = Minecraft.getInstance().getConnection();
            if (e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.FOOD_LEVEL) && c != null && c.hasChannel(OpenShopRequest.TYPE)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(SmokeTags::onNameTag);
        NeoForge.EVENT_BUS.addListener(SmokeClouds::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> ClientState.onHud(com.breachpoint.net.HudSyncPayload.NONE));
    }
}
