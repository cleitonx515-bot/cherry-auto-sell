package com.cherry.autosell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

import java.util.Locale;

/**
 * Radar reconnect flow:
 * reconnect to the configured lobby, authenticate, select the Semi Anarquia
 * server from the lobby compass menu, then resume Auto Sell.
 */
public final class ReconnectManager {
    private static String lastAddress = "";
    private static boolean reconnectPending;
    private static boolean restoreSeller;
    private static boolean radarDisconnectRequested;
    private static boolean connecting;
    private static long reconnectAt;
    private static long connectAttemptAt;

    private static int loginTicks;
    private static boolean loginPending;
    private static boolean navigationPending;
    private static int compassWaitTicks;
    private static int menuWaitTicks;
    private static int farmJoinTicks;
    private static boolean compassActivated;
    private static boolean farmSelectionClicked;
    private static String status = "Aguardando reconexão";

    private ReconnectManager() {}

    public static void prepareRadarReconnect() {
        radarDisconnectRequested = true;
    }

    public static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            // A server transfer after choosing Semi Anarquia is expected. Do not
            // restart the lobby countdown or overwrite the destination flow.
            if (farmSelectionClicked) {
                connecting = false;
                status = "Aguardando entrada no Semi Anarquia...";
                return;
            }

            Config config = CherryClient.config;
            boolean shouldReconnect = radarDisconnectRequested || reconnectPending
                    || config.autoReconnect || CherryClient.SELLER.enabled;
            radarDisconnectRequested = false;
            if (!shouldReconnect) return;

            if (client.getCurrentServerEntry() != null) {
                lastAddress = client.getCurrentServerEntry().address;
            } else if (config.serverAddress != null && !config.serverAddress.isBlank()) {
                lastAddress = config.serverAddress.trim();
            }

            if (lastAddress.isBlank()) {
                status = "IP do lobby não configurado";
                return;
            }

            restoreSeller = restoreSeller
                    || (CherryClient.SELLER.enabled && config.resumeSellerAfterReconnect);
            CherryClient.SELLER.enabled = false;
            reconnectPending = true;
            connecting = false;
            reconnectAt = System.currentTimeMillis()
                    + Math.max(1, config.reconnectDelayMinutes) * 60_000L;

            loginPending = false;
            loginTicks = 0;
            navigationPending = false;
            compassActivated = false;
            farmSelectionClicked = false;
            compassWaitTicks = 0;
            menuWaitTicks = 0;
            farmJoinTicks = 0;
            status = "Aguardando reconexão";
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (farmSelectionClicked) {
                finishFarmEntry(client);
                return;
            }
            if (!loginPending) return;

            String joinedAddress = client.getCurrentServerEntry() == null
                    ? "" : client.getCurrentServerEntry().address;
            if (lastAddress.isBlank() || joinedAddress.isBlank()) {
                cancelSequence("Não foi possível confirmar o endereço do lobby");
                return;
            }

            ServerAddress expected = ServerAddress.parse(lastAddress);
            ServerAddress actual = ServerAddress.parse(joinedAddress);
            if (!expected.getAddress().equalsIgnoreCase(actual.getAddress())
                    || expected.getPort() != actual.getPort()) {
                cancelSequence("Servidor diferente; login automático cancelado");
                return;
            }

