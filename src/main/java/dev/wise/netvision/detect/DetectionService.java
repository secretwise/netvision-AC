package dev.wise.netvision.detect;

import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.data.FeatureVector;
import dev.wise.netvision.data.HitRecord;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.ml.LogisticModel;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class DetectionService {
    private final NetVisionPlugin plugin;

    public DetectionService(NetVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public void swing(Player player) {
        if (player.hasPermission("nvp.bypass") || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        plugin.profiles().get(player).swing(System.currentTimeMillis());
    }

    public void hit(Player attacker, LivingEntity victim) {
        if (attacker.hasPermission("nvp.bypass") || attacker.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        long now = System.currentTimeMillis();
        PlayerProfile profile = plugin.profiles().get(attacker);
        double reach = reach(attacker, victim);
        double aimAngle = aimAngle(attacker, victim);
        long interval = profile.intervalTo(now);
        int cps = profile.cps(now);
        double intervalStd = profile.intervalStd();
        double accuracy = profile.accuracy(now);
        double rotation = profile.rotation();
        double movement = profile.movement();
        int multi = profile.multiTargets(victim.getUniqueId(), now, plugin.config().multiTargetWindowMs());
        boolean inventoryOpen = isInventoryOpen(attacker);
        double targetDistance = attacker.getEyeLocation().distance(victim.getEyeLocation());

        profile.attack(now);
        FeatureVector vector = FeatureVector.of(
                reach,
                aimAngle,
                cps,
                intervalStd,
                rotation,
                movement,
                accuracy,
                multi,
                interval,
                attacker.isSprinting() ? 1.0 : 0.0,
                attacker.isOnGround() ? 1.0 : 0.0,
                targetDistance,
                victim.getHealth() / Math.max(1.0, victim.getMaxHealth()),
                Math.min(1.0, attacker.getPing() / 200.0)
        );

        double heuristic = heuristic(reach, aimAngle, cps, intervalStd, rotation, multi, accuracy, inventoryOpen);
        LogisticModel model = plugin.models().model();
        boolean trained = model.trained() && plugin.config().mlEnabled();
        double ml = trained ? model.predict(vector) : 0.5;
        double combined = trained
                ? plugin.config().heuristicWeight() * heuristic + plugin.config().modelWeight() * ml
                : heuristic;
        profile.updateRisk(heuristic, ml, combined);
        profile.addSample(vector, plugin.config().maxProfileSamples());
        plugin.record().hit(attacker, vector);
        profile.lastHit("reach " + Text.number(reach, 2) + " / aim " + Text.number(aimAngle, 1)
                + " / cps " + cps + " / rot " + Text.number(rotation, 1), now);
        profile.addHit(new HitRecord(now, victim.getName(), reach, aimAngle, cps, rotation, multi));

        if (reach > plugin.config().reachThreshold()) {
            plugin.logs().trigger(profile, "REACH", Text.number(reach, 2) + " > " + Text.number(plugin.config().reachThreshold(), 2), 0.8);
        }
        if (aimAngle < plugin.config().aimAngleThreshold() && (rotation > plugin.config().rotationThreshold() || multi > 1)) {
            plugin.logs().trigger(profile, "KILLAURA",
                    "aim " + Text.number(aimAngle, 1) + "° / rot " + Text.number(rotation, 1) + "°", 0.95);
        }
        if (multi > 1) {
            plugin.logs().trigger(profile, "MULTI-AURA", multi + " targets", 0.9);
        }
        if (cps >= plugin.config().cpsThreshold() && intervalStd < plugin.config().intervalStdThreshold()) {
            plugin.logs().trigger(profile, "AUTOCLICKER",
                    "cps " + cps + " / std " + Text.number(intervalStd, 1) + "ms", 0.85);
        }
        if (rotation > plugin.config().rotationThreshold()) {
            plugin.logs().trigger(profile, "ROTATION", Text.number(rotation, 1) + "°", 0.65);
        }
        if (inventoryOpen) {
            plugin.logs().trigger(profile, "INVENTORY", "атака с открытым инвентарём", 0.7);
        }

        if (plugin.config().autoBan()
                && trained
                && !profile.banned()
                && profile.totalHits() >= plugin.config().minHits()
                && profile.mlProbability() * 100.0 >= plugin.config().autoBanThreshold()) {
            plugin.banService().autoBan(attacker, Text.number(profile.mlProbability() * 100.0, 2) + "%");
        }
    }

    private boolean isInventoryOpen(Player player) {
        InventoryType type = player.getOpenInventory().getTopInventory().getType();
        return type != InventoryType.CRAFTING && type != InventoryType.CREATIVE;
    }

    private double reach(Player attacker, LivingEntity target) {
        Location eye = attacker.getEyeLocation();
        BoundingBox box = target.getBoundingBox().expand(0.06);
        double dx = Math.max(box.getMinX() - eye.getX(), Math.max(0.0, eye.getX() - box.getMaxX()));
        double dy = Math.max(box.getMinY() - eye.getY(), Math.max(0.0, eye.getY() - box.getMaxY()));
        double dz = Math.max(box.getMinZ() - eye.getZ(), Math.max(0.0, eye.getZ() - box.getMaxZ()));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private double aimAngle(Player attacker, LivingEntity target) {
        Vector direction = attacker.getEyeLocation().getDirection();
        Vector toTarget = target.getEyeLocation().toVector().subtract(attacker.getEyeLocation().toVector());
        if (toTarget.lengthSquared() < 0.0001) {
            return 0.0;
        }
        double angle = direction.angle(toTarget) * 180.0 / Math.PI;
        return Math.min(180.0, angle);
    }

    private double heuristic(double reach, double aimAngle, int cps, double intervalStd,
                             double rotation, int multi, double accuracy, boolean inventoryOpen) {
        double reachScore = clamp((reach - 3.0) / 1.5);
        double aimScore = clamp((10.0 - aimAngle) / 10.0);
        double cpsScore = clamp((cps - 8.0) / 14.0);
        double rotationScore = clamp((rotation - 20.0) / 70.0);
        double multiScore = multi > 1 ? 1.0 : 0.0;
        double intervalScore = cps > 12 && intervalStd < 30.0 ? clamp((30.0 - intervalStd) / 30.0) : 0.0;
        double accuracyScore = accuracy > 0.85 && cps > 10 ? clamp((accuracy - 0.85) / 0.15) : 0.0;
        double inventoryScore = inventoryOpen ? 1.0 : 0.0;
        double auraScore = aimScore * Math.max(rotationScore, multiScore);

        return clamp(0.26 * reachScore
                + 0.14 * aimScore
                + 0.20 * cpsScore
                + 0.11 * rotationScore
                + 0.12 * multiScore
                + 0.07 * intervalScore
                + 0.04 * accuracyScore
                + 0.03 * inventoryScore
                + 0.03 * auraScore);
    }

    private double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
