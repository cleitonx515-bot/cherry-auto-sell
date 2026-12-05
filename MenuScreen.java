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
    private enum InputField { NONE, SERVER, PASSWORD, PLAYER }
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
        String subtitle = switch (page) {
            case VENDAS -> "Controle da venda automática";
            case RADAR -> "Desconecta se alguém da lista estiver online";
            case CONEXAO -> "Servidor e login para reconectar sozinho";
            case HUD -> "Configurações do HUD";
            case APARENCIA -> "Configurações de aparência";
        };
        text(ctx, subtitle, 228, 64, MUTED, false);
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
        boolean enabled = c.radarEnabled;

        // Status card, matching the supplied Radar reference.
        round(ctx, 228, 95, 557, 90, PANEL);
        text(ctx, enabled ? "Radar ligado" : "Radar desligado", 250, 116, TEXT, true);
        String status = enabled
                ? (c.monitoredPlayers.isEmpty() ? "Ligado: adicione jogadores para monitorar" : "Monitorando " + c.monitoredPlayers.size() + " jogador(es)")
                : "Desligado: ninguém é monitorado";
        text(ctx, status, 250, 145, MUTED, false);
        round(ctx, 635, 116, 127, 46, PURPLE);
        centered(ctx, enabled ? "Desligar" : "Ligar", 698, 131, 0xFF17131F, true);
        hits.add(new Hit(635, 116, 127, 46, () -> {
            c.radarEnabled = !c.radarEnabled;
            c.save();
        }));

        // Player nickname entry.
        round(ctx, 228, 199, 557, 65, PANEL);
        drawInput(ctx, 250, 213, 365, radarNickDraft, InputField.PLAYER, false);
        round(ctx, 625, 213, 137, 38, PURPLE);
        centered(ctx, "Adicionar", 693, 225, 0xFF17131F, true);
        hits.add(new Hit(625, 213, 137, 38, this::addRadarPlayer));

        // Monitored players list.
        round(ctx, 228, 276, 557, 271, PANEL);
        text(ctx, "Jogadores monitorados", 250, 294, TEXT, true);
        textRight(ctx, c.monitoredPlayers.size() + "/10", 762, 294, MUTED, false);
        if (c.monitoredPlayers.isEmpty()) {
            centered(ctx, "Digite um nick acima e clique em Adicionar", 506, 407, MUTED, false);
        } else {
            int y = 323;
            for (String playerName : List.copyOf(c.monitoredPlayers)) {
                round(ctx, 250, y, 512, 29, 0xFF22252D);
                text(ctx, playerName, 264, y + 8, TEXT, false);
                text(ctx, "×", 738, y + 5, MUTED, false);
                hits.add(new Hit(720, y, 42, 29, () -> {
                    c.monitoredPlayers.removeIf(n -> n.equalsIgnoreCase(playerName));
                    c.save();
                }));
                y += 34;
                if (y > 525) break;
            }
        }
    }

    private String radarNickDraft = "";

    private void addRadarPlayer() {
        Config c = CherryClient.config;
        String name = radarNickDraft == null ? "" : radarNickDraft.trim();
        if (name.isEmpty() || c.monitoredPlayers.size() >= 10) return;
        if (name.length() > 16) name = name.substring(0, 16);
        final String candidate = name;
        if (c.monitoredPlayers.stream().noneMatch(n -> n.equalsIgnoreCase(candidate))) {
            c.monitoredPlayers.add(candidate);
            c.save();
        }
        radarNickDraft = "";
        focusedField = InputField.NONE;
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
        // IP card.
        round(ctx, 228, 95, 557, 126, PANEL);
        text(ctx, "IP do servidor", 250, 114, TEXT, true);
        text(ctx, "Reconecta sozinho se cair com a venda ligada", 250, 137, MUTED, false);
        drawInput(ctx, 250, 158, 512, c.serverAddress, InputField.SERVER, false);

        // Login password card.
        round(ctx, 228, 231, 557, 126, PANEL);
        text(ctx, "Senha do /login", 250, 250, TEXT, true);
        text(ctx, "Enviada ao entrar no servidor", 250, 273, MUTED, false);
        drawInput(ctx, 250, 294, 466, c.loginPassword, InputField.PASSWORD, true);

        // Reconnect delay card.
        round(ctx, 228, 367, 557, 96, PANEL);
        text(ctx, "Tempo para reconectar", 250, 385, TEXT, true);
        text(ctx, "Quanto tempo fica fora quando o radar acha alguém", 250, 408, MUTED, false);
        textRight(ctx, c.reconnectDelayMinutes + " min", 762, 385, PURPLE, true);
        drawSlider(ctx, 250, 431, 512, c.reconnectDelayMinutes, 1, 30, 1, v -> {
            c.reconnectDelayMinutes = v;
            c.save();
        });

        // Post-reconnect actions card.
        round(ctx, 228, 475, 557, 72, PANEL);
        text(ctx, "Ao reconectar", 250, 493, TEXT, true);
        text(ctx, "/login, bússola e lava, radar e volta a vender", 250, 518, MUTED, false);
    }

    private void drawInput(DrawContext ctx, int x, int y, int w, String value, InputField field, boolean secret) {
        boolean focused = focusedField == field;
        int h = 38;
        round(ctx, x, y, w, h, focused ? 0xFF292D37 : 0xFF252831);
        String shown = value == null ? "" : value;
        if (secret && !showPassword) shown = "•".repeat(Math.min(32, shown.length()));
        if (shown.isEmpty()) {
            shown = switch (field) {
                case SERVER -> "vazio = último servidor";
                case PASSWORD -> "senha do /login";
                case PLAYER -> "nick do jogador";
                default -> "";
            };
        }
        if (field == InputField.SERVER && shown.length() > 72) shown = "…" + shown.substring(shown.length() - 71);
        text(ctx, shown, x + 14, y + 12, value == null || value.isEmpty() ? MUTED : TEXT, false);
        if (focused) fill(ctx, x + 10, y + h - 2, x + w - (secret ? 48 : 10), y + h - 1, PURPLE);
        hits.add(new Hit(x, y, w, h, () -> focusedField = field));
        if (secret) {
            round(ctx, x + w - 44, y + 3, 40, 32, 0xFF252831);
            centered(ctx, showPassword ? "◉" : "◎", x + w - 24, y + 12, MUTED, false);
            hits.add(new Hit(x + w - 46, y, 46, h, () -> showPassword = !showPassword));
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
            String current = switch (focusedField) { case SERVER -> c.serverAddress; case PASSWORD -> c.loginPassword; case PLAYER -> radarNickDraft; default -> ""; };
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                focusedField = InputField.NONE;
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
                if (focusedField == InputField.PLAYER) addRadarPlayer();
                else focusedField = InputField.NONE;
                return true;
            }
            if ((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 && input.key() == GLFW.GLFW_KEY_A) {
                current = "";
                if (focusedField == InputField.SERVER) c.serverAddress = current;
                else if (focusedField == InputField.PASSWORD) c.loginPassword = current;
                else radarNickDraft = current;
                if (focusedField != InputField.PLAYER) c.save();
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !current.isEmpty()) {
                current = current.substring(0, current.length() - 1);
                if (focusedField == InputField.SERVER) c.serverAddress = current;
                else if (focusedField == InputField.PASSWORD) c.loginPassword = current;
                else radarNickDraft = current;
                if (focusedField != InputField.PLAYER) c.save();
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
            } else if (focusedField == InputField.PLAYER && radarNickDraft.length() + typed.length() <= 16) {
                radarNickDraft += typed;
            }
            if (focusedField != InputField.PLAYER) c.save();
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
