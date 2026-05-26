package com.trimpowers;

import net.fabricmc.api.ClientModInitializer;

public class TrimPowersClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // All trim powers are handled server-side.
        // Only keybinds remain client-side for input detection.
        TrimKeybinds.register();
    }
}
