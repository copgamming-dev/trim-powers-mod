package com.trimpowers;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class DisguiseMenuScreen extends Screen {

    private final List<PlayerInfo> players;
    private int scrollOffset = 0;
    private static final int ROW_HEIGHT = 24;
    private static final int VISIBLE_ROWS = 8;

    public DisguiseMenuScreen() {
        super(Component.literal("§dChoose Disguise"));
        // Get all players except self
        Minecraft mc = Minecraft.getInstance();
        players = new ArrayList<>();
        if (mc.getConnection() != null) {
            for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
                if (mc.player != null && info.getProfile().getId().equals(mc.player.getUUID())) continue;
                players.add(info);
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        int startX = width / 2 - 100;
        int startY = height / 2 - (VISIBLE_ROWS * ROW_HEIGHT) / 2;

        for (int i = 0; i < Math.min(players.size(), VISIBLE_ROWS); i++) {
            final int idx = i + scrollOffset;
            if (idx >= players.size()) break;
            PlayerInfo info = players.get(idx);
            String name = info.getProfile().getName();
            int y = startY + i * ROW_HEIGHT;

            addRenderableWidget(Button.builder(
                Component.literal("§f" + name),
                btn -> sendDisguiseRequest(name)
            ).bounds(startX, y, 200, 20).build());
        }

        // Revert button
        addRenderableWidget(Button.builder(
            Component.literal("§cRevert to Self"),
            btn -> sendDisguiseRequest("__revert__")
        ).bounds(width / 2 - 60, height / 2 + (VISIBLE_ROWS * ROW_HEIGHT) / 2 + 8, 120, 20).build());
    }

    private void sendDisguiseRequest(String targetName) {
        // Send disguise request via chat command (server handles it)
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.connection.sendChat("/trimpowers_disguise " + targetName);
        }
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, "§d§l👤 Host Trim — Choose Disguise", width / 2, height / 2 - (VISIBLE_ROWS * ROW_HEIGHT) / 2 - 20, 0xFFFFFF);
        if (players.isEmpty()) {
            graphics.drawCenteredString(font, "§7No other players online", width / 2, height / 2, 0xAAAAAA);
        }
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
