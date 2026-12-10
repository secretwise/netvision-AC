package dev.wise.netvision.record;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.FeatureVector;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RecordManager {
    private final NetVisionPlugin plugin;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public RecordManager(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public void start(CommandSender sender, Player target, int label, int limit) {
        Session previous = sessions.get(target.getUniqueId());
        if (previous != null && previous.unsaved > 0) {
            plugin.models().saveSamplesAsync();
        }
        Session session = new Session(label, limit, sender.getName());
        sessions.put(target.getUniqueId(), session);
        Text.msg(sender, "&aЗапись &f" + labelName(label) + " &aдля &f" + target.getName()
                + "&a включена. Каждый хит добавит сэмпл. Лимит: &f" + (limit > 0 ? limit : "без лимита"));
        Text.msg(sender, "&8Стоп: &f/nvp record stop &8| &7статус: &f/nvp record status");
    }

    public void stop(CommandSender sender, Player target) {
        Session session = sessions.remove(target.getUniqueId());
        if (session == null) {
            Text.msg(sender, "&7У &f" + target.getName() + " &7нет активной записи.");
            return;
        }
        finish(target.getName(), session, sender, true);
    }

    public void hit(Player attacker, FeatureVector vector) {
        Session session = sessions.get(attacker.getUniqueId());
        if (session == null) {
            return;
        }
        plugin.models().addSample(vector, session.label, attacker.getName());
        session.count++;
        session.unsaved++;
        if (session.unsaved >= plugin.config().recordSaveEvery()) {
            plugin.models().saveSamplesAsync();
            session.unsaved = 0;
        }
        if (session.count % 10 == 0) {
            CommandSender reporter = reporter(session);
            Text.msg(reporter, "&7[record] &f" + attacker.getName() + " &7— " + session.count
                    + " &7сэмплов как &f" + labelName(session.label));
        }
        if (session.limit > 0 && session.count >= session.limit) {
            finish(attacker.getName(), session, reporter(session), true);
            sessions.remove(attacker.getUniqueId());
        }
    }

    public void status(CommandSender sender) {
        if (sessions.isEmpty()) {
            Text.msg(sender, "&7Активных записей нет.");
            return;
        }
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Session session = entry.getValue();
            String name = player == null ? entry.getKey().toString() : player.getName();
            Text.msg(sender, "&7• &f" + name + " &7— " + labelName(session.label) + " &8| &7"
                    + session.count + "/" + (session.limit > 0 ? session.limit : "∞")
                    + " &8| &7стафф: &f" + session.owner);
        }
    }

    public void quit(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session != null) {
            finish(player.getName(), session, reporter(session), true);
        }
    }

    public void shutdown() {
        sessions.clear();
    }

    private void finish(String playerName, Session session, CommandSender reporter, boolean autoTrain) {
        if (session.unsaved > 0) {
            plugin.models().saveSamplesAsync();
            session.unsaved = 0;
        }
        Text.msg(reporter, "&aЗапись &f" + playerName + "&a остановлена. Добавлено &f"
                + session.count + " &aсэмплов как &f" + labelName(session.label) + "&a.");
        if (autoTrain && plugin.config().recordAutoTrain()
                && session.count >= plugin.config().recordAutoTrainSamples()) {
            Text.msg(reporter, "&7Автообучение по &f" + session.count + " &7новым сэмплам...");
            plugin.models().train(reporter, plugin.config().epochs());
        }
    }

    private CommandSender reporter(Session session) {
        CommandSender sender = Bukkit.getPlayerExact(session.owner);
        return sender == null ? Bukkit.getConsoleSender() : sender;
    }

    private String labelName(int label) {
        return label == 1 ? "CHEAT" : "LEGIT";
    }

    private static final class Session {
        private final int label;
        private final int limit;
        private final String owner;
        private int count;
        private int unsaved;

        private Session(int label, int limit, String owner) {
            this.label = label;
            this.limit = limit;
            this.owner = owner;
        }
    }
}
