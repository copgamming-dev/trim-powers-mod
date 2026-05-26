package com.trimpowers;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Client-only keybind registration.
 * All game logic is server-side; keys just send chat commands to the server.
 */
@Environment(EnvType.CLIENT)
public class TrimKeybinds {

    private static KeyMapping tideWaveKey;
    private static KeyMapping eyeBeamKey;
    private static KeyMapping hostMenuKey;
    private static KeyMapping revolverKey;
    private static KeyMapping cannonKey;

    private static final Map<UUID, Boolean> eyeWasDown = new HashMap<>();

    public static void register() {
        tideWaveKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.trim_powers.tide_wave",    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.trim_powers"));
        eyeBeamKey  = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.trim_powers.eye_beam",     InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.trim_powers"));
        hostMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.trim_powers.host_menu",    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.trim_powers"));
        revolverKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.trim_powers.revolver_fire",InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.trim_powers"));
        cannonKey   = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.trim_powers.cannon_fire",  InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.trim_powers"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (player == null) return;

            // G — tide wave
            while (tideWaveKey.consumeClick()) {
                player.connection.sendChat("/trimpowers tide");
            }

            // H — eye beam: hold = charging, release = fire
            UUID id = player.getUUID();
            boolean eyeDown = eyeBeamKey.isDown();
            boolean wasDown = eyeWasDown.getOrDefault(id, false);
            if (eyeDown) {
                // Send charge tick every 5 client ticks to not spam
                if (player.tickCount % 5 == 0) {
                    player.connection.sendChat("/trimpowers eye_charge");
                }
            } else if (wasDown) {
                player.connection.sendChat("/trimpowers eye_release");
            }
            eyeWasDown.put(id, eyeDown);

            // J — host disguise menu
            while (hostMenuKey.consumeClick()) {
                client.setScreen(new DisguiseMenuScreen());
            }

            // R — revolver (held)
            if (revolverKey.isDown() && player.tickCount % 15 == 0) {
                player.connection.sendChat("/trimpowers revolver");
            }

            // V — cannon fire
            while (cannonKey.consumeClick()) {
                player.connection.sendChat("/trimpowers cannon");
            }
        });
    }
}
