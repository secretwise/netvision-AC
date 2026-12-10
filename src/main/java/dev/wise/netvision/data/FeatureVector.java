package dev.wise.netvision.data;

import java.util.Arrays;

public final class FeatureVector {
    public static final int SIZE = 14;

    private final double[] values;

    public FeatureVector(double[] values) {
        if (values.length != SIZE) {
            throw new IllegalArgumentException("Expected " + SIZE + " features, got " + values.length);
        }
        this.values = values.clone();
    }

    public static FeatureVector of(double... values) {
        return new FeatureVector(values);
    }

    public double get(int index) {
        return values[index];
    }

    public double[] copy() {
        return values.clone();
    }

    @Override
    public String toString() {
        return Arrays.toString(values);
    }
}
