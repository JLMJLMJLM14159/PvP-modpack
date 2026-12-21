package com.forcedtemplateworld.mixin;

import com.forcedtemplateworld.ForcedTemplateWorld;
import com.forcedtemplateworld.WorldCopier;
import com.forcedtemplateworld.client.CopyProgressScreen;
import net.minecraft.FileUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    /**
     * openFresh is what the "Create New World" button calls. Instead of opening the Create World screen,
     * copy the template and load straight into it.
     */
    @Inject(method = "openFresh", at = @At("HEAD"), cancellable = true)
    private static void forcedtemplateworld$createFromTemplate(Minecraft mc, @Nullable Screen lastScreen, CallbackInfo ci) {
        ci.cancel();
        // Vanilla also calls openFresh (with no previous screen) when the world list is empty: on opening
        // Singleplayer with no worlds, or after deleting the last one. Don't create a world then; stay on the empty list.
        if (lastScreen == null) return;
        Screen back = lastScreen;
        Path template = ForcedTemplateWorld.templatePath();

        String folder;
        try {
            if (!Files.isRegularFile(template)) {
                showError(mc, back, Component.translatable("forcedtemplateworld.error.missing", template.toString()));
                return;
            }
            String levelName = WorldCopier.readLevelName(template);
            folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), levelName, "");
        } catch (Exception e) {
            ForcedTemplateWorld.LOGGER.error("Could not read world template {}", template, e);
            showError(mc, back, Component.translatable("forcedtemplateworld.error.failed", String.valueOf(e.getMessage())));
            return;
        }

        Path worldDir = mc.getLevelSource().getBaseDir().resolve(folder);
        WorldCopier.Progress progress = new WorldCopier.Progress();
        mc.forceSetScreen(new CopyProgressScreen(ForcedTemplateWorld.TEMPLATE_FILE_NAME, progress));
        Thread worker = new Thread(() -> {
            try {
                WorldCopier.copyWorld(template, worldDir, progress);
            } catch (WorldCopier.CancelledException e) {
                ForcedTemplateWorld.LOGGER.info("Cancelled copying world template");
                mc.execute(() -> mc.setScreen(back));
                return;
            } catch (Exception e) {
                ForcedTemplateWorld.LOGGER.error("Failed to create world from template {}", template, e);
                mc.execute(() -> showError(mc, back, Component.translatable("forcedtemplateworld.error.failed", String.valueOf(e.getMessage()))));
                return;
            }
            mc.execute(() -> {
                ForcedTemplateWorld.LOGGER.info("Created world '{}' from {}", folder, template);
                mc.createWorldOpenFlows().openWorld(folder, () -> mc.setScreen(back));
            });
        }, "Forced Template World copy");
        worker.setDaemon(true);
        worker.start();
    }

    private static void showError(Minecraft mc, Screen back, Component message) {
        mc.setScreen(new AlertScreen(() -> mc.setScreen(back), Component.translatable("forcedtemplateworld.error.title"), message));
    }
}
