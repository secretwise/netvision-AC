package dev.wise.netvision.data;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerProfile {
    private final UUID uuid;
    private String name;
    private final Deque<Long> swings = new ArrayDeque<>();
    private final Deque<Long> attacks = new ArrayDeque<>();
    private final Deque<Long> intervals = new ArrayDeque<>();
    private final Map<UUID, Long> targetTimes = new HashMap<>();
    private final Deque<Trigger> triggers = new ArrayDeque<>();
    private final Deque<FeatureVector> samples = new ArrayDeque<>();
    private final Deque<HitRecord> hits = new ArrayDeque<>();

    private long lastAttack;
    private long lastMove;
    private float lastYaw;
    private float lastPitch;
    private double rotation;
    private double movement;
    private double risk;
    private double heuristic;
    private double mlProbability = 0.5;
    private int totalHits;
    private int totalTriggers;
    private boolean banned;
    private boolean frozen;
    private String lastHit = "нет";
    private long lastHitTime;
    private long joinedAt = System.currentTimeMillis();
    private long lastSeen = System.currentTimeMillis();

    public PlayerProfile(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void name(String name) {
        this.name = name;
    }

    public void swing(long now) {
        lastSeen = now;
        swings.addLast(now);
        prune(swings, now - 5000L);
    }

    public long intervalTo(long now) {
        return lastAttack == 0L ? 0L : Math.max(0L, now - lastAttack);
    }

    public void attack(long now) {
        lastSeen = now;
        long interval = intervalTo(now);
        if (interval > 0L && interval < 5000L) {
            intervals.addLast(interval);
            while (intervals.size() > 12) {
                intervals.removeFirst();
            }
        }
        attacks.addLast(now);
        prune(attacks, now - 1000L);
        lastAttack = now;
        totalHits++;
    }

    public int cps(long now) {
        prune(attacks, now - 1000L);
        return attacks.size();
    }

    public double intervalStd() {
        if (intervals.size() < 2) {
            return 0.0;
        }
        double sum = 0.0;
        for (long value : intervals) {
            sum += value;
        }
        double mean = sum / intervals.size();
        double variance = 0.0;
        for (long value : intervals) {
            double diff = value - mean;
            variance += diff * diff;
        }
        return Math.sqrt(variance / intervals.size());
    }

    public double accuracy(long now) {
        prune(swings, now - 5000L);
        prune(attacks, now - 5000L);
        if (swings.isEmpty()) {
            return 0.0;
        }
        return Math.min(1.0, attacks.size() / (double) swings.size());
    }

    public int multiTargets(UUID target, long now, long window) {
        targetTimes.entrySet().removeIf(entry -> now - entry.getValue() > window);
        targetTimes.put(target, now);
        return targetTimes.size();
    }

    public void movement(float yaw, float pitch, double moved, long now) {
        if (lastMove == 0L) {
            lastYaw = yaw;
            lastPitch = pitch;
            lastMove = now;
            return;
        }
        double yawDelta = Math.abs(angleDifference(yaw, lastYaw));
        double pitchDelta = Math.abs(pitch - lastPitch);
        rotation = Math.min(180.0, yawDelta + pitchDelta * 0.5);
        movement = moved;
        lastYaw = yaw;
        lastPitch = pitch;
        lastMove = now;
        lastSeen = now;
    }

    private static double angleDifference(float a, float b) {
        double diff = (a - b) % 360.0;
        if (diff > 180.0) {
            diff -= 360.0;
        }
        if (diff < -180.0) {
            diff += 360.0;
        }
        return diff;
    }

    private static void prune(Deque<Long> deque, long threshold) {
        while (!deque.isEmpty() && deque.peekFirst() < threshold) {
            deque.removeFirst();
        }
    }

    public void addTrigger(Trigger trigger) {
        triggers.addLast(trigger);
        while (triggers.size() > 20) {
            triggers.removeFirst();
        }
        totalTriggers++;
    }

    public List<Trigger> recentTriggers(int limit) {
        List<Trigger> list = new ArrayList<>(triggers);
        Collections.reverse(list);
        return list.subList(0, Math.min(limit, list.size()));
    }

    public Trigger lastTrigger() {
        return triggers.peekLast();
    }

    public void addSample(FeatureVector vector, int max) {
        samples.addLast(vector);
        while (samples.size() > max) {
            samples.removeFirst();
        }
    }

    public List<FeatureVector> recentSamples(int limit) {
        List<FeatureVector> list = new ArrayList<>(samples);
        if (list.size() > limit) {
            list = list.subList(list.size() - limit, list.size());
        }
        return list;
    }

    public int sampleCount() {
        return samples.size();
    }

    public void addHit(HitRecord hit) {
        hits.addLast(hit);
        while (hits.size() > 10) {
            hits.removeFirst();
        }
    }

    public List<HitRecord> recentHits(int limit) {
        List<HitRecord> list = new ArrayList<>(hits);
        Collections.reverse(list);
        return list.subList(0, Math.min(limit, list.size()));
    }

    public void updateRisk(double heuristic, double mlProbability, double combined) {
        this.heuristic = heuristic;
        this.mlProbability = mlProbability;
        double target = Math.max(0.0, Math.min(100.0, combined * 100.0));
        this.risk = this.risk <= 0.0 ? target : this.risk * 0.72 + target * 0.28;
        if (this.risk < 0.5) {
            this.risk = 0.0;
        }
        lastSeen = System.currentTimeMillis();
    }

    public void decayRisk() {
        if (risk > 0.0) {
            risk *= 0.995;
            if (risk < 0.5) {
                risk = 0.0;
            }
        }
    }

    public void resetRisk() {
        risk = 0.0;
        heuristic = 0.0;
        mlProbability = 0.5;
        totalHits = 0;
        totalTriggers = 0;
        triggers.clear();
        hits.clear();
        samples.clear();
        attacks.clear();
        intervals.clear();
        swings.clear();
        targetTimes.clear();
        lastAttack = 0L;
    }

    public double risk() {
        return risk;
    }

    public double heuristic() {
        return heuristic;
    }

    public double mlProbability() {
        return mlProbability;
    }

    public double rotation() {
        return rotation;
    }

    public double movement() {
        return movement;
    }

    public int totalHits() {
        return totalHits;
    }

    public int totalTriggers() {
        return totalTriggers;
    }

    public boolean banned() {
        return banned;
    }

    public void banned(boolean banned) {
        this.banned = banned;
    }

    public boolean frozen() {
        return frozen;
    }

    public void frozen(boolean frozen) {
        this.frozen = frozen;
    }

    public String lastHit() {
        return lastHit;
    }

    public void lastHit(String lastHit, long time) {
        this.lastHit = lastHit;
        this.lastHitTime = time;
    }

    public long lastHitTime() {
        return lastHitTime;
    }

    public long joinedAt() {
        return joinedAt;
    }

    public long lastSeen() {
        return lastSeen;
    }
}
