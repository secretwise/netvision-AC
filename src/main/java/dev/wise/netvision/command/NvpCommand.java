package dev.wise.netvision.command;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.HitRecord;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.data.Trigger;
import dev.wise.netvision.ml.LogisticModel;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class NvpCommand implements CommandExecutor, TabCompleter {
    private static final String PREFIX = "&8[&cNVP&8] &7";
    private static final String[] FEATURE_NAMES = {
            "reach", "aim", "cps", "std", "rot", "move", "acc", "multi",
            "interval", "sprint", "ground", "dist", "hp", "ping"
    };

    private final NetVisionPlugin plugin;

    public NvpCommand(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "menu", "top" -> {
                if (!(sender instanceof Player player)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                plugin.menu().open(player);
            }
            case "ban" -> {
                if (!require(sender, "nvp.ban")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp ban <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                if (plugin.banService().animating(target.getUniqueId())) {
                    Text.msg(sender, "&cАнимация уже идёт.");
                    return true;
                }
                plugin.banService().nvpBan(target);
                Text.msg(sender, PREFIX + "&cNVP ban &f" + target.getName());
            }
            case "follow" -> {
                if (!(sender instanceof Player staff)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                if (!require(sender, "nvp.follow")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp follow <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                plugin.follow().start(staff, target);
            }
            case "stop" -> {
                if (!(sender instanceof Player staff)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                plugin.follow().stop(staff);
            }
            case "debug" -> {
                if (!(sender instanceof Player player)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                if (!require(sender, "nvp.debug")) {
                    return true;
                }
                if (args.length > 1 && args[1].equalsIgnoreCase("off")) {
                    if (plugin.holograms().viewing(player.getUniqueId())) {
                        plugin.holograms().toggle(player);
                    }
                    return true;
                }
                plugin.holograms().toggle(player);
            }
            case "train" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                int epochs = plugin.config().epochs();
                if (args.length > 1) {
                    try {
                        epochs = Math.max(1, Math.min(5000, Integer.parseInt(args[1])));
                    } catch (NumberFormatException exception) {
                        Text.msg(sender, "&cНекорректное число эпох.");
                        return true;
                    }
                }
                plugin.models().train(sender, epochs);
            }
            case "sample", "label" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 3) {
                    Text.msg(sender, PREFIX + "&c/nvp sample <player> <cheat|legit> [count]");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                int classLabel = args[2].equalsIgnoreCase("cheat") || args[2].equalsIgnoreCase("1") ? 1 : 0;
                int count = 32;
                if (args.length > 3) {
                    try {
                        count = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                    } catch (NumberFormatException ignored) {
                    }
                }
                PlayerProfile profile = plugin.profiles().get(target);
                int available = Math.min(count, profile.sampleCount());
                if (available == 0) {
                    Text.msg(sender, "&cУ игрока нет сэмплов.");
                    return true;
                }
                plugin.models().label(profile, classLabel, available);
                Text.msg(sender, "&aДобавлено &f" + available + " &aсэмплов как &f" + (classLabel == 1 ? "CHEAT" : "LEGIT") + "&a.");
            }
            case "samples" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                Text.msg(sender, PREFIX + "&7Сэмплов: &f" + plugin.models().sampleCount());
                Text.msg(sender, PREFIX + "&7Модель: &f" + (plugin.models().model().trained() ? "обучена" : "не обучена"));
            }
            case "model" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                LogisticModel model = plugin.models().model();
                Text.msg(sender, "&8&m----- &cNVP model &8&m-----");
                Text.msg(sender, "&7trained: &f" + model.trained() + " &8| &7samples: &f" + model.samples());
                Text.msg(sender, "&7accuracy: &f" + Text.number(model.accuracy() * 100.0, 2) + "% &8| &7loss: &f" + Text.number(model.loss(), 4));
                if (model.trained()) {
                    double[] weights = model.weights();
                    for (int i = 0; i < weights.length; i++) {
                        Text.msg(sender, "&8• &7" + FEATURE_NAMES[i] + ": &f" + Text.number(weights[i], 4));
                    }
                }
            }
            case "stats" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                Player target = resolvePlayer(sender, args, 1);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                stats(sender, plugin.profiles().get(target));
            }
            case "logs" -> {
                if (!require(sender, "nvp.logs")) {
                    return true;
                }
                Player target = resolvePlayer(sender, args, 1);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                int count = 8;
                if (args.length > 2) {
                    try {
                        count = Math.max(1, Math.min(20, Integer.parseInt(args[2])));
                    } catch (NumberFormatException ignored) {
                    }
                }
                logs(sender, plugin.profiles().get(target), count);
            }
            case "reload" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                plugin.reloadAll();
                Text.msg(sender, "&aКонфиг перезагружен.");
            }
            case "freeze" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp freeze <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                PlayerProfile profile = plugin.profiles().get(target);
                profile.frozen(!profile.frozen());
                Text.msg(sender, PREFIX + (profile.frozen() ? "&cЗаморожен &f" : "&aРазморожен &f") + target.getName());
                Text.msg(target, profile.frozen() ? "&cТы заморожен администрацией." : "&aТы разморожен.");
            }
            case "inspect" -> {
                if (!(sender instanceof Player staff)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp inspect <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                plugin.menu().inspect(staff, target);
            }
            case "tp" -> {
                if (!(sender instanceof Player staff)) {
                    Text.msg(sender, "&cТолько для игрока.");
                    return true;
                }
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp tp <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                staff.teleport(target.getLocation());
                Text.msg(sender, "&aТелепорт к &f" + target.getName());
            }
            case "threshold" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&7Порог: &f" + Text.number(plugin.config().autoBanThreshold(), 2) + "%");
                    return true;
                }
                try {
                    double value = Math.max(50.0, Math.min(99.99, Double.parseDouble(args[1])));
                    plugin.config().autoBanThreshold(value);
                    Text.msg(sender, "&aПорог автобана: &f" + Text.number(value, 2) + "%");
                } catch (NumberFormatException exception) {
                    Text.msg(sender, "&cНекорректное значение.");
                }
            }
            case "autoban" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&7autoban: &f" + plugin.config().autoBan());
                    return true;
                }
                boolean value = args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("true");
                plugin.getConfig().set("ml.autoBan", value);
                plugin.saveConfig();
                plugin.config().reload();
                Text.msg(sender, "&aАвтобан: &f" + value);
            }
            case "reset" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp reset <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                PlayerProfile profile = plugin.profiles().get(target);
                profile.resetRisk();
                profile.banned(false);
                Text.msg(sender, "&aПрофиль &f" + target.getName() + " &aсброшен.");
            }
            case "record", "rec" -> {
                if (!require(sender, "nvp.admin")) {
                    return true;
                }
                if (args.length < 2) {
                    Text.msg(sender, PREFIX + "&c/nvp record <cheat|legit> [player] [limit]");
                    Text.msg(sender, PREFIX + "&c/nvp record stop [player] &8| &c/nvp record status");
                    return true;
                }
                String action = args[1].toLowerCase(Locale.ROOT);
                if (action.equals("status")) {
                    plugin.record().status(sender);
                    return true;
                }
                if (action.equals("stop")) {
                    Player target = resolvePlayer(sender, args, 2);
                    if (target == null) {
                        Text.msg(sender, "&cИгрок не найден.");
                        return true;
                    }
                    plugin.record().stop(sender, target);
                    return true;
                }
                int classLabel = -1;
                if (action.equals("cheat") || action.equals("1")) {
                    classLabel = 1;
                }
                if (action.equals("legit") || action.equals("0")) {
                    classLabel = 0;
                }
                if (classLabel < 0) {
                    Text.msg(sender, PREFIX + "&c/nvp record <cheat|legit> [player] [limit]");
                    return true;
                }
                Player target = resolvePlayer(sender, args, 2);
                if (target == null) {
                    Text.msg(sender, "&cИгрок не найден.");
                    return true;
                }
                int limit = plugin.config().recordLimit();
                if (args.length > 3) {
                    try {
                        limit = Math.max(1, Math.min(1000, Integer.parseInt(args[3])));
                    } catch (NumberFormatException ignored) {
                    }
                }
                plugin.record().start(sender, target, classLabel, limit);
            }
            case "help" -> help(sender);
            default -> help(sender);
        }
        return true;
    }

    private Player resolvePlayer(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return Bukkit.getPlayerExact(args[index]);
        }
        return sender instanceof Player player ? player : null;
    }

    private void stats(CommandSender sender, PlayerProfile profile) {
        Trigger last = profile.lastTrigger();
        Text.msg(sender, "&8&m----- &cNVP &8&m-----");
        Text.msg(sender, "&7Игрок: &f" + profile.name() + " &8| &7risk: " + Text.riskColor(profile.risk())
                + Text.number(profile.risk(), 1) + "% &8(" + Text.riskLabel(profile.risk()) + "&8)");
        Text.msg(sender, "&7ML: &f" + Text.number(profile.mlProbability() * 100.0, 2) + "% &8| &7heuristic: &f"
                + Text.number(profile.heuristic() * 100.0, 1) + "%");
        Text.msg(sender, "&7Hits: &f" + profile.totalHits() + " &8| &7triggers: &f" + profile.totalTriggers()
                + " &8| &7samples: &f" + profile.sampleCount());
        Text.msg(sender, "&7CPS: &f" + profile.cps(System.currentTimeMillis())
                + " &8| &7rot: &f" + Text.number(profile.rotation(), 1)
                + " &8| &7move: &f" + Text.number(profile.movement(), 3));
        Text.msg(sender, "&7Last hit: &f" + profile.lastHit());
        Text.msg(sender, "&7Last trigger: &f" + (last == null ? "нет" : last.type() + " &8(" + last.detail() + "&8)"));
        Text.msg(sender, "&7Session: &f" + ((System.currentTimeMillis() - profile.joinedAt()) / 1000L) + "s"
                + " &8| &7frozen: &f" + profile.frozen() + " &8| &7banned: &f" + profile.banned());
        for (HitRecord hit : profile.recentHits(3)) {
            Text.msg(sender, "&8• &7" + hit.target() + " &8| &freach " + Text.number(hit.reach(), 2)
                    + " &8| &faim " + Text.number(hit.aimAngle(), 1) + "° &8| &fcps " + hit.cps());
        }
    }

    private void logs(CommandSender sender, PlayerProfile profile, int count) {
        SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss");
        Text.msg(sender, "&8&m----- &cNVP logs &8&m-----");
        List<Trigger> triggers = profile.recentTriggers(count);
        if (triggers.isEmpty()) {
            Text.msg(sender, "&7Пусто.");
            return;
        }
        for (Trigger trigger : triggers) {
            Text.msg(sender, "&8[" + format.format(new Date(trigger.time())) + "] &c" + trigger.type()
                    + " &7" + trigger.detail() + " &8sev=" + Text.number(trigger.severity(), 2));
        }
    }

    private void help(CommandSender sender) {
        Text.msg(sender, "&8&m----- &cNetVision &8&m-----");
        Text.msg(sender, "&c/nvp menu &8— &7Курятник");
        Text.msg(sender, "&c/nvp ban <player> &8— &7NVP ban + анимация");
        Text.msg(sender, "&c/nvp follow <player> &8— &7слежка");
        Text.msg(sender, "&c/nvp stop &8— &7выйти из слежки");
        Text.msg(sender, "&c/nvp debug &8— &7голограммы над игроками");
        Text.msg(sender, "&c/nvp sample <player> <cheat|legit> [n] &8— &7сэмплы");
        Text.msg(sender, "&c/nvp record <cheat|legit> [player] [limit] &8— &7запись сэмплов в бою");
        Text.msg(sender, "&c/nvp record stop [player] &8— &7остановить запись");
        Text.msg(sender, "&c/nvp record status &8— &7активные записи");
        Text.msg(sender, "&c/nvp train [epochs] &8— &7обучить модель");
        Text.msg(sender, "&c/nvp model &8— &7веса и метрики");
        Text.msg(sender, "&c/nvp stats [player] &8— &7дебаг профиля");
        Text.msg(sender, "&c/nvp logs [player] [n] &8— &7триггеры");
        Text.msg(sender, "&c/nvp freeze <player> &8— &7заморозка");
        Text.msg(sender, "&c/nvp inspect <player> &8— &7инвентарь");
        Text.msg(sender, "&c/nvp tp <player> &8— &7телепорт");
        Text.msg(sender, "&c/nvp threshold <value> &8— &7порог ML");
        Text.msg(sender, "&c/nvp autoban <on|off> &8— &7автобан");
        Text.msg(sender, "&c/nvp reset <player> &8— &7сброс профиля");
        Text.msg(sender, "&c/nvp reload &8— &7перезагрузка");
    }

    private boolean require(CommandSender sender, String permission) {
        if (sender.hasPermission(permission) || sender.hasPermission("nvp.admin")) {
            return true;
        }
        Text.msg(sender, "&cНет прав.");
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> values = new ArrayList<>(Arrays.asList(
                    "menu", "ban", "follow", "stop", "debug", "sample", "record", "train", "model",
                    "stats", "logs", "freeze", "inspect", "tp", "threshold", "autoban", "reset", "reload", "help"
            ));
            values.removeIf(value -> !value.startsWith(args[0].toLowerCase(Locale.ROOT)));
            return values;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("autoban")) {
                return filter(List.of("on", "off"), args[1]);
            }
            if (sub.equals("debug")) {
                return filter(List.of("off"), args[1]);
            }
            if (sub.equals("threshold")) {
                return filter(List.of("99.9", "99.5", "99.0", "98.0"), args[1]);
            }
            if (sub.equals("record") || sub.equals("rec")) {
                return filter(List.of("cheat", "legit", "stop", "status"), args[1]);
            }
            if (List.of("ban", "follow", "sample", "stats", "logs", "freeze", "inspect", "tp", "reset").contains(sub)) {
                return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
            }
        }
        if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("sample")) {
                return filter(List.of("cheat", "legit"), args[2]);
            }
            if (sub.equals("record") || sub.equals("rec")) {
                return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
            }
        }
        if (args.length == 4 && (args[0].equalsIgnoreCase("record") || args[0].equalsIgnoreCase("rec"))) {
            return filter(List.of("16", "32", "40", "64"), args[3]);
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
