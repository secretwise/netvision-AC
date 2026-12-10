package dev.wise.netvision.data;

public record Trigger(long time, String type, String detail, double severity) {
}
