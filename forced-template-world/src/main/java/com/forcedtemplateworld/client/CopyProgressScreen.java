package com.forcedtemplateworld.client;

import com.forcedtemplateworld.WorldCopier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Shown while a template is being unzipped on a background thread. */
public class CopyProgressScreen extends Screen {
    private static final int BAR_WIDTH = 240;
    private static final int BAR_HEIGHT = 10;

    private final String templateName;
    private final WorldCopier.Progress progress;
    private Button cancelButton;

    public CopyProgressScreen(String templateName, WorldCopier.Progress progress) {
        super(Component.translatable("forcedtemplateworld.loading"));
        this.templateName = templateName;
        this.progress = progress;
    }

    @Override
    protected void init() {
        cancelButton = addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> {
            progress.cancel();
            b.active = false;
            b.setMessage(Component.translatable("forcedtemplateworld.cancelling"));
        }).bounds(width / 2 - 75, height / 2 + 40, 150, 20).build());
        if (progress.isCancelled()) cancelButton.active = false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int y = height / 2 - 30;
        g.drawCenteredString(font, title, cx, y, 0xFFFFFF);
        g.drawCenteredString(font, Component.literal(templateName), cx, y + 12, 0xA0A0A0);

        int left = cx - BAR_WIDTH / 2;
        int top = y + 30;
        g.fill(left - 1, top - 1, left + BAR_WIDTH + 1, top + BAR_HEIGHT + 1, 0xFF808080);
        g.fill(left, top, left + BAR_WIDTH, top + BAR_HEIGHT, 0xFF000000);

        float f = progress.fraction();
        String text;
        if (f >= 0) {
            g.fill(left, top, left + Math.round(BAR_WIDTH * f), top + BAR_HEIGHT, 0xFF5BB531);
            text = String.format(Locale.ROOT, "%d%%  (%s / %s)", Math.round(f * 100), mb(progress.done()), mb(progress.total()));
        } else {
            // Size unknown: bouncing block so it is clear the game hasn't frozen.
            int block = 40;
            long t = System.currentTimeMillis() / 8 % (2L * (BAR_WIDTH - block));
            int x = (int) (t < BAR_WIDTH - block ? t : 2L * (BAR_WIDTH - block) - t);
            g.fill(left + x, top, left + x + block, top + BAR_HEIGHT, 0xFF5BB531);
            text = mb(progress.done());
        }
        g.drawCenteredString(font, text, cx, top + BAR_HEIGHT + 6, 0xFFFFFF);
    }

    private static String mb(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
    }
}
