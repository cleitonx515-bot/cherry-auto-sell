package com.cherry.autosell;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

public class MenuScreen extends Screen {
    private static final int DESIGN_W = 813, DESIGN_H = 563, SIDEBAR = 200;
    private static final int BG = 0xFF101115, PANEL = 0xFF1B1E24, BORDER = 0xFF292D35;
    private static final int TEXT = 0xFFF3F2F7, MUTED = 0xFF92949F, PURPLE = 0xFF9B6AF4;
    private static final int TRACK = 0xFF30333D;

    private enum Page { VENDAS("Vendas"), RADAR("Radar"), CONEXAO("Conexão"), HUD("HUD"), APARENCIA("Aparência");
        final String label;
        Page(String label) { this.label = label; }
    }
    private record Hit(double x, double y, double w, double h, Runnable action) {}
    private record Slider(double x, double y, double w, int min, int max, int step, IntConsumer setter) {}

    private Page page = Page.VENDAS;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private double scale = 1, offsetX, offsetY;
    private boolean waitingToggleKey;
    private enum InputField { NONE, SERVER, PASSWORD }
    private InputField focusedField = InputField.NONE;
    private boolean showPassword;

    public MenuScreen() { super(Text.literal("Cherry Auto Sell")); }

    @Override
    protected void init() {
        // Compact window: target roughly half the screen width on common GUI scales.
        // Keep the complete menu visible and centered instead of filling the viewport.
        double fit = Math.min(width / (double) DESIGN_W, height / (double) DESIGN_H);
        double base = Math.max(0.30, Math.min(fit * 0.45, 0.48));
        scale = Math.min(base * CherryClient.config.menuScalePercent / 100.0, fit * 0.98);
        offsetX = (width - DESIGN_W * scale) / 2.0;
        offsetY = (height - DESIGN_H * scale) / 2.0;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xB9000000);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((float) offsetX, (float) offsetY);
        ctx.getMatrices().scale((float) scale, (float) scale);
        // Main window and sidebar
        fill(ctx, 0, 0, DESIGN_W, DESIGN_H, BG);
        fill(ctx, 0, 0, SIDEBAR, DESIGN_H, 0xFF0D0F13);
        fill(ctx, SIDEBAR - 1, 0, SIDEBAR, DESIGN_H, 0xFF292C34);
        // subtle purple ambient edge
        fill(ctx, 0, 0, DESIGN_W, 2, 0xFF17141E);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        hits.clear();
        sliders.clear();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((float) offsetX, (float) offsetY);
        ctx.getMatrices().scale((float) scale, (float) scale);

