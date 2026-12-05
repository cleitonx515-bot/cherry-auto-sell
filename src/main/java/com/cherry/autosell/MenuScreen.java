package com.cherry.autosell;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import java.util.*;

public class MenuScreen extends Screen {
    private enum Page {
        INICIO("Auto Sell", Items.SWEET_BERRIES), VENDAS("Vendas", Items.EMERALD),
        VENDER("Itens", Items.CHEST), PROTEGIDOS("Protegidos", Items.SHIELD),
        CONFIG("Opções", Items.COMPARATOR);
        final String label; final Item icon;
        Page(String l, Item i) { label = l; icon = i; }
    }
    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private static final int W = 380, H = 230, CELL = 20, COLS = 13, ROWS = 7;
    private static final int PINK = 0xFFFF68C9, DARK = 0xF0101117, ROW = 0xFF1B1D25,
            BORDER = 0xFF30323D, WHITE = 0xFFF7F4FA, GRAY = 0xFF9B9DAA;

    private Page page = Page.INICIO;
    private final List<Hit> hits = new ArrayList<>();
    private List<Item> filtered = new ArrayList<>();
    private String query = "";
    private int scroll = 0, left, top;
    private boolean waitingKey = false;
    private record Slider(int x, int y, int w, int min, int max, int step, java.util.function.IntConsumer set) {}
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private boolean waitingToggle = false;

