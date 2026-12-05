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
    public Set<String> sell = new HashSet<>();
    public Set<String> protect = new HashSet<>();
    public List<String> history = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("cherryautosell.json"); }

    public static Config load() {
        try {
            if (Files.exists(file())) {
                Config c = GSON.fromJson(Files.readString(file()), Config.class);
                if (c != null) return c;
            }
        } catch (Exception e) { e.printStackTrace(); }
        return new Config();
    }

    public void save() {
        try { Files.writeString(file(), GSON.toJson(this)); } catch (Exception e) { e.printStackTrace(); }
    }
}
