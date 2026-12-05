package com.cherry.autosell;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class Hud {
    public static void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        Config c = CherryClient.config;
        if (!c.hud || client.player == null || client.options.hudHidden || client.currentScreen != null) return;
        boolean on = CherryClient.SELLER.enabled;
        int x = 6, y = 6, w = 128, h = 46;
        ctx.fill(x, y, x + w, y + h, 0xD0101014);
        ctx.fill(x, y, x + 2, y + h, 0xFFE612B4);
        ctx.drawItem(new ItemStack(Items.SWEET_BERRIES), x + 6, y + 3);
        ctx.drawTextWithShadow(client.textRenderer, "Cherry Auto Sell", x + 25, y + 7, 0xFFFFFFFF);
        ctx.drawTextWithShadow(client.textRenderer, on ? "Ligado" : "Desligado", x + 8, y + 22, on ? 0xFF55E67A : 0xFFAA8CA4);
        ctx.drawTextWithShadow(client.textRenderer, "Vendas: " + c.totalSales, x + 8, y + 33, 0xFFFF8AD8);
    }
}
