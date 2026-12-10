package dev.wise.netvision.ban;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.config.Config;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class NvpBanAnimation extends BukkitRunnable {
    private enum Style {
        SNAP, RUSH, SPIRAL, DRAG
    }

    private static final Style[] STYLES = Style.values();

    private final NetVisionPlugin plugin;
    private final UUID targetId;
    private final String targetName;
    private final Config config;
    private final Random random = new Random();
    private final Style style;
    private final int duration;
    private final float pitch;
    private final List<StashedItem> stashed = new ArrayList<>();
    private final List<Item> dropped = new ArrayList<>();
    private final boolean wasInvulnerable;
    private int tick;
    private int dropCursor;

    public NvpBanAnimation(NetVisionPlugin plugin, Player target) {
        this.plugin = plugin;
        this.targetId = target.getUniqueId();
        this.targetName = target.getName();
        this.config = plugin.config();
        this.style = STYLES[random.nextInt(STYLES.length)];
        this.duration = pickDuration(config, style, random);
        this.pitch = 0.85F + random.nextFloat() * 0.4F;
        this.wasInvulnerable = target.isInvulnerable();
    }

    private static int pickDuration(Config config, Style style, Random random) {
        int quick = Math.max(40, config.quickTicks());
        int normal = Math.max(quick + 20, config.animationTicks());
        int longRun = Math.max(normal + 20, config.longTicks());
        int min;
        int max;
        switch (style) {
            case SNAP -> {
                min = quick - 8;
                max = quick + 12;
            }
            case RUSH -> {
                min = quick + 5;
                max = normal - 10;
            }
            case SPIRAL -> {
                min = normal - 12;
                max = normal + 12;
            }
            default -> {
                min = longRun - 15;
                max = longRun + 20;
            }
        }
        min = Math.max(35, min);
        max = Math.max(min + 1, max);
        return min + random.nextInt(max - min + 1);
    }

    public int durationTicks() {
        return duration;
    }

    @Override
    public void run() {
        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            cleanup();
            plugin.banService().execute(targetName, config.nvpBanCommand(), config.nvpBanReason(), "NVP");
            cancel();
            return;
        }
        if (tick >= duration) {
            finish(target);
            cancel();
            return;
        }
        if (tick == 0) {
            start(target);
        }

        motion(target);
        switch (style) {
            case SNAP -> snap(target);
            case RUSH -> rush(target);
            case SPIRAL -> spiralPhase(target);
            case DRAG -> drag(target);
        }
        dropPhase(target);

        if (tick % 5 == 0 && !dropped.isEmpty()) {
            Item item = dropped.get(random.nextInt(dropped.size()));
            if (item.isValid()) {
                item.setVelocity(item.getVelocity().add(new Vector(
                        (random.nextDouble() - 0.5) * 0.02,
                        0.01 + random.nextDouble() * 0.02,
                        (random.nextDouble() - 0.5) * 0.02
                )));
            }
        }
        tick++;
    }

    private void start(Player target) {
        if (config.banInvulnerable()) {
            target.setInvulnerable(true);
        }
        if (config.dropItems() && config.dropFromInventory()) {
            ItemStack[] contents = target.getInventory().getContents();
            for (int slot = 0; slot < contents.length && stashed.size() < config.maxDroppedItems(); slot++) {
                ItemStack stack = contents[slot];
                if (stack == null || stack.getType().isAir()) {
                    continue;
                }
                stashed.add(new StashedItem(slot, stack.clone()));
                target.getInventory().setItem(slot, null);
            }
        }
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0F, pitch);
        burst(target, Particle.CLOUD, 18, 0.7, 0.05);
    }

    private void motion(Player target) {
        switch (style) {
            case SNAP -> {
                if (tick == 0 || tick == duration / 3) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 14, 0, false, false, false));
                }
            }
            case RUSH -> {
                if (tick % 5 == 0) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 16, 1, false, false, false));
                }
                if (tick % 3 == 0) {
                    target.setVelocity(target.getVelocity().add(new Vector(
                            (random.nextDouble() - 0.5) * 0.12, 0.0, (random.nextDouble() - 0.5) * 0.12
                    )));
                }
            }
            case SPIRAL -> {
                if (tick % 10 == 0) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 34, tick > duration / 2 ? 1 : 0,
                            false, false, false));
                }
            }
            case DRAG -> {
                if (tick % 8 == 0) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 26, 0, false, false, false));
                }
                if (tick % 11 == 4) {
                    target.setVelocity(target.getVelocity().add(new Vector(0.0, -0.12, 0.0)));
                }
            }
        }
    }

    private void snap(Player target) {
        if (tick % 2 == 0) {
            burst(target, Particle.CRIT, 10, 0.9, 0.08);
            ring(target, 12, 0.9, Particle.FLAME, 0.01);
        }
        if (tick % 7 == 0) {
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDER_PEARL_THROW, SoundCategory.PLAYERS, 0.9F, pitch);
        }
    }

    private void rush(Player target) {
        if (tick % 2 == 0) {
            ring(target, 18, 1.4 + random.nextDouble() * 0.5, Particle.ELECTRIC_SPARK, 0.01);
        }
        if (tick % 4 == 0) {
            burst(target, Particle.CRIT, 6, 1.2, 0.12);
        }
        if (tick % 9 == 0) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.6F, pitch);
        }
    }

    private void spiralPhase(Player target) {
        if (tick % 3 == 0) {
            ring(target, 14, 1.2, tick < duration * 0.45 ? Particle.END_ROD : Particle.FLAME, 0.02);
        }
        if (tick % 5 == 0) {
            ring(target, 10, 2.0, Particle.ELECTRIC_SPARK, 0.01);
        }
        if (tick % 14 == 0) {
            target.getWorld().playSound(target.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.7F, pitch);
        }
    }

    private void drag(Player target) {
        boolean pause = tick % 29 >= 22;
        if (!pause && tick % 3 == 0) {
            ring(target, 9, 1.7, Particle.SOUL_FIRE_FLAME, 0.01);
            burst(target, Particle.PORTAL, 5, 1.1, 0.02);
        }
        if (tick % 17 == 0) {
            ring(target, 20, 2.4, Particle.CLOUD, 0.02);
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.6F, pitch);
        }
    }

    private void dropPhase(Player target) {
        if (!config.dropItems() || stashed.isEmpty() || dropCursor >= stashed.size()) {
            return;
        }
        int perTick;
        switch (style) {
            case SNAP -> perTick = tick < 12 ? 2 : 0;
            case RUSH -> perTick = tick < 16 ? 3 : 0;
            case SPIRAL -> perTick = tick % 3 == 0 ? 1 : 0;
            default -> perTick = tick % 7 == 0 ? 1 : 0;
        }
        for (int i = 0; i < perTick && dropCursor < stashed.size(); i++) {
            dropOne(target, stashed.get(dropCursor++).stack());
        }
    }

    private void dropOne(Player target, ItemStack stack) {
        if (dropped.size() >= config.maxDroppedItems()) {
            return;
        }
        Location origin = target.getLocation().clone().add(
                (random.nextDouble() - 0.5) * 0.6,
                1.1 + random.nextDouble() * 0.7,
                (random.nextDouble() - 0.5) * 0.6
        );
        Item item = target.getWorld().dropItem(origin, stack.clone());
        item.setPickupDelay(32767);
        item.setGlowing(true);
        double lift = switch (style) {
            case SNAP, RUSH -> 0.45 + random.nextDouble() * 0.7;
            case SPIRAL -> 0.25 + random.nextDouble() * 0.5;
            default -> 0.12 + random.nextDouble() * 0.3;
        };
        double spread = switch (style) {
            case SNAP, RUSH -> 1.1;
            case SPIRAL -> 0.7;
            default -> 0.4;
        };
        item.setVelocity(new Vector(
                (random.nextDouble() - 0.5) * spread,
                lift,
                (random.nextDouble() - 0.5) * spread
        ));
        dropped.add(item);
    }

    private void burst(Player target, Particle particle, int count, double radius, double extra) {
        Location base = target.getLocation().add(0, 1.0, 0);
        target.getWorld().spawnParticle(particle, base, count, radius, radius, radius, extra);
    }

    private void ring(Player target, int points, double radius, Particle particle, double extra) {
        Location base = target.getLocation().add(0, 1.0, 0);
        double spin = tick * (style == Style.RUSH ? 27.0 : 13.0);
        for (int i = 0; i < points; i++) {
            double angle = Math.toRadians(spin + i * (360.0 / points));
            double wobble = Math.sin((tick + i) * 0.21) * 0.22;
            double x = Math.cos(angle) * (radius + wobble);
            double z = Math.sin(angle) * (radius + wobble);
            double y = ((tick * 0.03 + i * 0.07) % 1.9) - 0.35;
            base.getWorld().spawnParticle(particle, base.clone().add(x, y, z), 1, 0.0, 0.0, 0.0, extra);
        }
    }

    private void finish(Player target) {
        Location location = target.getLocation();
        cleanup();
        target.removePotionEffect(PotionEffectType.LEVITATION);
        if (config.banInvulnerable()) {
            target.setInvulnerable(wasInvulnerable);
        }
        switch (style) {
            case SNAP -> {
                target.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.8F, pitch);
                burst(target, Particle.FLAME, 30, 1.4, 0.08);
            }
            case RUSH -> {
                target.getWorld().playSound(location, Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 1.0F, pitch * 0.8F);
                burst(target, Particle.CRIT, 24, 1.3, 0.1);
            }
            case SPIRAL -> {
                target.getWorld().playSound(location, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 1.0F, pitch);
                target.getWorld().strikeLightningEffect(location);
            }
            case DRAG -> {
                target.getWorld().strikeLightningEffect(location);
                target.getWorld().playSound(location, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.7F, pitch * 0.7F);
                burst(target, Particle.CLOUD, 26, 1.8, 0.04);
            }
        }
        plugin.banService().showTitles(target);
        plugin.banService().execute(target, config.nvpBanCommand(), config.nvpBanReason(), "NVP2805");
    }

    private void cleanup() {
        for (Item item : dropped) {
            if (item.isValid()) {
                item.remove();
            }
        }
        dropped.clear();
    }

    private void restore(Player target) {
        if (target == null || !target.isOnline()) {
            return;
        }
        for (StashedItem entry : stashed) {
            ItemStack slot = target.getInventory().getItem(entry.slot());
            if (slot == null || slot.getType().isAir()) {
                target.getInventory().setItem(entry.slot(), entry.stack().clone());
            } else {
                target.getInventory().addItem(entry.stack().clone());
            }
        }
        stashed.clear();
    }

    public void abort(Player target) {
        cleanup();
        restore(target);
        if (target != null && target.isOnline()) {
            target.removePotionEffect(PotionEffectType.LEVITATION);
            if (config.banInvulnerable()) {
                target.setInvulnerable(wasInvulnerable);
            }
        }
        cancel();
    }

    private record StashedItem(int slot, ItemStack stack) {
    }
}
