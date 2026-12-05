package com.cherry.autosell;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Config {
    public enum Mode { CHEIO, TEMPO, AMBOS }

    public int delayMs = 540;
    public Mode mode = Mode.CHEIO;
    public String command = "sell";
    public String guiTitle = "sell";
    public boolean keepSpecial = true;
    public int itemDelayMs = 100;
    public int openDelayMs = 200;
    public int confirmDelayMs = 240;
    public int maxStacks = 0; // 0 = todos
    public boolean sellAllBlocks = false;
    public boolean autoStart = false;
    // Reconnection settings. The login password is stored only in the local config file.
    public boolean autoReconnect = false;
    public String serverAddress = "";
    public String loginPassword = "";
    public int reconnectDelayMinutes = 4;
    public boolean resumeSellerAfterReconnect = true;
    // Player names that trigger a safe disconnect before the farm is interrupted.
    public boolean radarEnabled = false;
    public List<String> monitoredPlayers = new ArrayList<>();
    public int pauseAfter = 0; // 0 = nunca
    public boolean notifications = true;
    public boolean hud = true;
    // HUD layout: percentages keep the position valid across different GUI resolutions.
    public int hudScalePercent = 100;
    public int menuScalePercent = 140;
    public int hudXPercent = 0;
    public int hudYPercent = 0;
    // Supported palette keys: PURPLE, GREEN, BLUE, PINK, CYAN, ORANGE, RED, GOLD.
    public String hudTheme = "PURPLE";
    public boolean flowers = true;
    public boolean petals = true;
    public long totalItems = 0;
    public long totalSales = 0;
    public Set<String> sell = new HashSet<>();
    public Set<String> protect = new HashSet<>();
    public List<String> history = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("cherryautosell.json"); }

    public static Config load() {
        try {
            if (Files.exists(file())) {
                Config c = GSON.fromJson(Files.readString(file()), Config.class);
                if (c != null) {
                    c.openDelayMs = Math.max(0, Math.min(5000, c.openDelayMs));
                    c.confirmDelayMs = Math.max(0, Math.min(5000, c.confirmDelayMs));
                    c.delayMs = clamp(c.delayMs, 0, 5000);
                    c.itemDelayMs = clamp(c.itemDelayMs, 0, 5000);
                    c.openDelayMs = clamp(c.openDelayMs, 0, 5000);
                    c.confirmDelayMs = clamp(c.confirmDelayMs, 0, 5000);
                    c.maxStacks = clamp(c.maxStacks, 0, 36);
                    c.reconnectDelayMinutes = clamp(c.reconnectDelayMinutes, 1, 30);
                    if (c.serverAddress == null) c.serverAddress = "";
                    if (c.loginPassword == null) c.loginPassword = "";
                    c.menuScalePercent = clamp(c.menuScalePercent, 80, 220);
                    c.hudScalePercent = clamp(c.hudScalePercent, 70, 160);
                    c.hudXPercent = clamp(c.hudXPercent, 0, 100);
                    c.hudYPercent = clamp(c.hudYPercent, 0, 100);
                    if (c.hudTheme == null || !Set.of("PURPLE", "GREEN", "BLUE", "PINK", "CYAN", "ORANGE", "RED", "GOLD").contains(c.hudTheme)) {
                        c.hudTheme = "PURPLE";
                    }
                    if (c.sell == null) c.sell = new HashSet<>();
                    if (c.protect == null) c.protect = new HashSet<>();
                    if (c.history == null) c.history = new ArrayList<>();
                    if (c.monitoredPlayers == null) c.monitoredPlayers = new ArrayList<>();
                    c.monitoredPlayers.removeIf(name -> name == null || name.isBlank());
                    if (c.monitoredPlayers.size() > 10) c.monitoredPlayers = new ArrayList<>(c.monitoredPlayers.subList(0, 10));
                    if (c.mode == null) c.mode = Mode.CHEIO;
                    if (c.command == null || c.command.isBlank()) c.command = "sell";
                    if (c.guiTitle == null || c.guiTitle.isBlank()) c.guiTitle = "sell";
                    return c;
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return new Config();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public void save() {
        try { Files.writeString(file(), GSON.toJson(this)); } catch (Exception e) { e.printStackTrace(); }
    }
}
