package com.cherry.autosell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/** Handles delayed reconnects, visible countdown, server login and retry after failed attempts. */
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
    private static String status = "Aguardando reconexão";

    private ReconnectManager() {}

    /** Called immediately before RadarManager disconnects the player. */
    public static void prepareRadarReconnect() {
        radarDisconnectRequested = true;
    }

    public static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Config config = CherryClient.config;
            boolean shouldReconnect = radarDisconnectRequested || config.autoReconnect || CherryClient.SELLER.enabled;
            radarDisconnectRequested = false;
            if (!shouldReconnect) return;

            // Capture the current server before Minecraft clears the active connection.
            if (config.serverAddress != null && !config.serverAddress.isBlank()) {
                lastAddress = config.serverAddress.trim();
            } else if (client.getCurrentServerEntry() != null) {
                lastAddress = client.getCurrentServerEntry().address;
            }
            if (lastAddress.isBlank()) {
                status = "IP do servidor não configurado";
                return;
            }

            restoreSeller = CherryClient.SELLER.enabled && config.resumeSellerAfterReconnect;
            CherryClient.SELLER.enabled = false;
            reconnectPending = true;
            connecting = false;
            reconnectAt = System.currentTimeMillis() + Math.max(1, config.reconnectDelayMinutes) * 60_000L;
            loginPending = false;
            loginTicks = 0;
            status = "Aguardando reconexão";
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (!loginPending) return;
            String joinedAddress = client.getCurrentServerEntry() == null
                    ? "" : client.getCurrentServerEntry().address;
            if (lastAddress.isBlank() || joinedAddress.isBlank()) {
                loginPending = false;
                reconnectPending = false;
                restoreSeller = false;
                connecting = false;
                return;
            }
            ServerAddress expected = ServerAddress.parse(lastAddress);
            ServerAddress actual = ServerAddress.parse(joinedAddress);
            if (!expected.getAddress().equalsIgnoreCase(actual.getAddress())
                    || expected.getPort() != actual.getPort()) {
                loginPending = false; // Never send the saved password to a different server.
                reconnectPending = false;
                restoreSeller = false;
                connecting = false;
                status = "Servidor diferente; login automático cancelado";
                return;
            }
            connecting = false;
            status = "Conectado. Preparando login...";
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

        if (client.player != null && client.world != null && client.getCurrentServerEntry() != null) {
            lastAddress = client.getCurrentServerEntry().address;
        }

        // Once the server has accepted the player, wait for its login plugin before sending /login.
        if (client.player != null && client.world != null && loginPending && loginTicks > 0) {
            loginTicks--;
            if (loginTicks == 0) {
                if (config.loginPassword != null && !config.loginPassword.isBlank()) {
                    client.player.networkHandler.sendChatCommand("login " + config.loginPassword);
                }
                loginPending = false;
                reconnectPending = false;
                status = "Conectado";
                if (restoreSeller) {
                    restoreSeller = false;
                    client.execute(() -> {
                        if (client.player != null) {
                            CherryClient.SELLER.enabled = true;
                            client.player.sendMessage(Text.literal("§d[Cherry] §fConexão restaurada. Auto Sell reativado."), false);
                        }
                    });
                }
            }
            return;
        }

        if (!reconnectPending || client.player != null || client.world != null) return;

        // Keep a clear countdown screen visible while disconnected. ConnectScreen replaces it during attempts.
        if (!connecting && !(client.currentScreen instanceof ReconnectCountdownScreen)) {
            client.setScreen(new ReconnectCountdownScreen());
        }

        if (!config.autoReconnect && !config.radarEnabled && !restoreSeller && !radarDisconnectRequested) {
            reconnectPending = false;
            status = "Reconexão desativada";
            return;
        }

        // A failed attempt returns to the countdown screen. Retry after a bounded timeout.
        if (connecting && System.currentTimeMillis() - connectAttemptAt >= 45_000L) {
            connecting = false;
            loginPending = false;
            reconnectAt = System.currentTimeMillis() + 10_000L;
            status = "Não foi possível entrar. Tentando novamente...";
        }
        if (connecting) return;
        if (System.currentTimeMillis() < reconnectAt) return;

        String address = !config.serverAddress.isBlank() ? config.serverAddress.trim() : lastAddress;
        if (address.isBlank()) {
            reconnectPending = false;
            status = "IP do servidor não configurado";
            return;
        }

        try {
            ServerInfo info = new ServerInfo("Cherry Auto Sell", address, ServerInfo.ServerType.OTHER);
            connecting = true;
            connectAttemptAt = System.currentTimeMillis();
            loginPending = true;
            status = "Conectando ao servidor...";
            ConnectScreen.connect(new ReconnectCountdownScreen(), client, ServerAddress.parse(address), info, false, null);
        } catch (Exception e) {
            connecting = false;
            loginPending = false;
            reconnectAt = System.currentTimeMillis() + 10_000L;
            status = "Falha ao iniciar conexão. Tentando novamente...";
        }
    }
}
