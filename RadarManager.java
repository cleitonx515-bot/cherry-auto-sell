package com.cherry.autosell;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Watches the in-game player list and disconnects once when a monitored player appears. */
public final class RadarManager {
    private static boolean triggeredForCurrentPresence;

    private RadarManager() {}

    public static void tick(MinecraftClient client) {
        Config config = CherryClient.config;
        if (!config.radarEnabled || config.monitoredPlayers == null || config.monitoredPlayers.isEmpty()) {
            triggeredForCurrentPresence = false;
            return;
        }
        if (client.player == null || client.getNetworkHandler() == null) return;

        Set<String> watched = config.monitoredPlayers.stream()
                .filter(name -> name != null && !name.isBlank())
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        String found = client.getNetworkHandler().getPlayerList().stream()
                .map(entry -> entry.getProfile().name())
                .filter(name -> name != null && watched.contains(name.toLowerCase(Locale.ROOT)))
                .findFirst().orElse(null);

        if (found == null) {
            triggeredForCurrentPresence = false;
            return;
        }
        if (triggeredForCurrentPresence) return;

        triggeredForCurrentPresence = true;
        client.player.sendMessage(Text.literal("§d[Cherry Radar] §fJogador monitorado detectado: §e" + found + "§f. Desconectando para proteger a farm."), false);
        ReconnectManager.prepareRadarReconnect();
        client.getNetworkHandler().getConnection().disconnect(
                Text.literal("Cherry Radar: jogador monitorado detectado (" + found + ")"));
    }
}
