package com.cherry.autosell;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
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
    private enum State { PARADO, ESPERANDO, MOVENDO }
    public boolean enabled = false; // sempre começa desligado
    private State state = State.PARADO;
    private long lastEnd = 0;
    private int ticks = 0;
    private int moved = 0;
    private int syncId = -1;

    public static boolean canSell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Config c = CherryClient.config;
        String id = Registries.ITEM.getId(stack.getItem()).toString();
        if (!c.sell.contains(id) || c.protect.contains(id)) return false;
        return !c.keepSpecial || (!stack.hasEnchantments() && stack.get(DataComponentTypes.CUSTOM_NAME) == null);
    }

    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            enabled = false;
            state = State.PARADO;
            return;
        }
        Config c = CherryClient.config;
        if (!enabled) {
            if (state == State.MOVENDO) finish(client, true);
            state = State.PARADO;
            return;
        }
        ticks++;
        switch (state) {
            case PARADO -> {
                if (client.currentScreen != null) return;
                if (System.currentTimeMillis() - lastEnd < Math.max(500, c.delayMs)) return;
                boolean has = client.player.getInventory().getMainStacks().stream().anyMatch(Seller::canSell);
                boolean full = client.player.getInventory().getEmptySlot() == -1;
                if (!has || (c.mode == Config.Mode.CHEIO && !full)) return;
                client.player.networkHandler.sendChatCommand(c.command);
                state = State.ESPERANDO;
                ticks = 0;
            }
            case ESPERANDO -> {
                if (client.currentScreen instanceof GenericContainerScreen screen
                        && screen.getTitle().getString().toLowerCase(Locale.ROOT).contains(c.guiTitle.toLowerCase(Locale.ROOT))) {
                    syncId = screen.getScreenHandler().syncId;
                    state = State.MOVENDO;
                    ticks = 0;
                    moved = 0;
                } else if (ticks > 100) {
                    enabled = false;
                    state = State.PARADO;
                    client.player.sendMessage(Text.literal("§d[Cherry] §fO menu de venda não abriu. Venda desligada."), false);
                }
            }
            case MOVENDO -> {
                if (!(client.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) || handler.syncId != syncId) {
                    finish(client, false);
                    return;
                }
                if (ticks < 5 || ticks % 2 != 0) return;
                int size = handler.getInventory().size();
                boolean space = false;
                for (int i = 0; i < size; i++) if (!handler.getSlot(i).hasStack()) space = true;
                if (space) {
                    for (int i = size; i < handler.slots.size(); i++) {
                        Slot slot = handler.getSlot(i);
                        if (canSell(slot.getStack())) {
                            moved += slot.getStack().getCount();
                            client.interactionManager.clickSlot(syncId, slot.id, 0, SlotActionType.QUICK_MOVE, client.player);
                            return;
                        }
                    }
                }
                finish(client, true);
            }
        }
    }

    private void finish(MinecraftClient client, boolean close) {
        if (close && client.player.currentScreenHandler.syncId == syncId) client.player.closeHandledScreen();
        if (moved > 0) {
            Config c = CherryClient.config;
            c.history.add(0, LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss")) + " - " + moved + " itens enviados");
            while (c.history.size() > 50) c.history.remove(c.history.size() - 1);
            c.save();
        }
        moved = 0;
        lastEnd = System.currentTimeMillis();
        state = State.PARADO;
    }
}
