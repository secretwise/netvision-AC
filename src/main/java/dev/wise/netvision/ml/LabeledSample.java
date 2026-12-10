package dev.wise.netvision.ml;

public record LabeledSample(double[] features, int label, String player, long time) {
}
