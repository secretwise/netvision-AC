package dev.wise.netvision.ml;

import dev.wise.netvision.data.FeatureVector;

public final class LogisticModel {
    private final ModelData data;

    public LogisticModel(ModelData data) {
        this.data = data;
        ensureLengths(this.data);
    }

    public static LogisticModel untrained() {
        return new LogisticModel(new ModelData());
    }

    private static void ensureLengths(ModelData data) {
        if (data.weights == null || data.weights.length != FeatureVector.SIZE) {
            data.weights = new double[FeatureVector.SIZE];
        }
        if (data.means == null || data.means.length != FeatureVector.SIZE) {
            data.means = new double[FeatureVector.SIZE];
        }
        if (data.stds == null || data.stds.length != FeatureVector.SIZE) {
            data.stds = new double[FeatureVector.SIZE];
            java.util.Arrays.fill(data.stds, 1.0);
        }
    }

    public double predict(FeatureVector vector) {
        if (!data.trained) {
            return 0.5;
        }
        double z = data.bias;
        for (int i = 0; i < FeatureVector.SIZE; i++) {
            double std = data.stds[i] == 0.0 ? 1.0 : data.stds[i];
            z += data.weights[i] * ((vector.get(i) - data.means[i]) / std);
        }
        return sigmoid(z);
    }

    public static double sigmoid(double value) {
        if (value >= 0.0) {
            double exp = Math.exp(-value);
            return 1.0 / (1.0 + exp);
        }
        double exp = Math.exp(value);
        return exp / (1.0 + exp);
    }

    public boolean trained() {
        return data.trained;
    }

    public int samples() {
        return data.samples;
    }

    public double accuracy() {
        return data.accuracy;
    }

    public double loss() {
        return data.loss;
    }

    public long trainedAt() {
        return data.trainedAt;
    }

    public double[] weights() {
        return data.weights.clone();
    }

    public ModelData data() {
        return data;
    }
}
