package dev.wise.netvision.menu;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.HitRecord;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.data.Trigger;
import dev.wise.netvision.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MenuManager {
    private static final int[] HEAD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int[] BORDER_SLOTS = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17, 18, 26, 27, 35, 36, 44,
            45, 46, 47, 48, 49, 50, 51, 52, 53
    };

    private final NetVisionPlugin plugin;
    private final Map<UUID, NvpMenuHolder> open = new HashMap<>();

    public MenuManager(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        if (!player.hasPermission("nvp.menu")) {
            Text.msg(player, "&cНет прав.");
            return;
        }
        NvpMenuHolder holder = new NvpMenuHolder();
        Inventory inventory = Bukkit.createInventory(holder, 54, Text.component(plugin.config().menuTitle()));
        holder.inventory(inventory);
        open.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
        refresh(holder);
    }

    public void tick() {
        for (UUID uuid : new ArrayList<>(open.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                open.remove(uuid);
                continue;
            }
            NvpMenuHolder holder = open.get(uuid);
            if (holder == null || player.getOpenInventory().getTopInventory().getHolder() != holder) {
                open.remove(uuid);
                continue;
            }
            refresh(holder);
            player.updateInventory();
        }
    }

    public void refresh(NvpMenuHolder holder) {
        Inventory inventory = holder.getInventory();
        if (inventory == null) {
            return;
        }
        inventory.clear();
        holder.heads().clear();
        ItemStack border = item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int slot : BORDER_SLOTS) {
            inventory.setItem(slot, border);
        }

        List<PlayerProfile> profiles = plugin.profiles().sorted();
        int limit = Math.min(HEAD_SLOTS.length, plugin.config().menuMaxPlayers());
        for (int i = 0; i < Math.min(limit, profiles.size()); i++) {
            PlayerProfile profile = profiles.get(i);
            int slot = HEAD_SLOTS[i];
            inventory.setItem(slot, head(profile));
            holder.heads().put(slot, profile.uuid());
        }
        if (profiles.isEmpty()) {
            inventory.setItem(22, item(Material.BARRIER, "&7На сервере нет игроков", List.of("&8Курятник пуст")));
        }

        inventory.setItem(45, item(Material.COMPARATOR, "&cОбучить ML",
                List.of("&7Сэмплов: &f" + plugin.models().sampleCount(),
                        "&7Модель: &f" + (plugin.models().model().trained() ? "обучена" : "не обучена"),
                        "&8ЛКМ — запустить обучение")));
        inventory.setItem(46, item(Material.SPYGLASS, "&bDebug-голограммы",
                List.of("&7Над игроками: risk, ML, CPS", "&8ЛКМ — вкл/выкл")));
        inventory.setItem(47, item(Material.BOOK, "&eСэмплы",
                List.of("&7Всего: &f" + plugin.models().sampleCount(),
                        "&7В профиле: &f" + (profiles.isEmpty() ? 0 : profiles.get(0).sampleCount()),
                        "&8ЛКМ — статистика")));
        inventory.setItem(48, item(Material.CLOCK, "&fОбновить", List.of("&8ЛКМ — обновить список")));
        inventory.setItem(49, item(Material.REDSTONE, "&cПорог автобана",
                List.of("&7Сейчас: &f" + Text.number(plugin.config().autoBanThreshold(), 2) + "%",
                        "&8ЛКМ — минус 0.1", "&8ПКМ — плюс 0.1")));
        inventory.setItem(50, item(Material.ENDER_EYE, "&dСлежка", List.of("&8ЛКМ — остановить слежку")));
        inventory.setItem(53, item(Material.BARRIER, "&cЗакрыть", List.of()));
    }

    private ItemStack head(PlayerProfile profile) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        Player player = Bukkit.getPlayer(profile.uuid());
        if (player != null) {
            meta.setOwningPlayer(player);
        }
        String color = Text.riskColor(profile.risk());
        meta.displayName(Text.component(color + "&l" + profile.name() + " &8| &f" + Text.number(profile.risk(), 1) + "%"));
        List<Component> lore = new ArrayList<>();
        lore.add(Text.component("&7Подозрение: " + color + Text.number(profile.risk(), 1) + "% &8(" + Text.riskLabel(profile.risk()) + "&8)"));
        lore.add(Text.component("&7ML: &f" + Text.number(profile.mlProbability() * 100.0, 1) + "% &8| &7hits: &f" + profile.totalHits()));
        lore.add(Text.component("&7Последний удар: &f" + profile.lastHit()));
        lore.add(Text.component("&7Последние проверки:"));
        List<Trigger> triggers = profile.recentTriggers(3);
        if (triggers.isEmpty()) {
            lore.add(Text.component("&8• &7нет"));
        } else {
            for (Trigger trigger : triggers) {
                lore.add(Text.component("&8• &c" + trigger.type() + " &7" + trigger.detail()));
            }
        }
        lore.add(Text.component("&7CPS: &f" + profile.cps(System.currentTimeMillis())
                + " &8| &7rot: &f" + Text.number(profile.rotation(), 1)));
        lore.add(Text.component("&8"));
        lore.add(Text.component("&aЛКМ &7— слежка &8| &eПКМ &7— телепорт"));
        lore.add(Text.component("&bShift+ЛКМ &7— CHEAT &8| &bShift+ПКМ &7— LEGIT"));
        lore.add(Text.component("&cQ &7— NVP ban &8| &dСКМ &7— инвентарь"));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.component(name));
        List<Component> components = new ArrayList<>();
        for (String line : lore) {
            components.add(Text.component(line));
        }
        meta.lore(components);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public void click(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof NvpMenuHolder holder)) {
            if (event.getInventory().getHolder() instanceof NvpInspectHolder) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player staff)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0) {
            return;
        }
        UUID targetId = holder.heads().get(slot);
        if (targetId != null) {
            Player target = Bukkit.getPlayer(targetId);
            if (target == null || !target.isOnline()) {
                Text.msg(staff, "&cИгрок уже вышел.");
                return;
            }
            ClickType click = event.getClick();
            if (click == ClickType.SHIFT_LEFT) {
                label(staff, target, 1);
                return;
            }
            if (click == ClickType.SHIFT_RIGHT) {
                label(staff, target, 0);
                return;
            }
            if (click == ClickType.DROP) {
                if (!staff.hasPermission("nvp.ban")) {
                    Text.msg(staff, "&cНет прав на бан.");
                    return;
                }
                staff.closeInventory();
                plugin.banService().nvpBan(target);
                return;
            }
            if (click == ClickType.MIDDLE) {
                inspect(staff, target);
                return;
            }
            if (click == ClickType.RIGHT) {
                staff.teleport(target.getLocation());
                Text.msg(staff, "&aТелепорт к &f" + target.getName());
                return;
            }
            if (click == ClickType.LEFT) {
                staff.closeInventory();
                plugin.follow().start(staff, target);
            }
            return;
        }
        switch (slot) {
            case 45 -> plugin.models().train(staff, plugin.config().epochs());
            case 46 -> plugin.holograms().toggle(staff);
            case 47 -> Text.msg(staff, "&7Сэмплов: &f" + plugin.models().sampleCount()
                    + " &8| &7модель: &f" + (plugin.models().model().trained() ? "да" : "нет"));
            case 48 -> refresh(holder);
            case 49 -> {
                double delta = event.getClick() == ClickType.RIGHT ? 0.1 : -0.1;
                double value = Math.max(50.0, Math.min(99.99, plugin.config().autoBanThreshold() + delta));
                plugin.config().autoBanThreshold(value);
                Text.msg(staff, "&7Порог автобана: &f" + Text.number(value, 2) + "%");
                refresh(holder);
            }
            case 50 -> {
                plugin.follow().stop(staff);
                staff.closeInventory();
            }
            case 53 -> staff.closeInventory();
            default -> {
            }
        }
    }

    private void label(Player staff, Player target, int label) {
        PlayerProfile profile = plugin.profiles().get(target);
        int count = Math.min(32, profile.sampleCount());
        if (count == 0) {
            Text.msg(staff, "&cУ игрока ещё нет сэмплов боя.");
            return;
        }
        plugin.models().label(profile, label, count);
        Text.msg(staff, "&aДобавлено &f" + count + " &aсэмплов как &f" + (label == 1 ? "CHEAT" : "LEGIT") + "&a.");
        NvpMenuHolder holder = open.get(staff.getUniqueId());
        if (holder != null) {
            refresh(holder);
        }
    }

    public void inspect(Player staff, Player target) {
        if (!plugin.config().moderationInspect()) {
            Text.msg(staff, "&cИнспект выключен.");
            return;
        }
        NvpInspectHolder holder = new NvpInspectHolder(target.getUniqueId());
        Inventory readOnly = Bukkit.createInventory(holder, 54, Text.component("&8Инвентарь: " + target.getName()));
        holder.inventory(readOnly);
        ItemStack[] contents = target.getInventory().getContents();
        for (int i = 0; i < Math.min(36, contents.length); i++) {
            if (contents[i] != null) {
                readOnly.setItem(i, contents[i].clone());
            }
        }
        readOnly.setItem(36, target.getInventory().getHelmet());
        readOnly.setItem(37, target.getInventory().getChestplate());
        readOnly.setItem(38, target.getInventory().getLeggings());
        readOnly.setItem(39, target.getInventory().getBoots());
        readOnly.setItem(40, target.getInventory().getItemInOffHand());
        staff.openInventory(readOnly);
    }

    public void remove(Player player) {
        open.remove(player.getUniqueId());
    }
}
