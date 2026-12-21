package com.scypter.smaintenance.paper.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class GuiHolder implements InventoryHolder {
    enum Page { MAIN, START, WHITELIST }

    static final class Button {
        final String node;
        final Consumer<Boolean> action;

        Button(String node, Consumer<Boolean> action) {
            this.node = node;
            this.action = action;
        }
    }

    final Map<Integer, Button> buttons = new HashMap<Integer, Button>();
    Page page = Page.MAIN;
    int whitelistPage;
    String time = "";
    String reason = "";
    long toggledAt;
    private Inventory inventory;

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
