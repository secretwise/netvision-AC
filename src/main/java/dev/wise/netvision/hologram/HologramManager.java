package dev.wise.netvision.hologram;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.data.Trigger;
import dev.wise.netvision.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HologramManager {
    private final NetVisionPlugin plugin;
    private final Set<UUID> viewers = new HashSet<>();
    private final Map<UUID, TextDisplay> displays = new HashMap<>();

    public HologramManager(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean toggle(Player player) {
        if (!plugin.config().hologramsEnabled()) {
            Text.msg(player, "&cГолограммы выключены в конфиге.");
            return false;
        }
        if (viewers.remove(player.getUniqueId())) {
            hideAll(player);
            Text.msg(player, "&7Debug-голограммы выключены.");
            return false;
        }
        viewers.add(player.getUniqueId());
        Text.msg(player, "&aDebug-голограммы включены.");
        return true;
    }

    public boolean viewing(UUID uuid) {
        return viewers.contains(uuid);
    }

    public void tick() {
        if (!plugin.config().hologramsEnabled() || viewers.isEmpty()) {
            removeAll();
            return;
        }
        long now = System.currentTimeMillis();
        Set<UUID> online = new HashSet<>();
        for (Player target : Bukkit.getOnlinePlayers()) {
            online.add(target.getUniqueId());
            if (!hasNearbyViewer(target)) {
                remove(target.getUniqueId());
                continue;
            }
            TextDisplay display = displays.get(target.getUniqueId());
            if (display == null || !display.isValid()) {
                display = create(target);
                displays.put(target.getUniqueId(), display);
            }
            PlayerProfile profile = plugin.profiles().get(target);
            display.text(render(target, profile, now));
            display.teleport(target.getLocation().add(0.0, plugin.config().hologramHeight(), 0.0));
            for (UUID viewerId : viewers) {
                Player viewer = Bukkit.getPlayer(viewerId);
                if (viewer == null || !viewer.isOnline()) {
                    continue;
                }
                if (viewer.getUniqueId().equals(target.getUniqueId())) {
                    viewer.hideEntity(plugin, display);
                    continue;
                }
                if (viewer.getWorld().equals(target.getWorld())
                        && viewer.getLocation().distanceSquared(target.getLocation()) <= plugin.config().hologramViewRange() * plugin.config().hologramViewRange()) {
                    viewer.showEntity(plugin, display);
                } else {
                    viewer.hideEntity(plugin, display);
                }
            }
        }
        Iterator<Map.Entry<UUID, TextDisplay>> iterator = displays.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, TextDisplay> entry = iterator.next();
            if (!online.contains(entry.getKey())) {
                if (entry.getValue().isValid()) {
                    entry.getValue().remove();
                }
                iterator.remove();
            }
        }
    }

    private boolean hasNearbyViewer(Player target) {
        for (UUID viewerId : viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer == null || !viewer.isOnline() || viewer.getUniqueId().equals(target.getUniqueId())) {
                continue;
            }
            if (viewer.getWorld().equals(target.getWorld())
                    && viewer.getLocation().distanceSquared(target.getLocation()) <= plugin.config().hologramViewRange() * plugin.config().hologramViewRange()) {
                return true;
            }
        }
        return false;
    }

    private TextDisplay create(Player target) {
        Location location = target.getLocation().add(0.0, plugin.config().hologramHeight(), 0.0);
        return target.getWorld().spawn(location, TextDisplay.class, entity -> {
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setSeeThrough(true);
            entity.setShadowed(true);
            entity.setViewRange(1.0F);
            entity.setTeleportDuration(3);
            entity.setInterpolationDuration(3);
            entity.setAlignment(TextDisplay.TextAlignment.CENTER);
            entity.setBackgroundColor(Color.fromARGB(165, 0, 0, 0));
            entity.setLineWidth(240);
            entity.setPersistent(false);
            entity.setVisibleByDefault(false);
            entity.setInvulnerable(true);
        });
    }

    private Component render(Player target, PlayerProfile profile, long now) {
        Trigger last = profile.lastTrigger();
        String lastType = last == null ? "нет" : last.type();
        String lastDetail = last == null ? "—" : last.detail();
        String color = Text.riskColor(profile.risk());
        return Text.component("&cNVP &8| &f" + target.getName()
                + "\n&7risk: " + color + Text.number(profile.risk(), 1) + "% &8| &7ML: &f"
                + Text.number(profile.mlProbability() * 100.0, 1) + "%"
                + "\n&7CPS: &f" + profile.cps(now)
                + " &8| &7rot: &f" + Text.number(profile.rotation(), 1)
                + " &8| &7hits: &f" + profile.totalHits()
                + "\n&7last: &f" + lastType + " &8(&7" + lastDetail + "&8)");
    }

    private void hideAll(Player player) {
        for (TextDisplay display : displays.values()) {
            if (display.isValid()) {
                player.hideEntity(plugin, display);
            }
        }
    }

    private void remove(UUID targetId) {
        TextDisplay display = displays.remove(targetId);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    public void removeAll() {
        for (TextDisplay display : displays.values()) {
            if (display.isValid()) {
                display.remove();
            }
        }
        displays.clear();
    }

    public void quit(Player player) {
        viewers.remove(player.getUniqueId());
        remove(player.getUniqueId());
    }

    public void shutdown() {
        removeAll();
        viewers.clear();
    }
}
