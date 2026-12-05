package com.cherry.autosell;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/** Handles optional reconnect + server /login after an unexpected disconnect. */
public final class ReconnectManager {
    private static String lastAddress = "";
    private static boolean reconnectPending;
    private static boolean restoreSeller;
    private static long reconnectAt;
    private static int loginTicks;
    private static boolean loginPending;

    private ReconnectManager() {}

    public static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Config config = CherryClient.config;
            if (!config.autoReconnect && !config.radarEnabled && !CherryClient.SELLER.enabled) return;

            // Prefer the configured address, falling back to the server used in this session.
            if (config.serverAddress != null && !config.serverAddress.isBlank()) {
                lastAddress = config.serverAddress.trim();
            } else if (client.getCurrentServerEntry() != null) {
                lastAddress = client.getCurrentServerEntry().address;
            }
            if (lastAddress.isBlank()) return;

            restoreSeller = CherryClient.SELLER.enabled && config.resumeSellerAfterReconnect;
            CherryClient.SELLER.enabled = false;
            reconnectPending = true;
            reconnectAt = System.currentTimeMillis() + config.reconnectDelayMinutes * 60_000L;
            loginPending = false;
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (!loginPending) return;
            String joinedAddress = client.getCurrentServerEntry() == null
                    ? "" : client.getCurrentServerEntry().address;
            if (lastAddress.isBlank() || joinedAddress.isBlank()) {
                loginPending = false;
                restoreSeller = false;
                return;
            }
            ServerAddress expected = ServerAddress.parse(lastAddress);
            ServerAddress actual = ServerAddress.parse(joinedAddress);
            if (!expected.getAddress().equalsIgnoreCase(actual.getAddress())
                    || expected.getPort() != actual.getPort()) {
                loginPending = false; // never send the saved password to a different server
                restoreSeller = false;
                return;
            }
            loginTicks = 40; // wait for server plugins to finish loading the player
        });
    }

    public static void tick(MinecraftClient client) {
        Config config = CherryClient.config;
        if (client.player != null && client.world != null && client.getCurrentServerEntry() != null) {
            lastAddress = client.getCurrentServerEntry().address;
        }
        if (client.player != null && client.world != null && loginPending && loginTicks > 0) {
            loginTicks--;
            if (loginTicks == 0) {
                if (config.loginPassword != null && !config.loginPassword.isBlank()) {
                    client.player.networkHandler.sendChatCommand("login " + config.loginPassword);
                }
                loginPending = false;
                if (restoreSeller) {
                    client.execute(() -> {
                        CherryClient.SELLER.enabled = true;
                        client.player.sendMessage(Text.literal("§d[Cherry] §fConexão restaurada. Auto Sell reativado."), false);
                    });
                }
            }
        }

        if (!reconnectPending || client.player != null || client.world != null) return;
        if (!config.autoReconnect && !config.radarEnabled && !restoreSeller) {
            reconnectPending = false;
            return;
        }
        if (System.currentTimeMillis() < reconnectAt) return;
        if (client.currentScreen instanceof net.minecraft.client.gui.screen.multiplayer.ConnectScreen) return;

        String address = !config.serverAddress.isBlank() ? config.serverAddress.trim() : lastAddress;
        if (address.isBlank()) {
            reconnectPending = false;
            return;
        }

        reconnectPending = false;
        loginPending = true;
        ServerInfo info = new ServerInfo("Cherry Auto Sell", address, ServerInfo.ServerType.OTHER);
        ConnectScreen.connect(new TitleScreen(), client, ServerAddress.parse(address), info, false, null);
    }
}
