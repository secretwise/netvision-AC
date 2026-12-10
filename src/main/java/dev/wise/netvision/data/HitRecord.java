package dev.wise.netvision.data;

public record HitRecord(long time, String target, double reach, double aimAngle, double cps, double rotation, int multi) {
}
