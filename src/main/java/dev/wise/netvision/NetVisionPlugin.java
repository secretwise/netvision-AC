package dev.wise.netvision;

import dev.wise.netvision.ban.BanService;
import dev.wise.netvision.command.NvpCommand;
import dev.wise.netvision.config.Config;
import dev.wise.netvision.data.ProfileManager;
import dev.wise.netvision.detect.DetectionService;
import dev.wise.netvision.follow.FollowManager;
import dev.wise.netvision.hologram.HologramManager;
import dev.wise.netvision.listener.CombatListener;
import dev.wise.netvision.listener.MenuListener;
import dev.wise.netvision.listener.PlayerListener;
import dev.wise.netvision.log.LogService;
import dev.wise.netvision.menu.MenuManager;
import dev.wise.netvision.ml.ModelManager;
import dev.wise.netvision.record.RecordManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class NetVisionPlugin extends JavaPlugin {
    private Config config;
    private ProfileManager profiles;
    private ModelManager models;
    private LogService logs;
    private BanService banService;
    private FollowManager follow;
    private HologramManager holograms;
    private MenuManager menu;
    private RecordManager record;
    private DetectionService detection;
    private BukkitTask hologramTask;
    private BukkitTask menuTask;
    private BukkitTask decayTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        config = new Config(this);
        profiles = new ProfileManager(this);
        models = new ModelManager(this, config);
        logs = new LogService(this);
        banService = new BanService(this);
        follow = new FollowManager(this);
        holograms = new HologramManager(this);
        menu = new MenuManager(this);
        record = new RecordManager(this);
        detection = new DetectionService(this);

        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);

        PluginCommand command = getCommand("nvp");
        if (command != null) {
            NvpCommand executor = new NvpCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        scheduleTasks();
        getLogger().info("NetVision enabled. model=" + (models.model().trained() ? "trained" : "untrained")
                + " samples=" + models.sampleCount());
    }

    @Override
    public void onDisable() {
        cancelTasks();
        if (banService != null) {
            banService.shutdown();
        }
        if (follow != null) {
            follow.shutdown();
        }
        if (holograms != null) {
            holograms.shutdown();
        }
        if (record != null) {
            record.shutdown();
        }
        if (models != null) {
            models.saveSamplesNow();
        }
    }

    private void scheduleTasks() {
        cancelTasks();
        hologramTask = getServer().getScheduler().runTaskTimer(this, holograms::tick, 20L, config.hologramUpdateTicks());
        menuTask = getServer().getScheduler().runTaskTimer(this, menu::tick, 20L, config.menuRefreshTicks());
        decayTask = getServer().getScheduler().runTaskTimer(this, profiles::tick, 20L, 20L);
    }

    private void cancelTasks() {
        if (hologramTask != null) {
            hologramTask.cancel();
            hologramTask = null;
        }
        if (menuTask != null) {
            menuTask.cancel();
            menuTask = null;
        }
        if (decayTask != null) {
            decayTask.cancel();
            decayTask = null;
        }
    }

    public void reloadAll() {
        config.reload();
        scheduleTasks();
    }

    public Config config() {
        return config;
    }

    public ProfileManager profiles() {
        return profiles;
    }

    public ModelManager models() {
        return models;
    }

    public LogService logs() {
        return logs;
    }

    public BanService banService() {
        return banService;
    }

    public FollowManager follow() {
        return follow;
    }

    public HologramManager holograms() {
        return holograms;
    }

    public MenuManager menu() {
        return menu;
    }

    public RecordManager record() {
        return record;
    }

    public DetectionService detection() {
        return detection;
    }
}
