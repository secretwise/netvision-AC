package dev.wise.netvision.listener;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.PlayerProfile;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerListener implements Listener {
    private final NetVisionPlugin plugin;

    public PlayerListener(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.profiles().join(player);
        PlayerProfile profile = plugin.profiles().get(player);
        profile.banned(false);
        profile.frozen(false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("nvp.bypass")) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        PlayerProfile profile = plugin.profiles().get(player);
        double moved = from.getWorld() == to.getWorld() ? from.distance(to) : 0.0;
        profile.movement(to.getYaw(), to.getPitch(), moved, System.currentTimeMillis());

        if (profile.frozen() && (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ())) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            event.setTo(fixed);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.follow().stopForTarget(player.getUniqueId());
        plugin.holograms().quit(player);
        plugin.menu().remove(player);
        plugin.record().quit(player);
        plugin.profiles().quit(player);
    }
}
