package dev.wise.netvision.config;

import dev.wise.netvision.NetVisionPlugin;

public final class Config {
    private final NetVisionPlugin plugin;

    private String banCommand;
    private boolean banTitles;
    private String title;
    private String subtitle;
    private boolean banMessage;
    private String message;

    private String nvpBanCommand;
    private String nvpBanReason;
    private int animationTicks;
    private int quickTicks;
    private int longTicks;
    private int levitationTicks;
    private boolean dropItems;
    private boolean dropFromInventory;
    private int maxDroppedItems;
    private boolean banInvulnerable;

    private boolean mlEnabled;
    private boolean autoBan;
    private double autoBanThreshold;
    private int minHits;
    private String modelFile;
    private String samplesFile;
    private double learningRate;
    private int epochs;
    private double l2;
    private double heuristicWeight;
    private double modelWeight;
    private int maxSamples;
    private int maxProfileSamples;
    private int minTrainingSamples;
    private int recordLimit;
    private int recordSaveEvery;
    private boolean recordAutoTrain;
    private int recordAutoTrainSamples;

    private double reachThreshold;
    private double aimAngleThreshold;
    private double cpsThreshold;
    private double rotationThreshold;
    private double intervalStdThreshold;
    private long multiTargetWindowMs;
    private long triggerCooldownMs;

    private boolean consoleLogs;
    private boolean staffLogs;
    private int menuLogSize;

    private String menuTitle;
    private int menuRefreshTicks;
    private int menuMaxPlayers;

    private boolean hologramsEnabled;
    private int hologramUpdateTicks;
    private double hologramViewRange;
    private double hologramHeight;

    private boolean followRestoreGameMode;
    private boolean followActionBar;

    private boolean moderationFreeze;
    private boolean moderationInspect;

    public Config(NetVisionPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        banCommand = plugin.getConfig().getString("banCommand", "ban %player% 30d -s NVP2805");
        banTitles = plugin.getConfig().getBoolean("banTitles", false);
        title = plugin.getConfig().getString("Title", "");
        subtitle = plugin.getConfig().getString("SubTitle", "");
        banMessage = plugin.getConfig().getBoolean("banMessage", true);
        message = plugin.getConfig().getString("message", "");

        nvpBanCommand = plugin.getConfig().getString("nvpBan.command", "ban %player% 999d -s NVP2805");
        nvpBanReason = plugin.getConfig().getString("nvpBan.reason", "NVP2805");
        animationTicks = Math.max(20, plugin.getConfig().getInt("nvpBan.animationTicks", 110));
        quickTicks = Math.max(40, plugin.getConfig().getInt("nvpBan.quickTicks", 60));
        longTicks = Math.max(quickTicks + 20, plugin.getConfig().getInt("nvpBan.longTicks", 170));
        levitationTicks = Math.max(10, plugin.getConfig().getInt("nvpBan.levitationTicks", 100));
        dropItems = plugin.getConfig().getBoolean("nvpBan.dropItems", true);
        dropFromInventory = plugin.getConfig().getBoolean("nvpBan.dropFromInventory", true);
        maxDroppedItems = Math.max(0, plugin.getConfig().getInt("nvpBan.maxDroppedItems", 64));
        banInvulnerable = plugin.getConfig().getBoolean("nvpBan.invulnerable", true);

        mlEnabled = plugin.getConfig().getBoolean("ml.enabled", true);
        autoBan = plugin.getConfig().getBoolean("ml.autoBan", false);
        autoBanThreshold = plugin.getConfig().getDouble("ml.autoBanThreshold", 99.9);
        minHits = plugin.getConfig().getInt("ml.minHits", 40);
        modelFile = plugin.getConfig().getString("ml.modelFile", "model.json");
        samplesFile = plugin.getConfig().getString("ml.samplesFile", "samples.json");
        learningRate = plugin.getConfig().getDouble("ml.learningRate", 0.08);
        epochs = Math.max(1, plugin.getConfig().getInt("ml.epochs", 300));
        l2 = plugin.getConfig().getDouble("ml.l2", 0.002);
        heuristicWeight = plugin.getConfig().getDouble("ml.heuristicWeight", 0.55);
        modelWeight = plugin.getConfig().getDouble("ml.modelWeight", 0.45);
        maxSamples = plugin.getConfig().getInt("ml.maxSamples", 20000);
        maxProfileSamples = plugin.getConfig().getInt("ml.maxProfileSamples", 64);
        minTrainingSamples = Math.max(2, plugin.getConfig().getInt("ml.minTrainingSamples", 8));
        recordLimit = Math.max(1, Math.min(1000, plugin.getConfig().getInt("ml.recordLimit", 40)));
        recordSaveEvery = Math.max(1, plugin.getConfig().getInt("ml.recordSaveEvery", 16));
        recordAutoTrain = plugin.getConfig().getBoolean("ml.recordAutoTrain", true);
        recordAutoTrainSamples = Math.max(2, plugin.getConfig().getInt("ml.recordAutoTrainSamples", 16));

        reachThreshold = plugin.getConfig().getDouble("thresholds.reach", 3.75);
        aimAngleThreshold = plugin.getConfig().getDouble("thresholds.aimAngle", 5.0);
        cpsThreshold = plugin.getConfig().getDouble("thresholds.cps", 16.0);
        rotationThreshold = plugin.getConfig().getDouble("thresholds.rotation", 55.0);
        intervalStdThreshold = plugin.getConfig().getDouble("thresholds.intervalStd", 22.0);
        multiTargetWindowMs = plugin.getConfig().getLong("thresholds.multiTargetWindowMs", 650L);
        triggerCooldownMs = plugin.getConfig().getLong("thresholds.triggerCooldownMs", 2500L);

        consoleLogs = plugin.getConfig().getBoolean("logging.console", true);
        staffLogs = plugin.getConfig().getBoolean("logging.staff", true);
        menuLogSize = Math.max(1, plugin.getConfig().getInt("logging.menuLogSize", 8));

        menuTitle = plugin.getConfig().getString("menu.title", "Курятник");
        menuRefreshTicks = Math.max(5, plugin.getConfig().getInt("menu.refreshTicks", 20));
        menuMaxPlayers = Math.max(1, Math.min(21, plugin.getConfig().getInt("menu.maxPlayers", 21)));

        hologramsEnabled = plugin.getConfig().getBoolean("holograms.enabled", true);
        hologramUpdateTicks = Math.max(1, plugin.getConfig().getInt("holograms.updateTicks", 5));
        hologramViewRange = plugin.getConfig().getDouble("holograms.viewRange", 48.0);
        hologramHeight = plugin.getConfig().getDouble("holograms.height", 2.35);

        followRestoreGameMode = plugin.getConfig().getBoolean("follow.restoreGameMode", true);
        followActionBar = plugin.getConfig().getBoolean("follow.actionBar", true);

        moderationFreeze = plugin.getConfig().getBoolean("moderation.freeze", true);
        moderationInspect = plugin.getConfig().getBoolean("moderation.inspect", true);
    }

