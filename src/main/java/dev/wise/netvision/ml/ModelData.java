package dev.wise.netvision.ml;

import dev.wise.netvision.data.FeatureVector;

public final class ModelData {
    public int version = 1;
    public boolean trained;
    public double[] weights = new double[FeatureVector.SIZE];
    public double bias;
    public double[] means = new double[FeatureVector.SIZE];
    public double[] stds = new double[FeatureVector.SIZE];
    public int samples;
    public double accuracy;
    public double loss;
    public long trainedAt;
}