    public MenuScreen() { super(Text.literal("Cherry Auto Sell")); }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (page == Page.VENDER || page == Page.PROTEGIDOS) {
            TextFieldWidget search = new TextFieldWidget(textRenderer, left + 108, top + 48, 262, 16, Text.literal("Buscar"));
            search.setPlaceholder(Text.literal("Pesquisar item..."));
            search.setText(query);
            search.setChangedListener(s -> { query = s; scroll = 0; filter(); });
            addDrawableChild(search);
            setInitialFocus(search);
            filter();
        } else if (page == Page.CONFIG) {
            field(151, CherryClient.config.command, s -> CherryClient.config.command = s.replace("/", "").trim());
            field(175, CherryClient.config.guiTitle, s -> CherryClient.config.guiTitle = s.trim());
        }
    }

    private void field(int y, String value, java.util.function.Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, left + 262, top + y + 0, 106, 16, Text.empty());
        f.setText(value);
        f.setChangedListener(save);
        addDrawableChild(f);
    }

    private void filter() {
        String q = query.toLowerCase(Locale.ROOT);
        filtered = Registries.ITEM.stream().filter(i -> i != Items.AIR)
                .filter(i -> new ItemStack(i).getName().getString().toLowerCase(Locale.ROOT).contains(q)
                        || Registries.ITEM.getId(i).toString().contains(q))
                .toList();
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fillGradient(0, 0, width, height, 0xA008090D, 0xD00D0E14);
        // Soft pink ambient edge and a clean, modern charcoal surface.
        for (int i = 3; i > 0; i--) {
            int alpha = 0x18 - i * 4;
            ctx.fill(left - i, top - i, left + W + i, top + H + i, (alpha << 24) | 0xFF68C9);
        }
        box(ctx, left, top, W, H, DARK, 0xFF343640);
        ctx.fillGradient(left + 1, top + 1, left + W - 1, top + H - 1, 0xFF15161C, 0xFF101116);
        // Sidebar surface and separator, inspired by the reference layout.
        ctx.fillGradient(left + 2, top + 2, left + 101, top + H - 2, 0xFF111217, 0xFF0D0E13);
        ctx.fill(left + 101, top + 1, left + 102, top + H - 1, 0xFF292B34);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        sliders.clear();
        cherry(ctx, left + 27, top + 5);
        bigText(ctx, "§lCherry", left + 49, top + 35, 1.4f, 0xFFFF2FC8);
        bigText(ctx, "§lAuto Sell", left + 49, top + 49, 1.2f, WHITE);
        int y = top + 66;
        for (Page p : Page.values()) {
            box(ctx, left + 6, y, 88, 23, p == page ? 0xFF292039 : 0xFF15161D, p == page ? 0xFFB66BFF : 0xFF252731);
            if (p == page) ctx.fill(left + 6, y + 4, left + 9, y + 19, 0xFFB66BFF);
            ctx.drawItem(new ItemStack(p.icon), left + 12, y + 3);
            text(ctx, p.label, left + 30, y + 7, p == page ? 0xFFD2B2FF : WHITE);
            hits.add(new Hit(left + 6, y, 86, 22, () -> open(p)));
            y += 26;
        }
        text(ctx, "§l" + page.label, left + 108, top + 10, 0xFFB98AFF);
        button(ctx, left + W - 22, top + 6, 16, 16, "X", mx, my, this::close);

        switch (page) {
            case INICIO -> home(ctx, mx, my);
            case VENDER -> grid(ctx, mx, my, CherryClient.config.sell, "Clique para marcar");
            case PROTEGIDOS -> grid(ctx, mx, my, CherryClient.config.protect, "Nunca são vendidos");
            case VENDAS -> sales(ctx, mx, my);
            case CONFIG -> settings(ctx, mx, my);
        }
        super.render(ctx, mx, my, delta);
        decorate(ctx);
    }

    private void decorate(DrawContext ctx) {
        if (CherryClient.config.flowers) {
        flower(ctx, left - 8, top - 6, 3);
        flower(ctx, left + 12, top - 8, 2);
        flower(ctx, left + W - 44, top - 9, 2);
        flower(ctx, left + W - 6, top + 20, 2);
        flower(ctx, left - 9, top + H - 18, 3);
        flower(ctx, left + 10, top + H - 5, 2);
        flower(ctx, left + W - 8, top + H - 14, 3);
        flower(ctx, left - 12, top + 100, 2);
        flower(ctx, left + W + 1, top + 130, 2);
        }
        long t = System.currentTimeMillis();
        int[][] stars = {{8, 12}, {88, 8}, {86, 52}, {10, 50}, {230, -9}, {160, 236}};
        for (int i = 0; i < stars.length; i++) {
            int x = left + stars[i][0], y = top + stars[i][1];
            int color = (t / 400 + i) % 3 == 0 ? WHITE : 0xFFFF6AD8;
            ctx.fill(x, y - 2, x + 1, y + 3, color);
            ctx.fill(x - 2, y, x + 3, y + 1, color);
        }
        // petalas caindo
        for (int i = 0; i < (CherryClient.config.petals ? 14 : 0); i++) {
            int x = (int) ((i * 73 + t / 90) % Math.max(1, width));
            int y = (int) ((i * 47 + t / (35 + i % 4 * 8)) % Math.max(1, height));
            if (x > left - 6 && x < left + W + 3 && y > top - 4 && y < top + H + 2) continue;
            ctx.fill(x, y, x + 3, y + 2, 0xCCFF7AD9);
            ctx.fill(x + 1, y + 2, x + 4, y + 3, 0xCCE612B4);
        }
    }

    private void flower(DrawContext ctx, int x, int y, int size) {
        sprite(ctx, new String[]{
                "..pp.pp..", ".pllplLp.", ".plllllp.", "pplyyylpp", "pllyoyllp",
                ".plyyylp.", ".pllLlllp", ".pllpllp.", "..pp.pp.."}, x, y, size);
    }

    private void sprite(DrawContext ctx, String[] art, int x, int y, int size) {
        for (int r = 0; r < art.length; r++) {
            for (int c = 0; c < art[r].length(); c++) {
                int color = switch (art[r].charAt(c)) {
                    case 'p' -> 0xFFE0409F;
                    case 'l' -> 0xFFFF8BD5;
                    case 'L' -> 0xFFFFC2EC;
                    case 'y' -> 0xFFC2187A;
                    case 'o' -> 0xFFFFD36A;
                    case 'k' -> 0xFF3A042C;
                    case 'm' -> 0xFFE612B4;
                    case 'd' -> 0xFF9C0A78;
                    case 'w' -> 0xFFFFB8EC;
                    case 'g' -> 0xFF22D63A;
                    case 'G' -> 0xFF0E7A22;
                    default -> 0;
                };
                if (color != 0) ctx.fill(x + c * size, y + r * size, x + (c + 1) * size, y + (r + 1) * size, color);
            }
        }
    }

    private void bigText(DrawContext ctx, String s, int cx, int y, float scale, int color) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((float) cx, (float) y);
        ctx.getMatrices().scale(scale, scale);
        center(ctx, s, 0, 0, color);
        ctx.getMatrices().popMatrix();
    }

    private void home(DrawContext ctx, int mx, int my) {
        Config c = CherryClient.config;
        boolean on = CherryClient.SELLER.enabled;
        text(ctx, "Controle da venda automática", left + 108, top + 22, GRAY);

        card(ctx, 35, 36);
        text(ctx, on ? "§lVenda ligada" : "§lVenda desligada", left + 114, top + 42, WHITE);
        text(ctx, (on ? "Vendendo" : "Parado") + "  •  " + c.totalSales + " vendas", left + 114, top + 56, GRAY);
        flat(ctx, 302, 43, 64, 20, on ? "§lDesligar" : "§lLigar", () -> CherryClient.SELLER.enabled = !on);

        card(ctx, 75, 117);
        delay(ctx, 80, "Delay de Comando", "Espera antes de usar o comando", c.openDelayMs, 50, 10000, 50, v -> c.openDelayMs = v);
        ctx.fill(left + 114, top + 113, left + 364, top + 114, 0xFF2E2A34);
        delay(ctx, 118, "Delay de Venda", "Espera antes de clicar no girassol", c.confirmDelayMs, 50, 10000, 50, v -> c.confirmDelayMs = v);
        ctx.fill(left + 114, top + 151, left + 364, top + 152, 0xFF2E2A34);
        delay(ctx, 156, "Delay de Pós Venda", "Espera depois de vender, antes de repetir", c.delayMs, 50, 10000, 50, v -> c.delayMs = v);

        card(ctx, 196, 28);
        text(ctx, "§lTecla de ligar / desligar", left + 114, top + 206, WHITE);
        flat(ctx, 318, 201, 48, 18, waitingToggle ? "..." : CherryClient.toggleKey.getBoundKeyLocalizedText().getString(),
                () -> waitingToggle = true);
    }

    private void card(DrawContext ctx, int y, int h) {
        pill(ctx, left + 104, top + y, 270, h, 0xFF30323D);
        pill(ctx, left + 105, top + y + 1, 268, h - 2, 0xFF1B1D25);
    }

    private void flat(DrawContext ctx, int x, int y, int w, int h, String label, Runnable action) {
        boolean button = !label.contains("Ligar") && !label.contains("Desligar");
        pill(ctx, left + x, top + y, w, h, button ? 0xFF292B35 : 0xFFB66BFF);
        center(ctx, label, left + x + w / 2, top + y + (h - 8) / 2, WHITE);
        hits.add(new Hit(left + x, top + y, w, h, action));
    }

    private void delay(DrawContext ctx, int y, String title, String sub, int current, int min, int max, int step,
                       java.util.function.IntConsumer set) {
        text(ctx, "§l" + title, left + 114, top + y, WHITE);
        text(ctx, sub, left + 114, top + y + 11, GRAY);
        String value = "§l" + current + " ms";
        text(ctx, value, left + 364 - textRenderer.getWidth(value), top + y, 0xFFB66BFF);
        bar(ctx, left + 114, top + y + 17, 250, current, min, max, step, set);
    }

    private void bar(DrawContext ctx, int x, int y, int w, int current, int min, int max, int step,
                     java.util.function.IntConsumer set) {
        int knob = x + Math.max(0, Math.min(w, (int) ((long) (current - min) * w / (max - min))));
        ctx.fill(x, y + 7, x + w, y + 10, 0xFF34303E);
        ctx.fill(x, y + 7, knob, y + 10, 0xFFB66BFF);
        pill(ctx, knob - 5, y + 4, 10, 10, 0xFFB66BFF);
        ctx.fill(knob - 2, y + 7, knob + 2, y + 11, WHITE);
        sliders.add(new Slider(x, y - 2, w, min, max, step, set));
    }

    private void stat(DrawContext ctx, int x, String title, String value) {
        box(ctx, left + x, top + 66, 129, 32, ROW, PINK);
        center(ctx, value, left + x + 64, top + 71, WHITE);
        center(ctx, title, left + x + 64, top + 85, GRAY);
    }

    private void sales(DrawContext ctx, int mx, int my) {
        Config c = CherryClient.config;
        slider(ctx, 28, "Delay entre itens", c.itemDelayMs == 0 ? "Instant" : c.itemDelayMs + " ms",
                c.itemDelayMs, 0, 10000, 50, v -> c.itemDelayMs = v);
        slider(ctx, 52, "Delay do comando", c.openDelayMs + " ms",
                c.openDelayMs, 50, 10000, 50, v -> c.openDelayMs = v);
        number(ctx, mx, my, 76, "Pilhas por venda", c.maxStacks == 0 ? "Todas" : String.valueOf(c.maxStacks),
                () -> c.maxStacks = Math.max(0, c.maxStacks - 1), () -> c.maxStacks = Math.min(36, c.maxStacks + 1));
        slider(ctx, 100, "Delay pós-venda", c.delayMs + " ms",
                c.delayMs, 50, 10000, 50, v -> c.delayMs = v);
        line(ctx, 124, "Quando vender", null);
        button(ctx, left + 306, top + 125, 64, 20, c.mode.name(), mx, my,
                () -> c.mode = Config.Mode.values()[(c.mode.ordinal() + 1) % 3]);
        line(ctx, 148, "Vender todos os blocos", null);
        toggle(ctx, left + 320, top + 149, c.sellAllBlocks, () -> c.sellAllBlocks = !c.sellAllBlocks);
        slider(ctx, 172, "Delay da venda", c.confirmDelayMs + " ms",
                c.confirmDelayMs, 50, 10000, 50, v -> c.confirmDelayMs = v);
        number(ctx, mx, my, 196, "Pausar após vendas", c.pauseAfter == 0 ? "Nunca" : String.valueOf(c.pauseAfter),
                () -> c.pauseAfter = Math.max(0, c.pauseAfter - 5), () -> c.pauseAfter = Math.min(1000, c.pauseAfter + 5));
    }

    private void line(DrawContext ctx, int y, String title, String sub) {
        box(ctx, left + 104, top + y, 270, 22, ROW, BORDER);
        text(ctx, title, left + 110, top + y + (sub == null ? 7 : 3), WHITE);
        if (sub != null) text(ctx, sub, left + 110, top + y + 13, GRAY);
    }

    private void number(DrawContext ctx, int mx, int my, int y, String title, String value, Runnable less, Runnable more) {
        line(ctx, y, title, null);
        button(ctx, left + 244, top + y + 1, 20, 20, "-", mx, my, less);
        center(ctx, value, left + 307, top + y + 7, WHITE);
        button(ctx, left + 350, top + y + 1, 20, 20, "+", mx, my, more);
    }

    private void slider(DrawContext ctx, int y, String title, String value, int current, int min, int max, int step,
                        java.util.function.IntConsumer set) {
        line(ctx, y, title, null);
        bar(ctx, left + 234, top + y + 2, 80, current, min, max, step, set);
        center(ctx, value, left + 345, top + y + 7, 0xFFFF8BD5);
    }

    private void drag(Slider s, double mx) {
        double part = Math.max(0, Math.min(1, (mx - s.x) / s.w));
        int value = s.min + (int) Math.round(part * (s.max - s.min) / s.step) * s.step;
        s.set.accept(value);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging != null) { drag(dragging, click.x()); return true; }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    private void open(Page p) {
        page = p;
        query = "";
        scroll = 0;
        waitingKey = false;
        waitingToggle = false;
        clearAndInit();
    }

    private void grid(DrawContext ctx, int mx, int my, Set<String> selected, String help) {
        text(ctx, help + " (" + selected.size() + ")", left + 108, top + 34, GRAY);
        int max = Math.max(0, (filtered.size() + COLS - 1) / COLS - ROWS);
        scroll = Math.max(0, Math.min(scroll, max));
        ItemStack hover = null;
        for (int n = 0; n < COLS * ROWS && n + scroll * COLS < filtered.size(); n++) {
            Item item = filtered.get(n + scroll * COLS);
            String id = Registries.ITEM.getId(item).toString();
            int x = left + 108 + (n % COLS) * CELL, y = top + 68 + (n / COLS) * CELL;
            boolean sel = selected.contains(id), over = in(mx, my, x, y, CELL, CELL);
            box(ctx, x, y, CELL - 1, CELL - 1, sel ? 0xFF49305A : ROW, sel || over ? PINK : BORDER);
            ItemStack stack = new ItemStack(item);
            ctx.drawItem(stack, x + 1, y + 1);
            if (over) hover = stack;
            hits.add(new Hit(x, y, CELL, CELL, () -> { if (!selected.remove(id)) selected.add(id); }));
        }
        text(ctx, "Role o mouse  " + (scroll + 1) + "/" + (max + 1), left + 108, top + 214, GRAY);
        button(ctx, left + 300, top + 211, 70, 14, "Limpar", mx, my, selected::clear);
        if (hover != null) ctx.drawTooltip(textRenderer, hover.getName(), mx, my);
    }

    private void settings(DrawContext ctx, int mx, int my) {
        Config c = CherryClient.config;
        line(ctx, 28, "Tecla para abrir", null);
        button(ctx, left + 280, top + 29, 90, 20,
                waitingKey ? "Aperte..." : CherryClient.openKey.getBoundKeyLocalizedText().getString(), mx, my, () -> waitingKey = true);
        line(ctx, 52, "Notificações", null);
        toggle(ctx, left + 320, top + 53, c.notifications, () -> c.notifications = !c.notifications);
        line(ctx, 76, "Flores e pétalas", null);
        toggle(ctx, left + 320, top + 77, c.flowers, () -> { c.flowers = !c.flowers; c.petals = c.flowers; });
        line(ctx, 100, "Ligar ao entrar", null);
        toggle(ctx, left + 320, top + 101, c.autoStart, () -> c.autoStart = !c.autoStart);
        line(ctx, 124, "Proteger encantados", null);
        toggle(ctx, left + 320, top + 125, c.keepSpecial, () -> c.keepSpecial = !c.keepSpecial);
        line(ctx, 148, "Comando (sem /)", null);
        line(ctx, 172, "Título do Sell GUI", null);
        line(ctx, 196, "HUD na tela", null);
        toggle(ctx, left + 320, top + 197, c.hud, () -> c.hud = !c.hud);
    }

    private void toggle(DrawContext ctx, int x, int y, boolean on, Runnable action) {
        pill(ctx, x, y, 50, 20, PINK);
        pill(ctx, x + 1, y + 1, 48, 18, on ? 0xFFC80E9C : 0xFF1A0816);
        pill(ctx, on ? x + 31 : x + 3, y + 3, 16, 14, on ? WHITE : 0xFF8A6A84);
        center(ctx, on ? "ON" : "OFF", on ? x + 16 : x + 34, y + 6, WHITE);
        hits.add(new Hit(x, y, 50, 20, action));
    }

    private void pill(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 4, y, x + w - 4, y + h, color);
        ctx.fill(x + 2, y + 1, x + w - 2, y + h - 1, color);
        ctx.fill(x + 1, y + 2, x + w - 1, y + h - 2, color);
        ctx.fill(x, y + 4, x + w, y + h - 4, color);
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, int mx, int my, Runnable action) {
        boolean over = in(mx, my, x, y, w, h);
        box(ctx, x, y, w, h, 0xFF393044, over ? 0xFFD9A8FF : 0xFFB66BFF);
        ctx.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, over ? 0xFFD19AFF : 0xFF9A62E8, over ? 0xFF9A62E8 : 0xFF6840A8);
        center(ctx, label, x + w / 2, y + (h - 8) / 2, WHITE);
        hits.add(new Hit(x, y, w, h, action));
    }

    private void box(DrawContext ctx, int x, int y, int w, int h, int fill, int border) {
        ctx.fill(x + 1, y, x + w - 1, y + h, border);
        ctx.fill(x, y + 1, x + w, y + h - 1, border);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private void cherry(DrawContext ctx, int x, int y) {
        sprite(ctx, new String[]{
                "...........ggg........",
                "........GggGgggg......",
                ".......GgG..GGg.......",
                "......G..G............",
                ".....G....G...........",
                "..kkkGkk..G...........",
                ".kmmmmmmk.kGkkk.......",
                "kmwwmmmmmkmmmmmmk.....",
                "kmwmmmmmkmwwmmmmmk....",
                "kmmmmmmdkmwmmmmmmk....",
                "kdmmmmddkmmmmmmmdk....",
                ".kddddddkdmmmmmddk....",
                "..kkddkk.kddddddk.....",
                "....kk....kkkkkk......"}, x, y, 2);
    }

    private void text(DrawContext ctx, String s, int x, int y, int color) { ctx.drawTextWithShadow(textRenderer, s, x, y, color); }
    private void center(DrawContext ctx, String s, int x, int y, int color) { ctx.drawCenteredTextWithShadow(textRenderer, s, x, y, color); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (Slider s : sliders) {
                if (in(click.x(), click.y(), s.x - 5, s.y + 4, s.w + 10, 14)) { dragging = s; drag(s, click.x()); return true; }
            }
            for (Hit h : List.copyOf(hits)) {
                if (in(click.x(), click.y(), h.x, h.y, h.w, h.h)) { h.action.run(); return true; }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingKey || waitingToggle) {
            if (input.key() != 256) {
                (waitingToggle ? CherryClient.toggleKey : CherryClient.openKey).setBoundKey(InputUtil.fromKeyCode(input));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            waitingKey = false;
            waitingToggle = false;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() { CherryClient.config.save(); super.close(); }

    @Override
    public boolean shouldPause() { return false; }
}