    public void autoBanThreshold(double value) {
        autoBanThreshold = value;
        plugin.getConfig().set("ml.autoBanThreshold", value);
        plugin.saveConfig();
    }

    public String banCommand() { return banCommand; }
    public boolean banTitles() { return banTitles; }
    public String title() { return title; }
    public String subtitle() { return subtitle; }
    public boolean banMessage() { return banMessage; }
    public String message() { return message; }
    public String nvpBanCommand() { return nvpBanCommand; }
    public String nvpBanReason() { return nvpBanReason; }
    public int animationTicks() { return animationTicks; }
    public int quickTicks() { return quickTicks; }
    public int longTicks() { return longTicks; }
    public int levitationTicks() { return levitationTicks; }
    public boolean dropItems() { return dropItems; }
    public boolean dropFromInventory() { return dropFromInventory; }
    public int maxDroppedItems() { return maxDroppedItems; }
    public boolean banInvulnerable() { return banInvulnerable; }
    public boolean mlEnabled() { return mlEnabled; }
    public boolean autoBan() { return autoBan; }
    public double autoBanThreshold() { return autoBanThreshold; }
    public int minHits() { return minHits; }
    public String modelFile() { return modelFile; }
    public String samplesFile() { return samplesFile; }
    public double learningRate() { return learningRate; }
    public int epochs() { return epochs; }
    public double l2() { return l2; }
    public double heuristicWeight() { return heuristicWeight; }
    public double modelWeight() { return modelWeight; }
    public int maxSamples() { return maxSamples; }
    public int maxProfileSamples() { return maxProfileSamples; }
    public int minTrainingSamples() { return minTrainingSamples; }
    public int recordLimit() { return recordLimit; }
    public int recordSaveEvery() { return recordSaveEvery; }
    public boolean recordAutoTrain() { return recordAutoTrain; }
    public int recordAutoTrainSamples() { return recordAutoTrainSamples; }
    public double reachThreshold() { return reachThreshold; }
    public double aimAngleThreshold() { return aimAngleThreshold; }
    public double cpsThreshold() { return cpsThreshold; }
    public double rotationThreshold() { return rotationThreshold; }
    public double intervalStdThreshold() { return intervalStdThreshold; }
    public long multiTargetWindowMs() { return multiTargetWindowMs; }
    public long triggerCooldownMs() { return triggerCooldownMs; }
    public boolean consoleLogs() { return consoleLogs; }
    public boolean staffLogs() { return staffLogs; }
    public int menuLogSize() { return menuLogSize; }
    public String menuTitle() { return menuTitle; }
    public int menuRefreshTicks() { return menuRefreshTicks; }
    public int menuMaxPlayers() { return menuMaxPlayers; }
    public boolean hologramsEnabled() { return hologramsEnabled; }
    public int hologramUpdateTicks() { return hologramUpdateTicks; }
    public double hologramViewRange() { return hologramViewRange; }
    public double hologramHeight() { return hologramHeight; }
    public boolean followRestoreGameMode() { return followRestoreGameMode; }
    public boolean followActionBar() { return followActionBar; }
    public boolean moderationFreeze() { return moderationFreeze; }
    public boolean moderationInspect() { return moderationInspect; }
}