            connecting = false;
            status = "Lobby conectado. Preparando /login...";
            loginTicks = 40;
        });
    }

    public static int getRemainingSeconds() {
        if (!reconnectPending) return 0;
        return (int) Math.max(0, (reconnectAt - System.currentTimeMillis() + 999L) / 1000L);
    }

    public static String getStatus() { return status; }
    public static boolean isPending() { return reconnectPending; }

    public static void tick(MinecraftClient client) {
        Config config = CherryClient.config;

        if (client.player != null && client.world != null && client.getCurrentServerEntry() != null
                && !farmSelectionClicked) {
            lastAddress = client.getCurrentServerEntry().address;
        }

        // Authentication always happens in the lobby, before opening the compass.
        if (client.player != null && client.world != null && loginPending && loginTicks > 0) {
            loginTicks--;
            if (loginTicks == 0) {
                if (config.loginPassword != null && !config.loginPassword.isBlank()) {
                    client.player.networkHandler.sendChatCommand("login " + config.loginPassword);
                }
                loginPending = false;
                navigationPending = true;
                compassWaitTicks = 30;
                status = "Login enviado. Abrindo seleção de servidor...";
            }
            return;
        }

        if (client.player != null && client.world != null && navigationPending) {
            tickLobbyNavigation(client);
            return;
        }

        if (farmSelectionClicked) {
            // Some proxy setups switch servers without a visible disconnect/join
            // event. If the menu closes and the player remains connected, allow
            // a short settling period before resuming the seller.
            if (client.player != null && client.world != null && client.currentScreen == null) {
                if (farmJoinTicks > 0) farmJoinTicks--;
                if (farmJoinTicks == 0) finishFarmEntry(client);
            }
            return;
        }

        if (!reconnectPending || client.player != null || client.world != null) return;

        if (!connecting && !(client.currentScreen instanceof ReconnectCountdownScreen)) {
            client.setScreen(new ReconnectCountdownScreen());
        }

        if (!config.autoReconnect && !config.radarEnabled && !restoreSeller && !radarDisconnectRequested) {
            reconnectPending = false;
            status = "Reconexão desativada";
            return;
        }

        if (connecting && System.currentTimeMillis() - connectAttemptAt >= 45_000L) {
            connecting = false;
            loginPending = false;
            reconnectAt = System.currentTimeMillis() + 10_000L;
            status = "Não foi possível entrar. Tentando novamente...";
        }
        if (connecting || System.currentTimeMillis() < reconnectAt) return;

        String address = !config.serverAddress.isBlank() ? config.serverAddress.trim() : lastAddress;
        if (address.isBlank()) {
            reconnectPending = false;
            status = "IP do lobby não configurado";
            return;
        }

        try {
            ServerInfo info = new ServerInfo("Cherry Lobby", address, ServerInfo.ServerType.OTHER);
            connecting = true;
            connectAttemptAt = System.currentTimeMillis();
            loginPending = true;
            status = "Conectando ao lobby...";
            ConnectScreen.connect(new ReconnectCountdownScreen(), client,
                    ServerAddress.parse(address), info, false, null);
        } catch (Exception e) {
            connecting = false;
            loginPending = false;
            reconnectAt = System.currentTimeMillis() + 10_000L;
            status = "Falha ao iniciar conexão. Tentando novamente...";
        }
    }

    private static void tickLobbyNavigation(MinecraftClient client) {
        if (compassWaitTicks > 0) {
            compassWaitTicks--;
            return;
        }

        if (!compassActivated) {
            // The compass is the fifth hotbar item (slot numbers shown to the
            // player start at 1; Minecraft's selectedSlot is zero-based).
            ItemStack compass = client.player.getInventory().getStack(4);
            if (!compass.isOf(Items.COMPASS)) {
                if (++menuWaitTicks >= 100) {
                    cancelSequence("Não encontrei a bússola no slot 5 do lobby");
                }
                return;
            }
            if (client.interactionManager == null) return;
            client.player.getInventory().selectedSlot = 4;
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            client.player.swingHand(Hand.MAIN_HAND);
            compassActivated = true;
            menuWaitTicks = 200;
            status = "Bússola aberta. Procurando Semi Anarquia...";
            return;
        }

        if (client.currentScreen instanceof HandledScreen<?> handled
                && isServerSelectionMenu(handled)) {
            ScreenHandler menu = handled.getScreenHandler();
            for (var slot : menu.slots) {
                ItemStack stack = slot.getStack();
                if (isSemiAnarchyLavaBucket(stack)) {
                    if (client.interactionManager == null) return;
                    client.interactionManager.clickSlot(menu.syncId, slot.id, 0,
                            SlotActionType.PICKUP, client.player);
                    farmSelectionClicked = true;
                    navigationPending = false;
                    farmJoinTicks = 100;
                    status = "Semi Anarquia selecionado. Entrando no servidor...";
                    return;
                }
            }
        }

        if (--menuWaitTicks <= 0) {
            cancelSequence("Não encontrei o menu ou o balde Semi Anarquia; não cliquei em outro servidor");
        }
    }

    private static boolean isServerSelectionMenu(Screen screen) {
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        return title.contains("selecionar jogo") || title.contains("selecionar servidor");
    }

    private static boolean isSemiAnarchyLavaBucket(ItemStack stack) {
        if (stack == null || !stack.isOf(Items.LAVA_BUCKET)) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT)
                .replace('-', ' ').replace('_', ' ');
        return name.contains("semi") && name.contains("anarquia");
    }

    private static void finishFarmEntry(MinecraftClient client) {
        farmSelectionClicked = false;
        navigationPending = false;
        loginPending = false;
        connecting = false;
        reconnectPending = false;
        compassActivated = false;
        menuWaitTicks = 0;
        farmJoinTicks = 0;
        status = "Semi Anarquia conectado";
        if (restoreSeller && client.player != null) {
            restoreSeller = false;
            client.execute(() -> {
                if (client.player != null) {
                    CherryClient.SELLER.enabled = true;
                    client.player.sendMessage(Text.literal(
                            "§d[Cherry] §fFarm reconectada. Auto Sell reativado."), false);
                }
            });
        }
    }

    private static void cancelSequence(String reason) {
        loginPending = false;
        navigationPending = false;
        reconnectPending = false;
        connecting = false;
        compassActivated = false;
        farmSelectionClicked = false;
        restoreSeller = false;
        status = reason;
    }
}
