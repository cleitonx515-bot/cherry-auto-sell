package com.cherry.autosell;

import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class Seller {
    private enum State { PARADO, ESPERANDO, MOVENDO, CONFIRMANDO }
    public boolean enabled = false; // sempre começa desligado
    private State state = State.PARADO;
    private long lastEnd = 0;
    private int ticks = 0;
    private int moved = 0;
    private int stacks = 0;
    private boolean instantDone = false;
    private long readyAt = 0;
    private int syncId = -1;
    private int sessionSales = 0;
    private boolean inWorld = false;
    private long triggeredAt = 0;

    public static boolean canSell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Config c = CherryClient.config;
        String id = Registries.ITEM.getId(stack.getItem()).toString();
        boolean block = c.sellAllBlocks && stack.getItem() instanceof BlockItem b
                && !(b.getBlock() instanceof ShulkerBoxBlock);
        if (c.protect.contains(id) || !(c.sell.contains(id) || block)) return false;
        return !c.keepSpecial || (!stack.hasEnchantments() && stack.get(DataComponentTypes.CUSTOM_NAME) == null);
    }

    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            enabled = false;
            inWorld = false;
            state = State.PARADO;
            return;
        }
        Config c = CherryClient.config;
        if (!inWorld) {
            inWorld = true;
            sessionSales = 0;
            lastEnd = System.currentTimeMillis() + 5000;
            if (c.autoStart) enabled = true;
        }
        if (!enabled) {
            if (state == State.MOVENDO) { moved = 0; finish(client, true); } // desligou antes de confirmar
            if (state == State.CONFIRMANDO) finish(client, true);
            state = State.PARADO;
            return;
        }
        ticks++;
        switch (state) {
            case PARADO -> {
                if (client.currentScreen != null) { triggeredAt = 0; return; }
                long now = System.currentTimeMillis();
                if (now - lastEnd < 500) return;
                boolean has = client.player.getInventory().getMainStacks().stream().anyMatch(Seller::canSell);
                boolean full = client.player.getInventory().getEmptySlot() == -1;
                boolean time = now - lastEnd >= c.delayMs;
                boolean go = switch (c.mode) {
                    case CHEIO -> full && time;
                    case TEMPO -> time;
                    case AMBOS -> full || time;
                };
                if (!has || !go) { triggeredAt = 0; return; }
                if (triggeredAt == 0) triggeredAt = now;
                if (now - triggeredAt < c.openDelayMs) return;
                triggeredAt = 0;
                // "sell tudo": o servidor coloca tudo sozinho, entao nao pode haver item protegido junto
                if (serverFills(c) && client.player.getInventory().getMainStacks().stream().anyMatch(
                        st -> !st.isEmpty() && c.protect.contains(Registries.ITEM.getId(st.getItem()).toString()))) {
                    enabled = false;
                    client.player.sendMessage(Text.literal("§d[Cherry] §fHá item protegido no inventário. Guarde-o antes de usar sell tudo."), false);
                    return;
                }
                client.player.networkHandler.sendChatCommand(c.command);
                state = State.ESPERANDO;
                ticks = 0;
            }
            case ESPERANDO -> {
                if (client.currentScreen instanceof GenericContainerScreen screen
                        && (screen.getTitle().getString().toLowerCase(Locale.ROOT).contains(c.guiTitle.toLowerCase(Locale.ROOT))
                            || findConfirm(screen.getScreenHandler()) >= 0)) {
                    syncId = screen.getScreenHandler().syncId;
                    state = State.MOVENDO;
                    ticks = 0;
                    moved = 0;
                    stacks = 0;
                    instantDone = false;
                    readyAt = 0;
                } else if (ticks > 100) {
                    enabled = false;
                    state = State.PARADO;
                    client.player.sendMessage(Text.literal("§d[Cherry] §fO menu de venda não abriu. Venda desligada."), false);
                }
            }
            case MOVENDO -> {
                if (!(client.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) || handler.syncId != syncId) {
                    moved = 0; // menu fechou antes de confirmar
                    finish(client, false);
                    return;
                }
                int size = handler.getInventory().size();
                if (serverFills(c)) {
                    if (ticks < 5) return;
                    if (readyAt == 0) readyAt = System.currentTimeMillis();
                    if (System.currentTimeMillis() - readyAt < c.confirmDelayMs) return;
                    int button = findConfirm(handler);
                    moved = 0;
                    for (int i = 0; i < size; i++) if (i != button) moved += handler.getSlot(i).getStack().getCount();
                    if (button < 0 || moved == 0) {
                        moved = 0;
                        enabled = false;
                        finish(client, true);
                        client.player.sendMessage(Text.literal("§d[Cherry] §fNada para confirmar no menu. Venda desligada."), false);
                        return;
                    }
                    client.interactionManager.clickSlot(syncId, button, 0, SlotActionType.PICKUP, client.player);
                    state = State.CONFIRMANDO;
                    ticks = 0;
                    return;
                }
                if (ticks < 5 || ticks % Math.max(1, c.itemDelayMs / 50) != 0) return;
                boolean space = false;
                for (int i = 0; i < size; i++) if (!handler.getSlot(i).hasStack()) space = true;
                if (!instantDone && space && stacks < (c.maxStacks == 0 ? 36 : c.maxStacks)) {
                    for (int i = size; i < handler.slots.size(); i++) {
                        Slot slot = handler.getSlot(i);
                        if (canSell(slot.getStack())) {
                            moved += slot.getStack().getCount();
                            stacks++;
                            client.interactionManager.clickSlot(syncId, slot.id, 0, SlotActionType.QUICK_MOVE, client.player);
                            if (c.itemDelayMs > 0) return;
                            // modo instantaneo: continua no mesmo tick
                            if (stacks >= (c.maxStacks == 0 ? 36 : c.maxStacks)) break;
                        }
                    }
                }
                if (c.itemDelayMs == 0 && !instantDone && moved > 0) {
                    instantDone = true;
                    ticks = 0; // espera o servidor atualizar o total antes de confirmar
                    return;
                }
                if (moved == 0) {
                    finish(client, true);
                    return;
                }
                if (readyAt == 0) readyAt = System.currentTimeMillis();
                if (System.currentTimeMillis() - readyAt < c.confirmDelayMs) return;
                int confirm = findConfirm(handler);
                if (confirm < 0) {
                    moved = 0;
                    enabled = false;
                    finish(client, true);
                    client.player.sendMessage(Text.literal("§d[Cherry] §fBotão 'Confirmar venda' não encontrado. Venda desligada."), false);
                    return;
                }
                client.interactionManager.clickSlot(syncId, confirm, 0, SlotActionType.PICKUP, client.player);
                state = State.CONFIRMANDO;
                ticks = 0;
            }
            case CONFIRMANDO -> {
                if (client.player.currentScreenHandler.syncId != syncId) finish(client, false);
                else if (ticks >= 20) finish(client, true);
            }
        }
    }

    private static boolean serverFills(Config c) {
        return c.command.toLowerCase(Locale.ROOT).endsWith("tudo");
    }

    // procura o botao "Confirmar venda" dentro do menu do servidor
    private static int findConfirm(GenericContainerScreenHandler handler) {
        for (int i = 0; i < handler.getInventory().size(); i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (!stack.isEmpty() && stack.getName().getString().toLowerCase(Locale.ROOT).contains("confirmar venda")) return i;
        }
        return -1;
    }

    private void finish(MinecraftClient client, boolean close) {
        if (close && client.player.currentScreenHandler.syncId == syncId) client.player.closeHandledScreen();
        if (moved > 0) {
            Config c = CherryClient.config;
            c.history.add(0, LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss")) + " - " + moved + " itens enviados");
            while (c.history.size() > 50) c.history.remove(c.history.size() - 1);
            c.totalItems += moved;
            c.totalSales++;
            sessionSales++;
            c.save();
            if (c.notifications) client.player.sendMessage(Text.literal("§d[Cherry] §f" + moved + " itens enviados para venda."), true);
            if (c.pauseAfter > 0 && sessionSales >= c.pauseAfter) {
                enabled = false;
                sessionSales = 0;
                client.player.sendMessage(Text.literal("§d[Cherry] §fLimite de vendas atingido. Venda pausada."), false);
            }
        }
        moved = 0;
        lastEnd = System.currentTimeMillis();
        state = State.PARADO;
    }
}
