package dev.wise.netvision.log;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.data.Trigger;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LogService {
    private final NetVisionPlugin plugin;
    private final Map<String, Long> cooldowns = new ConcurrentHashMap<>();

    public LogService(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public void trigger(PlayerProfile profile, String type, String detail, double severity) {
        long now = System.currentTimeMillis();
        String key = profile.uuid() + ":" + type;
        long previous = cooldowns.getOrDefault(key, 0L);
        if (now - previous < plugin.config().triggerCooldownMs()) {
            return;
        }
        cooldowns.put(key, now);
        profile.addTrigger(new Trigger(now, type, detail, severity));

        String line = "&8[&cNVP&8] &f" + profile.name() + " &7» &c" + type + " &8(&7" + detail + "&8) &7risk=&f"
                + Text.number(profile.risk(), 1) + "%";
        if (plugin.config().consoleLogs()) {
            plugin.getLogger().info(Text.legacy(line));
        }
        if (plugin.config().staffLogs()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.hasPermission("nvp.logs")) {
                    Text.msg(player, line);
                }
            }
        }
    }

    public void ban(String playerName, String reason, String source) {
        String line = "&8[&cNVP&8] &cBAN &f" + playerName + " &7» &f" + reason + " &8(" + source + "&8)";
        if (plugin.config().consoleLogs()) {
            plugin.getLogger().info(Text.legacy(line));
        }
        if (plugin.config().staffLogs()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.hasPermission("nvp.logs")) {
                    Text.msg(player, line);
                }
            }
        }
    }
}
