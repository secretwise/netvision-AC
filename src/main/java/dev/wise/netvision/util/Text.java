package dev.wise.netvision.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Text {
    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private Text() {
    }

    public static String legacy(String input) {
        if (input == null) {
            return "";
        }
        Matcher matcher = HEX.matcher(input);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1).toLowerCase(Locale.ROOT);
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                replacement.append('§').append(c);
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(out);
        return ChatColor.translateAlternateColorCodes('&', out.toString());
    }

    public static Component component(String input) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy(input));
    }

    public static void msg(CommandSender sender, String input) {
        sender.sendMessage(component(input));
    }

    public static String riskColor(double risk) {
        if (risk >= 90.0) {
            return "&#F34242";
        }
        if (risk >= 70.0) {
            return "&#FF8A3D";
        }
        if (risk >= 40.0) {
            return "&#FFD34D";
        }
        return "&#7CFF8A";
    }

    public static String riskLabel(double risk) {
        if (risk >= 90.0) {
            return "CRIT";
        }
        if (risk >= 70.0) {
            return "HIGH";
        }
        if (risk >= 40.0) {
            return "MED";
        }
        return "LOW";
    }

    public static String number(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
