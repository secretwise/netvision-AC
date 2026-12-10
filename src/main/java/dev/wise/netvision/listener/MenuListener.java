package dev.wise.netvision.listener;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.menu.NvpInspectHolder;
import dev.wise.netvision.menu.NvpMenuHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public final class MenuListener implements Listener {
    private final NetVisionPlugin plugin;

    public MenuListener(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof NvpMenuHolder) {
            plugin.menu().click(event);
            return;
        }
        if (event.getInventory().getHolder() instanceof NvpInspectHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof NvpMenuHolder
                || event.getInventory().getHolder() instanceof NvpInspectHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof NvpMenuHolder) {
            if (event.getPlayer() instanceof Player player) {
                plugin.menu().remove(player);
            }
        }
    }
}

