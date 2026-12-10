package dev.wise.netvision.data;

import dev.wise.netvision.NetVisionPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ProfileManager {
    private final NetVisionPlugin plugin;
    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();

    public ProfileManager(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public PlayerProfile get(Player player) {
        return profiles.computeIfAbsent(player.getUniqueId(), uuid -> new PlayerProfile(uuid, player.getName()));
    }

    public PlayerProfile get(UUID uuid) {
        return profiles.get(uuid);
    }

    public void join(Player player) {
        PlayerProfile profile = get(player);
        profile.name(player.getName());
    }

    public void quit(Player player) {
        profiles.remove(player.getUniqueId());
    }

    public Collection<PlayerProfile> all() {
        return profiles.values();
    }

    public List<PlayerProfile> sorted() {
        List<PlayerProfile> list = new ArrayList<>();
        for (PlayerProfile profile : profiles.values()) {
            Player player = Bukkit.getPlayer(profile.uuid());
            if (player != null && player.isOnline()) {
                list.add(profile);
            }
        }
        list.sort(Comparator.comparingDouble(PlayerProfile::risk).reversed()
                .thenComparing(Comparator.comparingDouble(PlayerProfile::mlProbability).reversed())
                .thenComparing(PlayerProfile::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public void tick() {
        for (PlayerProfile profile : profiles.values()) {
            Player player = Bukkit.getPlayer(profile.uuid());
            if (player == null || !player.isOnline()) {
                continue;
            }
            if (System.currentTimeMillis() - profile.lastSeen() > 3000L) {
                profile.decayRisk();
            }
        }
    }

    public int size() {
        return profiles.size();
    }

    public NetVisionPlugin plugin() {
        return plugin;
    }
}
