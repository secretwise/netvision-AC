package dev.wise.netvision.ban;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BanService {
    private final NetVisionPlugin plugin;
    private final Map<UUID, NvpBanAnimation> animations = new ConcurrentHashMap<>();

    public BanService(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean animating(UUID uuid) {
        return animations.containsKey(uuid);
    }

    public boolean nvpBan(Player target) {
        if (animations.containsKey(target.getUniqueId())) {
            return false;
        }
        PlayerProfile profile = plugin.profiles().get(target);
        profile.banned(true);
        NvpBanAnimation animation = new NvpBanAnimation(plugin, target);
        animations.put(target.getUniqueId(), animation);
        BukkitTask task = animation.runTaskTimer(plugin, 0L, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (animations.get(target.getUniqueId()) == animation) {
                animations.remove(target.getUniqueId());
            }
        }, animation.durationTicks() + 5L);
        return task != null;
    }

    public void autoBan(Player target, String detail) {
        PlayerProfile profile = plugin.profiles().get(target);
        if (profile.banned()) {
            return;
        }
        profile.banned(true);
        showTitles(target);
        execute(target, plugin.config().banCommand(), detail, "ML");
    }

    public void execute(Player target, String commandTemplate, String reason, String source) {
        execute(target.getName(), commandTemplate, reason, source);
    }

    public void execute(String playerName, String commandTemplate, String reason, String source) {
        String command = commandTemplate
                .replace("%player%", playerName)
                .replace("%reason%", reason);
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        boolean dispatched = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        Player online = Bukkit.getPlayerExact(playerName);
        if (!dispatched) {
            plugin.getLogger().warning("Ban command failed: " + command);
            if (online != null) {
                online.kick(Text.component("&c" + reason));
            }
        }
        plugin.logs().ban(playerName, reason, source);
        if (plugin.config().banMessage() && plugin.config().message() != null && !plugin.config().message().isBlank()) {
            Component message = Text.component(plugin.config().message().replace("%player%", playerName));
            Bukkit.getServer().broadcast(message);
        }
    }

    public void showTitles(Player target) {
        if (!plugin.config().banTitles()) {
            return;
        }
        Component title = Text.component(plugin.config().title());
        Component subtitle = Text.component(plugin.config().subtitle());
        target.showTitle(Title.title(title, subtitle, Title.Times.times(
                Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500)
        )));
    }

    public void abort(Player player) {
        NvpBanAnimation animation = animations.remove(player.getUniqueId());
        if (animation != null) {
            animation.abort(player);
        }
    }

    public void shutdown() {
        for (UUID uuid : animations.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            NvpBanAnimation animation = animations.remove(uuid);
            if (animation != null) {
                animation.abort(player);
            }
        }
    }
}
