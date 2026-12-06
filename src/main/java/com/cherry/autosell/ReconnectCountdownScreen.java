package com.cherry.autosell;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Full-screen reconnect status shown after a radar-triggered disconnect. */
public final class ReconnectCountdownScreen extends Screen {
    public ReconnectCountdownScreen() {
        super(Text.literal("Cherry Auto Sell - Reconectando"));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xFF101115);
        int panelW = Math.min(360, width - 32);
        int panelH = 176;
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;
        ctx.fill(left, top, left + panelW, top + panelH, 0xFF1B1E26);
        ctx.fill(left, top, left + panelW, top + 2, 0xFF9B6AF4);

        drawCentered(ctx, "CHERRY AUTO SELL", top + 22, 0xFFFFFFFF);
        drawCentered(ctx, "Farm protegida!", top + 52, 0xFFB995FF);
        drawCentered(ctx, "Jogador monitorado detectado", top + 76, 0xFFB0B3BF);

        int seconds = ReconnectManager.getRemainingSeconds();
        String timer = String.format("%02d:%02d", seconds / 60, seconds % 60);
        drawCentered(ctx, timer, top + 101, 0xFFB995FF);
        drawCentered(ctx, ReconnectManager.getStatus(), top + 132, 0xFFE3E3EA);
        drawCentered(ctx, "O Cherry tentará reconectar automaticamente", top + 153, 0xFF858A98);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawCentered(DrawContext ctx, String value, int y, int color) {
        Text styled = UiText.of(value, false);
        int x = (width - textRenderer.getWidth(styled)) / 2;
        ctx.drawTextWithShadow(textRenderer, styled, x, y, color);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
