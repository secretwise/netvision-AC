package dev.wise.netvision.follow;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.data.Trigger;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FollowManager {
    private final NetVisionPlugin plugin;
    private final Map<UUID, FollowSession> sessions = new ConcurrentHashMap<>();

    public FollowManager(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean following(UUID staffId) {
        return sessions.containsKey(staffId);
    }

    public void start(Player staff, Player target) {
        if (staff.getUniqueId().equals(target.getUniqueId())) {
            Text.msg(staff, "&cНельзя следить за собой.");
            return;
        }
        if (!staff.hasPermission("nvp.follow")) {
            Text.msg(staff, "&cНет прав.");
            return;
        }
        stop(staff, false);
        FollowSession session = new FollowSession(
                target.getUniqueId(),
                staff.getGameMode(),
                staff.getLocation().clone(),
                staff.getAllowFlight(),
                staff.isFlying(),
                staff.getFlySpeed(),
                staff.getWalkSpeed()
        );
        sessions.put(staff.getUniqueId(), session);
        staff.setGameMode(GameMode.SPECTATOR);
        staff.setSpectatorTarget(target);
        session.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(staff), 1L, 5L);
        Text.msg(staff, "&aСлежка за &f" + target.getName() + "&a. Выход: &f/nvp stop");
    }

    public void tick(Player staff) {
        FollowSession session = sessions.get(staff.getUniqueId());
        if (session == null) {
            return;
        }
        if (!staff.isOnline()) {
            sessions.remove(staff.getUniqueId());
            return;
        }
        Player target = Bukkit.getPlayer(session.targetId);
        if (target == null || !target.isOnline()) {
            stop(staff, true);
            Text.msg(staff, "&cЦель вышла с сервера.");
            return;
        }
        if (staff.getGameMode() != GameMode.SPECTATOR) {
            staff.setGameMode(GameMode.SPECTATOR);
        }
        if (staff.getSpectatorTarget() != target) {
            staff.setSpectatorTarget(target);
        }
        if (plugin.config().followActionBar()) {
            PlayerProfile profile = plugin.profiles().get(target);
            Trigger last = profile.lastTrigger();
            String lastText = last == null ? "нет" : last.type();
            staff.sendActionBar(Text.component("&8[&cNVP&8] &f" + target.getName()
                    + " &8| &7risk &f" + Text.number(profile.risk(), 1) + "%"
                    + " &8| &7ML &f" + Text.number(profile.mlProbability() * 100.0, 1) + "%"
                    + " &8| &7CPS &f" + profile.cps(System.currentTimeMillis())
                    + " &8| &7last &f" + lastText));
        }
    }

    public void stop(Player staff, boolean restore) {
        FollowSession session = sessions.remove(staff.getUniqueId());
        if (session == null) {
            return;
        }
        if (session.task != null) {
            session.task.cancel();
        }
        if (!restore || !staff.isOnline()) {
            return;
        }
        if (plugin.config().followRestoreGameMode()) {
            staff.setGameMode(session.previousGameMode);
            staff.teleport(session.previousLocation);
            staff.setAllowFlight(session.allowFlight);
            staff.setFlying(session.flying);
            staff.setFlySpeed(session.flySpeed);
            staff.setWalkSpeed(session.walkSpeed);
        } else {
            staff.setGameMode(GameMode.SURVIVAL);
        }
    }

    public void stop(Player staff) {
        stop(staff, true);
        Text.msg(staff, "&7Слежка остановлена.");
    }

    public void stopForTarget(UUID targetId) {
        for (Map.Entry<UUID, FollowSession> entry : sessions.entrySet()) {
            if (entry.getValue().targetId.equals(targetId)) {
                Player staff = Bukkit.getPlayer(entry.getKey());
                if (staff != null) {
                    stop(staff, true);
                    Text.msg(staff, "&cЦель вышла с сервера.");
                } else {
                    sessions.remove(entry.getKey());
                }
            }
        }
    }

    public void shutdown() {
        for (UUID uuid : sessions.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                stop(player, true);
            }
        }
        sessions.clear();
    }

    private static final class FollowSession {
        private final UUID targetId;
        private final GameMode previousGameMode;
        private final Location previousLocation;
        private final boolean allowFlight;
        private final boolean flying;
        private final float flySpeed;
        private final float walkSpeed;
        private BukkitTask task;

        private FollowSession(UUID targetId, GameMode previousGameMode, Location previousLocation,
                              boolean allowFlight, boolean flying, float flySpeed, float walkSpeed) {
            this.targetId = targetId;
            this.previousGameMode = previousGameMode;
            this.previousLocation = previousLocation;
            this.allowFlight = allowFlight;
            this.flying = flying;
            this.flySpeed = flySpeed;
            this.walkSpeed = walkSpeed;
        }
    }
}
