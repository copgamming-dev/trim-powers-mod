package com.trimpowers;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;

public class HostTrimMenu extends ChestMenu {

    private final ServerPlayer owner;
    private final int rows;

    public HostTrimMenu(int syncId, Inventory playerInv, Container container, ServerPlayer owner) {
        super(menuTypeForSize(container.getContainerSize()), syncId, playerInv, container, container.getContainerSize() / 9);
        this.owner = owner;
        this.rows = container.getContainerSize() / 9;
    }

    private static MenuType<ChestMenu> menuTypeForSize(int size) {
        return switch (size / 9) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
    }

    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        if (slot < 0 || slot >= this.getContainer().getContainerSize()) {
            super.clicked(slot, button, clickType, player);
            return;
        }

        ItemStack clicked = this.getContainer().getItem(slot);
        if (clicked.isEmpty()) return;

        if (clicked.is(Items.BARRIER)) {
            // Remove disguise
            HostTrimAbility.removeDisguise(owner);
            owner.closeContainer();
            return;
        }

        if (clicked.is(Items.PLAYER_HEAD)) {
            // Get target name from custom model data strings
            var cmd = clicked.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
            if (cmd != null && !cmd.strings().isEmpty()) {
                String targetName = cmd.strings().get(0);
                HostTrimAbility.applyDisguise(owner, targetName);
                owner.closeContainer();
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY; // prevent taking items from menu
    }
}