        drawBrand(ctx);
        drawSidebar(ctx);
        drawHeader(ctx);
        if (page == Page.VENDAS) drawAutoSell(ctx);
        else if (page == Page.RADAR) drawRadar(ctx);
        else drawOtherPage(ctx);
        drawClose(ctx);
        super.render(ctx, (int) ((mouseX - offsetX) / scale), (int) ((mouseY - offsetY) / scale), delta);
        ctx.getMatrices().popMatrix();
    }

    private void drawBrand(DrawContext ctx) {
        drawCherry(ctx, 15, 24);
        text(ctx, "AutoSELL", 60, 27, TEXT, true);
        text(ctx, "Semianarquia", 60, 51, MUTED, false);
    }

    private void drawSidebar(DrawContext ctx) {
        int y = 104;
        for (Page p : Page.values()) {
            boolean selected = p == page;
            if (selected) {
                round(ctx, 9, y, 172, 45, 0xFF211A30);
                round(ctx, 9, y + 12, 4, 21, PURPLE);
            }
            text(ctx, p.label, 31, y + 14, selected ? PURPLE : TEXT, true);
            hits.add(new Hit(8, y, 174, 46, () -> { page = p; waitingToggleKey = false; }));
            y += 52;
        }

        round(ctx, 9, 482, 172, 73, PANEL);
        dot(ctx, 24, 507, CherryClient.SELLER.enabled ? 0xFF6DD69A : 0xFF9297A4);
        text(ctx, CherryClient.SELLER.enabled ? "Ligado" : "Desligado", 43, 499, TEXT, true);
        text(ctx, "F10 fecha", 24, 529, MUTED, false);
    }

    private void drawHeader(DrawContext ctx) {
        String title = switch (page) {
            case VENDAS -> "Auto Sell";
            case RADAR -> "Radar";
            case CONEXAO -> "Conexão";
            case HUD -> "HUD";
            case APARENCIA -> "Aparência";
        };
        text(ctx, title, 228, 27, TEXT, true);
        text(ctx, page == Page.VENDAS ? "Controle da venda automática" : "Configurações " + page.label.toLowerCase(), 228, 64, MUTED, false);
    }

    private void drawAutoSell(DrawContext ctx) {
        Config c = CherryClient.config;
        boolean enabled = CherryClient.SELLER.enabled;

        round(ctx, 228, 95, 557, 91, PANEL);
        text(ctx, enabled ? "Venda ligada" : "Venda desligada", 250, 117, TEXT, true);
        text(ctx, (enabled ? "Vendendo" : "Parado") + "  •  " + c.totalSales + " vendas", 250, 147, MUTED, false);
        round(ctx, 630, 117, 132, 47, PURPLE);
        centered(ctx, enabled ? "Desligar" : "Ligar", 696, 132, 0xFF17131F, true);
        hits.add(new Hit(630, 117, 132, 47, () -> {
            CherryClient.SELLER.enabled = !CherryClient.SELLER.enabled;
            c.save();
        }));

        round(ctx, 228, 199, 557, 272, PANEL);
        drawDelay(ctx, 250, 216, "Delay de Comando", "Espera antes de usar o comando",
                c.openDelayMs, v -> { c.openDelayMs = v; c.save(); });
        separator(ctx, 289);
        drawDelay(ctx, 250, 306, "Delay de Venda", "Espera antes de clicar no girassol",
                c.confirmDelayMs, v -> { c.confirmDelayMs = v; c.save(); });
        separator(ctx, 379);
        drawDelay(ctx, 250, 396, "Delay de Pós Venda", "Espera depois de vender, antes de repetir",
                c.delayMs, v -> { c.delayMs = v; c.save(); });

        round(ctx, 228, 485, 557, 62, PANEL);
        text(ctx, "Tecla de ligar / desligar", 250, 509, TEXT, true);
        round(ctx, 708, 496, 54, 39, 0xFF252831);
        centered(ctx, waitingToggleKey ? "..." : CherryClient.toggleKey.getBoundKeyLocalizedText().getString(),
                735, 508, TEXT, false);
        hits.add(new Hit(708, 496, 54, 39, () -> waitingToggleKey = true));
    }

    private void drawDelay(DrawContext ctx, int x, int y, String title, String description, int value, IntConsumer setter) {
        text(ctx, title, x, y, TEXT, true);
        text(ctx, description, x, y + 24, MUTED, false);
        String valueText = value + " ms";
        textRight(ctx, valueText, 762, y, PURPLE, true);
        drawSlider(ctx, x, y + 47, 512, value, 0, 5000, 10, setter);
    }

    private void drawSlider(DrawContext ctx, int x, int y, int w, int value, int min, int max, int step, IntConsumer setter) {
        int clamped = Math.max(min, Math.min(max, value));
        int knobX = x + (int) Math.round((clamped - min) * (double) w / (max - min));
        // Minimal Cherry slider: thin track and a compact round thumb.
        round(ctx, x, y + 1, w, 4, TRACK);
        round(ctx, x, y + 1, Math.max(1, knobX - x), 4, 0xFF8057D5);

        // Small circular thumb with a light rim and purple center.
        drawCircle(ctx, knobX, y + 3, 7, 0xFFE9DFFF);
        drawCircle(ctx, knobX, y + 3, 5, PURPLE);
        drawCircle(ctx, knobX, y + 3, 2, 0xFFFFFFFF);
        sliders.add(new Slider(x, y - 12, w, min, max, step, setter));
    }

    private void drawRadar(DrawContext ctx) {
        Config c = CherryClient.config;
        int sellable = 0;
        int protectedItems = 0;
        int selected = c.sell.size();
        if (client != null && client.player != null) {
            for (net.minecraft.item.ItemStack stack : client.player.getInventory().getMainStacks()) {
                if (stack.isEmpty()) continue;
                String id = net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).toString();
                if (c.protect.contains(id)) protectedItems += stack.getCount();
                else if (Seller.canSell(stack)) sellable += stack.getCount();
            }
        }
        round(ctx, 228, 95, 557, 130, PANEL);
        text(ctx, "Radar do inventário", 250, 119, TEXT, true);
        text(ctx, "Resumo dos itens encontrados na sua mochila", 250, 145, MUTED, false);
        separator(ctx, 166);
        text(ctx, "Itens para vender", 250, 184, MUTED, false);
        textRight(ctx, String.valueOf(sellable), 762, 181, PURPLE, true);

        round(ctx, 228, 239, 270, 105, PANEL);
        text(ctx, "Itens protegidos", 250, 261, TEXT, true);
        text(ctx, "Quantidade no inventário", 250, 286, MUTED, false);
        text(ctx, String.valueOf(protectedItems), 250, 315, PURPLE, true);

        round(ctx, 515, 239, 270, 105, PANEL);
        text(ctx, "Itens selecionados", 537, 261, TEXT, true);
        text(ctx, "Na lista de venda", 537, 286, MUTED, false);
        text(ctx, String.valueOf(selected), 537, 315, PURPLE, true);

        round(ctx, 228, 358, 557, 82, PANEL);
        dot(ctx, 250, 382, CherryClient.SELLER.enabled ? 0xFF6DD69A : 0xFF9297A4);
        text(ctx, CherryClient.SELLER.enabled ? "Monitoramento ativo" : "Monitoramento em espera", 270, 376, TEXT, true);
        text(ctx, "O radar atualiza automaticamente enquanto o menu estiver aberto.", 250, 407, MUTED, false);
    }

    private void drawOtherPage(DrawContext ctx) {
        Config c = CherryClient.config;
        if (page == Page.CONEXAO) {
            drawConnectionPage(ctx, c);
            return;
        }

        round(ctx, 228, 95, 557, 130, PANEL);
        String title = page == Page.HUD ? "HUD do Cherry" : "Personalização";
        String description = page == Page.HUD
                ? "Escolha como o indicador aparece durante o jogo."
                : "Ajuste os detalhes visuais do menu Cherry.";
        text(ctx, title, 250, 119, TEXT, true);
        text(ctx, description, 250, 151, MUTED, false);

        if (page == Page.HUD) {
            text(ctx, "Exibir HUD", 250, 190, TEXT, true);
            drawSwitch(ctx, 708, 183, c.hud, () -> { c.hud = !c.hud; c.save(); });
            round(ctx, 228, 239, 557, 100, PANEL);
            text(ctx, "Tamanho do HUD", 250, 261, TEXT, true);
            text(ctx, "Arraste para aumentar ou diminuir", 250, 285, MUTED, false);
            textRight(ctx, c.hudScalePercent + "%", 762, 261, PURPLE, true);
            drawSlider(ctx, 250, 312, 512, c.hudScalePercent, 70, 160, 5, v -> { c.hudScalePercent = v; c.save(); });
            round(ctx, 228, 353, 557, 80, PANEL);
            text(ctx, "Tamanho do menu", 250, 375, TEXT, true);
            text(ctx, c.menuScalePercent + "%", 250, 403, PURPLE, true);
            sizeButton(ctx, 618, "-", -20);
            sizeButton(ctx, 698, "+", 20);
        } else {
            text(ctx, "Decoração Cherry", 250, 190, TEXT, true);
            drawSwitch(ctx, 708, 183, c.flowers, () -> {
                c.flowers = !c.flowers;
                c.petals = c.flowers;
                c.save();
            });
            round(ctx, 228, 239, 557, 100, PANEL);
            text(ctx, "Efeito visual", 250, 261, TEXT, true);
            text(ctx, "Ative ou desative os detalhes decorativos.", 250, 285, MUTED, false);
        }
    }

    private void drawConnectionPage(DrawContext ctx, Config c) {
        round(ctx, 228, 95, 557, 112, PANEL);
        text(ctx, "Reconexão automática", 250, 117, TEXT, true);
        text(ctx, "Tenta entrar novamente quando você cair do servidor.", 250, 143, MUTED, false);
        text(ctx, c.autoReconnect ? "ATIVADA" : "DESATIVADA", 250, 178,
                c.autoReconnect ? 0xFF6DD69A : MUTED, true);
        drawSwitch(ctx, 708, 126, c.autoReconnect, () -> {
            c.autoReconnect = !c.autoReconnect;
            c.save();
        });

        round(ctx, 228, 219, 557, 104, PANEL);
        text(ctx, "IP do servidor", 250, 239, TEXT, true);
        text(ctx, "Endereço usado para reconectar", 250, 260, MUTED, false);
        drawInput(ctx, 250, 278, 512, c.serverAddress, InputField.SERVER, false);

        round(ctx, 228, 335, 557, 104, PANEL);
        text(ctx, "Senha do /login", 250, 355, TEXT, true);
        text(ctx, "Enviada após entrar novamente no servidor", 250, 376, MUTED, false);
        drawInput(ctx, 250, 394, 512, c.loginPassword, InputField.PASSWORD, true);

        round(ctx, 228, 451, 557, 96, PANEL);
        text(ctx, "Tempo para reconectar", 250, 469, TEXT, true);
        text(ctx, "Aguarda antes de tentar entrar novamente", 250, 491, MUTED, false);
        textRight(ctx, c.reconnectDelayMinutes + " min", 762, 469, PURPLE, true);
        drawSlider(ctx, 250, 526, 512, c.reconnectDelayMinutes, 1, 30, 1, v -> {
            c.reconnectDelayMinutes = v;
            c.save();
        });
        text(ctx, "Após o login, retoma a venda se ela estava ligada", 250, 510, MUTED, false);
    }

    private void drawInput(DrawContext ctx, int x, int y, int w, String value, InputField field, boolean secret) {
        boolean focused = focusedField == field;
        round(ctx, x, y, w, 27, focused ? 0xFF292433 : 0xFF252831);
        String shown = value == null ? "" : value;
        if (secret && !showPassword) shown = "•".repeat(Math.min(32, shown.length()));
        if (shown.isEmpty()) shown = field == InputField.SERVER ? "exemplo: jogar.servidor.com" : "senha do /login";
        if (!secret && shown.length() > 72) shown = "…" + shown.substring(shown.length() - 71);
        text(ctx, shown, x + 12, y + 8, value == null || value.isEmpty() ? MUTED : TEXT, false);
        if (focused) fill(ctx, x + 10, y + 25, x + w - 10, y + 26, PURPLE);
        hits.add(new Hit(x, y, w, 27, () -> focusedField = field));
        if (secret) {
            round(ctx, x + w - 34, y + 2, 30, 23, 0xFF343844);
            centered(ctx, showPassword ? "◉" : "◎", x + w - 19, y + 8, MUTED, false);
            hits.add(new Hit(x + w - 36, y, 36, 27, () -> showPassword = !showPassword));
        }
    }

    private void sizeButton(DrawContext ctx, int x, String label, int change) {
        round(ctx, x, 370, 64, 46, PURPLE);
        centered(ctx, label, x + 32, 389, TEXT, true);
        hits.add(new Hit(x, 370, 64, 46, () -> {
            Config c = CherryClient.config;
            c.menuScalePercent = Math.max(80, Math.min(220, c.menuScalePercent + change));
            c.save();
            clearAndInit();
        }));
    }

    private void drawSwitch(DrawContext ctx, int x, int y, boolean on, Runnable action) {
        round(ctx, x, y, 54, 27, on ? PURPLE : 0xFF343741);
        round(ctx, on ? x + 29 : x + 3, y + 3, 21, 21, 0xFFF7F4FA);
        hits.add(new Hit(x, y, 54, 27, action));
    }

    private void drawClose(DrawContext ctx) {
        text(ctx, "×", 758, 34, MUTED, false);
        hits.add(new Hit(747, 16, 38, 38, this::close));
    }

    private void drawCherry(DrawContext ctx, int x, int y) {
        // Small pixel-art cherry mark matching the Cherry identity.
        int[][] pixels = {
            {0,0,0,0,0,0,2,2,0,0,0}, {0,0,0,0,0,2,1,2,0,0,0},
            {0,0,0,0,0,2,0,1,2,0,0}, {0,0,0,0,2,0,0,0,1,2,0},
            {0,0,0,2,0,0,0,0,0,1,2}, {0,2,2,2,2,0,0,0,0,0,0},
            {2,3,3,3,3,2,0,2,2,2,2}, {2,3,4,3,3,3,2,3,3,3,2},
            {2,3,3,3,3,3,2,3,4,3,2}, {0,2,3,3,3,2,0,2,3,3,2},
            {0,0,2,2,2,0,0,0,2,2,0}
        };
        for (int r = 0; r < pixels.length; r++) for (int col = 0; col < pixels[r].length; col++) {
            int color = switch (pixels[r][col]) {
                case 1 -> 0xFF36C96C;
                case 2 -> 0xFF15964C;
                case 3 -> 0xFFE936A9;
                case 4 -> 0xFFFF91D4;
                default -> 0;
            };
            if (color != 0) fill(ctx, x + col * 3, y + r * 3, x + col * 3 + 3, y + r * 3 + 3, color);
        }
    }

    private void separator(DrawContext ctx, int y) { fill(ctx, 250, y, 762, y + 1, 0xFF30323A); }
    private void dot(DrawContext ctx, int x, int y, int color) { round(ctx, x, y, 11, 11, color); }

    // Rasterized circle using horizontal spans; avoids the diamond-shaped thumb
    // produced by stretching the rounded-rectangle helper into a square.
    private void drawCircle(DrawContext ctx, int centerX, int centerY, int radius, int color) {
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.floor(Math.sqrt(r2 - dy * dy));
            fill(ctx, centerX - dx, centerY + dy, centerX + dx + 1, centerY + dy + 1, color);
        }
    }

    private void round(DrawContext ctx, int x, int y, int w, int h, int color) {
        int radius = Math.min(9, Math.min(w / 2, h / 2));
        fill(ctx, x + radius, y, x + w - radius, y + h, color);
        fill(ctx, x, y + radius, x + w, y + h - radius, color);
        for (int i = 0; i < radius; i++) {
            int inset = radius - i;
            fill(ctx, x + inset, y + i, x + w - inset, y + i + 1, color);
            fill(ctx, x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    private void fill(DrawContext ctx, int x1, int y1, int x2, int y2, int color) { ctx.fill(x1, y1, x2, y2, color); }
    private void text(DrawContext ctx, String s, int x, int y, int color, boolean bold) {
        ctx.drawTextWithShadow(textRenderer, (bold ? "§l" : "") + s, x, y, color);
    }
    private void centered(DrawContext ctx, String s, int x, int y, int color, boolean bold) {
        String value = (bold ? "§l" : "") + s;
        ctx.drawTextWithShadow(textRenderer, value, x - textRenderer.getWidth(value) / 2, y, color);
    }
    private void textRight(DrawContext ctx, String s, int right, int y, int color, boolean bold) {
        String value = (bold ? "§l" : "") + s;
        ctx.drawTextWithShadow(textRenderer, value, right - textRenderer.getWidth(value), y, color);
    }

    private double designX(double screenX) { return (screenX - offsetX) / scale; }
    private double designY(double screenY) { return (screenY - offsetY) / scale; }

    private void drag(Slider slider, double mouseX) {
        double part = Math.max(0, Math.min(1, (designX(mouseX) - slider.x) / slider.w));
        int steps = (int) Math.round(part * (slider.max - slider.min) / slider.step);
        slider.setter.accept(Math.max(slider.min, Math.min(slider.max, slider.min + steps * slider.step)));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            double mx = designX(click.x()), my = designY(click.y());
            for (Slider s : sliders) {
                if (mx >= s.x - 5 && mx <= s.x + s.w + 5 && my >= s.y && my <= s.y + 24) {
                    dragging = s;
                    drag(s, click.x());
                    return true;
                }
            }
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (mx >= h.x && mx <= h.x + h.w && my >= h.y && my <= h.y + h.h) {
                    h.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging != null) { drag(dragging, click.x()); return true; }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (focusedField != InputField.NONE) {
            Config c = CherryClient.config;
            String current = focusedField == InputField.SERVER ? c.serverAddress : c.loginPassword;
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                focusedField = InputField.NONE;
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
                focusedField = InputField.NONE;
                return true;
            }
            if ((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 && input.key() == GLFW.GLFW_KEY_A) {
                current = "";
                if (focusedField == InputField.SERVER) c.serverAddress = current;
                else c.loginPassword = current;
                c.save();
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !current.isEmpty()) {
                current = current.substring(0, current.length() - 1);
                if (focusedField == InputField.SERVER) c.serverAddress = current;
                else c.loginPassword = current;
                c.save();
                return true;
            }
            return true;
        }
        if (waitingToggleKey) {
            if (input.key() != GLFW.GLFW_KEY_ESCAPE) {
                CherryClient.toggleKey.setBoundKey(InputUtil.fromKeyCode(input));
                net.minecraft.client.option.KeyBinding.updateKeysByCode();
                client.options.write();
            }
            waitingToggleKey = false;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_F10 || input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        String typed = input.asString();
        if (focusedField != InputField.NONE && input.isValidChar() && !typed.isEmpty()) {
            Config c = CherryClient.config;
            if (focusedField == InputField.SERVER && c.serverAddress.length() + typed.length() <= 128) {
                c.serverAddress += typed;
            } else if (focusedField == InputField.PASSWORD && c.loginPassword.length() + typed.length() <= 128) {
                c.loginPassword += typed;
            }
            c.save();
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        CherryClient.config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() { return false; }
}
