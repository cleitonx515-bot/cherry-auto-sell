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
        INICIO("Início", Items.SWEET_BERRIES), VENDER("Para vender", Items.CHEST),
        PROTEGIDOS("Protegidos", Items.SHIELD), HISTORICO("Histórico", Items.BOOK),
        CONFIG("Configurações", Items.COMPARATOR);
        final String label; final Item icon;
        Page(String l, Item i) { label = l; icon = i; }
    }
    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private static final int W = 380, H = 230, CELL = 20, COLS = 13, ROWS = 7;
    private static final int PINK = 0xFFE612B4, DARK = 0xF0140812, ROW = 0xFF22101F,
            BORDER = 0xFF5C2452, WHITE = 0xFFFFFFFF, GRAY = 0xFFAA8CA4;

    private Page page = Page.INICIO;
    private final List<Hit> hits = new ArrayList<>();
    private List<Item> filtered = new ArrayList<>();
    private String query = "";
    private int scroll = 0, left, top;
    private boolean waitingKey = false;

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
            field(100, CherryClient.config.command, s -> CherryClient.config.command = s.replace("/", "").trim());
            field(138, CherryClient.config.guiTitle, s -> CherryClient.config.guiTitle = s.trim());
        }
    }

    private void field(int y, String value, java.util.function.Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, left + 260, top + y, 106, 16, Text.empty());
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
        ctx.fill(0, 0, width, height, 0x90000000);
        box(ctx, left, top, W, H, DARK, PINK);
        ctx.fill(left + 98, top + 6, left + 99, top + H - 6, BORDER);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        cherry(ctx, left + 36, top + 8);
        center(ctx, "§lCherry", left + 49, top + 36, PINK);
        center(ctx, "§lAuto Sell", left + 49, top + 47, WHITE);
        int y = top + 66;
        for (Page p : Page.values()) {
            box(ctx, left + 6, y, 86, 22, p == page ? 0xFF8A0E6C : ROW, p == page ? PINK : BORDER);
            ctx.drawItem(new ItemStack(p.icon), left + 9, y + 3);
            text(ctx, p.label, left + 27, y + 7, WHITE);
            hits.add(new Hit(left + 6, y, 86, 22, () -> { page = p; query = ""; scroll = 0; waitingKey = false; clearAndInit(); }));
            y += 26;
        }
        text(ctx, "§l" + page.label, left + 108, top + 10, PINK);
        button(ctx, left + W - 22, top + 6, 16, 16, "X", mx, my, this::close);

        switch (page) {
            case INICIO -> home(ctx, mx, my);
            case VENDER -> grid(ctx, mx, my, CherryClient.config.sell, "Clique para marcar");
            case PROTEGIDOS -> grid(ctx, mx, my, CherryClient.config.protect, "Nunca são vendidos");
            case HISTORICO -> history(ctx, mx, my);
            case CONFIG -> settings(ctx, mx, my);
        }
        super.render(ctx, mx, my, delta);
    }

    private void home(DrawContext ctx, int mx, int my) {
        Config c = CherryClient.config;
        boolean on = CherryClient.SELLER.enabled;
        row(ctx, 28, "Status da Venda", on ? "Venda automática ativada!" : "Venda desativada");
        button(ctx, left + 316, top + 35, 50, 20, on ? "ON" : "OFF", mx, my, () -> CherryClient.SELLER.enabled = !on);
        row(ctx, 66, "Delay da Venda", "Tempo entre vendas");
        center(ctx, c.delayMs + " ms", left + 282, top + 79, WHITE);
        button(ctx, left + 318, top + 73, 22, 20, "-", mx, my, () -> c.delayMs = Math.max(500, c.delayMs - 500));
        button(ctx, left + 344, top + 73, 22, 20, "+", mx, my, () -> c.delayMs = Math.min(600000, c.delayMs + 500));
        row(ctx, 104, "Tecla para Abrir", "Clique para trocar");
        button(ctx, left + 276, top + 111, 90, 20,
                waitingKey ? "Aperte..." : CherryClient.openKey.getBoundKeyLocalizedText().getString(), mx, my, () -> waitingKey = true);
        row(ctx, 142, "Quando vender", "Cheio, tempo ou ambos");
        button(ctx, left + 306, top + 149, 60, 20, c.mode.name(), mx, my,
                () -> c.mode = Config.Mode.values()[(c.mode.ordinal() + 1) % 3]);
        button(ctx, left + 108, top + 192, 262, 24, "Salvar", mx, my, this::close);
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
            box(ctx, x, y, CELL - 1, CELL - 1, sel ? 0xFF9C107A : ROW, sel || over ? PINK : BORDER);
            ItemStack stack = new ItemStack(item);
            ctx.drawItem(stack, x + 1, y + 1);
            if (over) hover = stack;
            hits.add(new Hit(x, y, CELL, CELL, () -> { if (!selected.remove(id)) selected.add(id); }));
        }
        text(ctx, "Role o mouse  " + (scroll + 1) + "/" + (max + 1), left + 108, top + 214, GRAY);
        button(ctx, left + 300, top + 211, 70, 14, "Limpar", mx, my, selected::clear);
        if (hover != null) ctx.drawTooltip(textRenderer, hover.getName(), mx, my);
    }

    private void history(DrawContext ctx, int mx, int my) {
        List<String> h = CherryClient.config.history;
        if (h.isEmpty()) text(ctx, "Nenhuma venda ainda.", left + 108, top + 34, GRAY);
        for (int i = 0; i < Math.min(13, h.size()); i++) text(ctx, h.get(i), left + 108, top + 32 + i * 13, WHITE);
        button(ctx, left + 300, top + 208, 70, 16, "Limpar", mx, my, h::clear);
    }

    private void settings(DrawContext ctx, int mx, int my) {
        Config c = CherryClient.config;
        row(ctx, 28, "Proteger especiais", "Encantados/renomeados");
        button(ctx, left + 316, top + 35, 50, 20, c.keepSpecial ? "ON" : "OFF", mx, my, () -> c.keepSpecial = !c.keepSpecial);
        row(ctx, 90, "Comando", "Sem a barra /");
        row(ctx, 128, "Título do menu", "Nome da GUI");
    }

    private void row(DrawContext ctx, int y, String title, String sub) {
        box(ctx, left + 104, top + y, 270, 34, ROW, BORDER);
        text(ctx, title, left + 112, top + y + 7, WHITE);
        text(ctx, sub, left + 112, top + y + 20, GRAY);
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, int mx, int my, Runnable action) {
        box(ctx, x, y, w, h, in(mx, my, x, y, w, h) ? PINK : 0xFF7A1262, PINK);
        center(ctx, label, x + w / 2, y + (h - 8) / 2, WHITE);
        hits.add(new Hit(x, y, w, h, action));
    }

    private void box(DrawContext ctx, int x, int y, int w, int h, int fill, int border) {
        ctx.fill(x + 1, y, x + w - 1, y + h, border);
        ctx.fill(x, y + 1, x + w, y + h - 1, border);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private void cherry(DrawContext ctx, int x, int y) {
        ctx.fill(x + 13, y + 2, x + 16, y + 14, 0xFF1FBF2A);
        ctx.fill(x + 7, y + 10, x + 14, y + 13, 0xFF1FBF2A);
        ctx.fill(x + 15, y, x + 23, y + 5, 0xFF2EE63A);
        box(ctx, x, y + 12, 13, 13, PINK, 0xFF6E0855);
        box(ctx, x + 14, y + 10, 13, 13, PINK, 0xFF6E0855);
        ctx.fill(x + 3, y + 15, x + 6, y + 18, 0xFFFF8FE0);
        ctx.fill(x + 17, y + 13, x + 20, y + 16, 0xFFFF8FE0);
    }

    private void text(DrawContext ctx, String s, int x, int y, int color) { ctx.drawTextWithShadow(textRenderer, s, x, y, color); }
    private void center(DrawContext ctx, String s, int x, int y, int color) { ctx.drawCenteredTextWithShadow(textRenderer, s, x, y, color); }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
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
        if (waitingKey) {
            if (input.key() != 256) {
                CherryClient.openKey.setBoundKey(InputUtil.fromKeyCode(input));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            waitingKey = false;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() { CherryClient.config.save(); super.close(); }

    @Override
    public boolean shouldPause() { return false; }
}
