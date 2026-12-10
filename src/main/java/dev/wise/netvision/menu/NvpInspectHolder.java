package dev.wise.netvision.menu;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class NvpInspectHolder implements InventoryHolder {
    private final UUID targetId;
    private Inventory inventory;

    public NvpInspectHolder(UUID targetId) {
        this.targetId = targetId;
    }

    public UUID targetId() {
        return targetId;
    }

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
