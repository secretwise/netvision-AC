package dev.wise.netvision.menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NvpMenuHolder implements InventoryHolder {
    private Inventory inventory;
    private final Map<Integer, UUID> heads = new HashMap<>();

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public Map<Integer, UUID> heads() {
        return heads;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
