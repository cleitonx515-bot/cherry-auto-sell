package com.cherry.autosell;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class CherryClient implements ClientModInitializer {
    public static Config config;
    public static KeyBinding openKey;
    public static KeyBinding toggleKey;
    public static final Seller SELLER = new Seller();

    @Override
    public void onInitializeClient() {
        config = Config.load();
        ReconnectManager.register();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("cherryautosell", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.cherryautosell.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.cherryautosell.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_INSERT, category));
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                Identifier.of("cherryautosell", "hud"), (ctx, counter) -> Hud.render(ctx));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MenuScreen());
            }
            while (toggleKey.wasPressed()) {
                if (client.player == null) continue;
                SELLER.enabled = !SELLER.enabled;
                client.player.sendMessage(net.minecraft.text.Text.literal(
                        "§d[Cherry] §fAuto sell " + (SELLER.enabled ? "§aLIGADO" : "§cDESLIGADO")), true);
            }
            RadarManager.tick(client);
            ReconnectManager.tick(client);
            SELLER.tick(client);
        });
    }
}
