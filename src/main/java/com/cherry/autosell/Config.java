package com.cherry.autosell;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Config {
    public enum Mode { CHEIO, TEMPO, AMBOS }

    public int delayMs = 2000;
    public Mode mode = Mode.CHEIO;
    public String command = "sell";
    public String guiTitle = "sell";
    public boolean keepSpecial = true;
    public int itemDelayMs = 100;
    public int openDelayMs = 0;
    public int confirmDelayMs = 500;
    public int maxStacks = 0; // 0 = todos
    public boolean sellAllBlocks = false;
    public boolean autoStart = false;
    public int pauseAfter = 0; // 0 = nunca
    public boolean notifications = true;
    public boolean hud = true;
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
                    c.openDelayMs = Math.max(50, Math.min(10000, c.openDelayMs));
                    c.confirmDelayMs = Math.max(50, Math.min(10000, c.confirmDelayMs));
                    c.delayMs = Math.max(50, Math.min(10000, c.delayMs));
                    return c;
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return new Config();
    }

    public void save() {
        try { Files.writeString(file(), GSON.toJson(this)); } catch (Exception e) { e.printStackTrace(); }
    }
}
