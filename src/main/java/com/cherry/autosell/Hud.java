package com.cherry.autosell;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class Hud {
    private record Palette(int accent, int soft, int statusOn, int statusOff) {}

    private static Palette palette(String theme) {
        return switch (theme == null ? "PURPLE" : theme) {
            case "GREEN"  -> new Palette(0xFF35C979, 0xFF8AF0B2, 0xFF69E69A, 0xFF9297A4);
            case "BLUE"   -> new Palette(0xFF438DFF, 0xFF9CC5FF, 0xFF69A8FF, 0xFF9297A4);
            case "PINK"   -> new Palette(0xFFE36AA9, 0xFFFFA0D9, 0xFF69E69A, 0xFF9297A4);
            case "CYAN"   -> new Palette(0xFF28C7D8, 0xFF9CEEF3, 0xFF69E69A, 0xFF9297A4);
            case "ORANGE" -> new Palette(0xFFFF963D, 0xFFFFC18F, 0xFF69E69A, 0xFF9297A4);
            case "RED"    -> new Palette(0xFFE64B55, 0xFFFFA0A5, 0xFF69E69A, 0xFF9297A4);
            case "GOLD"   -> new Palette(0xFFE4B93F, 0xFFFFE59A, 0xFF69E69A, 0xFF9297A4);
            default       -> new Palette(0xFFE612B4, 0xFFFF8AD8, 0xFF69E69A, 0xFF9297A4);
        };
    }

    public static void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        Config c = CherryClient.config;
        if (c == null || !c.hud || client.player == null || client.options.hudHidden || client.currentScreen != null) return;

        boolean on = CherryClient.SELLER.enabled;
        float scale = Math.max(0.70f, Math.min(1.60f, c.hudScalePercent / 100.0f));
        int baseW = 128, baseH = 46;
        int scaledW = Math.round(baseW * scale);
        int scaledH = Math.round(baseH * scale);
        int availableX = Math.max(0, client.getWindow().getScaledWidth() - scaledW - 12);
        int availableY = Math.max(0, client.getWindow().getScaledHeight() - scaledH - 12);
        int x = 6 + Math.round(availableX * Math.max(0, Math.min(100, c.hudXPercent)) / 100.0f);
        int y = 6 + Math.round(availableY * Math.max(0, Math.min(100, c.hudYPercent)) / 100.0f);

        Palette colors = palette(c.hudTheme);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(scale, scale);

        ctx.fill(0, 0, baseW, baseH, 0xD0101014);
        ctx.fill(0, 0, 2, baseH, colors.accent());
        ctx.fill(2, 0, baseW, 1, 0x553F3F3F);
        ctx.drawItem(new ItemStack(Items.SWEET_BERRIES), 6, 3);
        ctx.drawTextWithShadow(client.textRenderer, UiText.of("Cherry Auto Sell", true), 25, 7, 0xFFFFFFFF);
        ctx.drawTextWithShadow(client.textRenderer, UiText.of(on ? "Ligado" : "Desligado", false), 8, 22,
                on ? colors.statusOn() : colors.statusOff());
        ctx.drawTextWithShadow(client.textRenderer, UiText.of("Vendas: " + c.totalSales, false), 8, 33, colors.soft());

        ctx.getMatrices().popMatrix();
    }
}
