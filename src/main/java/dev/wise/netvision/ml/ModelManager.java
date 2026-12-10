package dev.wise.netvision.ml;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.wise.netvision.NetVisionPlugin;
import dev.wise.netvision.config.Config;
import dev.wise.netvision.data.FeatureVector;
import dev.wise.netvision.data.PlayerProfile;
import dev.wise.netvision.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ModelManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final NetVisionPlugin plugin;
    private final File modelFile;
    private final File samplesFile;
    private final List<LabeledSample> samples = new ArrayList<>();
    private final AtomicBoolean training = new AtomicBoolean(false);
    private final AtomicBoolean saving = new AtomicBoolean(false);
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private volatile LogisticModel model = LogisticModel.untrained();

    public ModelManager(NetVisionPlugin plugin, Config config) {
        this.plugin = plugin;
        this.modelFile = new File(plugin.getDataFolder(), config.modelFile());
        this.samplesFile = new File(plugin.getDataFolder(), config.samplesFile());
        load();
    }

    public LogisticModel model() {
        return model;
    }

    public int sampleCount() {
        synchronized (samples) {
            return samples.size();
        }
    }

    public boolean training() {
        return training.get();
    }

    public void label(PlayerProfile profile, int label, int count) {
        List<FeatureVector> recent = profile.recentSamples(count);
        if (recent.isEmpty()) {
            return;
        }
        for (FeatureVector vector : recent) {
            addSample(vector, label, profile.name());
        }
        saveSamplesAsync();
    }

    public void addSample(FeatureVector vector, int label, String playerName) {
        synchronized (samples) {
            samples.add(new LabeledSample(vector.copy(), label, playerName, System.currentTimeMillis()));
            int max = plugin.config().maxSamples();
            while (samples.size() > max) {
                samples.remove(0);
            }
        }
    }

    public void train(CommandSender sender, int epochs) {
        if (!training.compareAndSet(false, true)) {
            Text.msg(sender, "&cМодель уже обучается.");
            return;
        }
        List<LabeledSample> snapshot;
        synchronized (samples) {
            snapshot = new ArrayList<>(samples);
        }
        if (snapshot.size() < plugin.config().minTrainingSamples()) {
            training.set(false);
            Text.msg(sender, "&cМало сэмплов: &f" + snapshot.size() + "&c. Нужно минимум &f" + plugin.config().minTrainingSamples() + "&c.");
            return;
        }
        int positive = 0;
        int negative = 0;
        for (LabeledSample sample : snapshot) {
            if (sample.label() == 1) {
                positive++;
            } else {
                negative++;
            }
        }
        if (positive == 0 || negative == 0) {
            training.set(false);
            Text.msg(sender, "&cНужны сэмплы обоих классов: cheat и legit.");
            return;
        }
        Text.msg(sender, "&7Обучение запущено: &f" + snapshot.size() + " &7сэмплов, &f" + epochs + " &7эпох.");
        double learningRate = plugin.config().learningRate();
        double l2 = plugin.config().l2();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                LogisticModel trained = trainInternal(snapshot, epochs, learningRate, l2);
                model = trained;
                saveModelNow(trained.data());
                Bukkit.getScheduler().runTask(plugin, () -> Text.msg(sender,
                        "&aМодель обучена. &7accuracy=&f" + Text.number(trained.accuracy() * 100.0, 2)
                                + "% &7loss=&f" + Text.number(trained.loss(), 4)
                                + " &7samples=&f" + trained.samples()));
            } catch (Exception exception) {
                plugin.getLogger().warning("Model training failed: " + exception.getMessage());
                Bukkit.getScheduler().runTask(plugin, () -> Text.msg(sender, "&cОшибка обучения: &f" + exception.getMessage()));
            } finally {
                training.set(false);
            }
        });
    }

    private LogisticModel trainInternal(List<LabeledSample> source, int epochs, double learningRate, double l2) {
        List<LabeledSample> trainingData = new ArrayList<>(source);
        Collections.shuffle(trainingData, new Random(2805L));
        int split = Math.max(1, (int) (trainingData.size() * 0.8));
        if (split >= trainingData.size()) {
            split = trainingData.size() - 1;
        }
        List<LabeledSample> train = trainingData.subList(0, split);
        List<LabeledSample> test = trainingData.subList(split, trainingData.size());

        double[] means = new double[FeatureVector.SIZE];
        double[] stds = new double[FeatureVector.SIZE];
        for (LabeledSample sample : train) {
            for (int i = 0; i < FeatureVector.SIZE; i++) {
                means[i] += sample.features()[i];
            }
        }
        for (int i = 0; i < FeatureVector.SIZE; i++) {
            means[i] /= train.size();
        }
        for (LabeledSample sample : train) {
            for (int i = 0; i < FeatureVector.SIZE; i++) {
                double diff = sample.features()[i] - means[i];
                stds[i] += diff * diff;
            }
        }
        for (int i = 0; i < FeatureVector.SIZE; i++) {
            stds[i] = Math.sqrt(stds[i] / train.size());
            if (stds[i] < 0.000001) {
                stds[i] = 1.0;
            }
        }

        int positive = 0;
        for (LabeledSample sample : train) {
            if (sample.label() == 1) {
                positive++;
            }
        }
        int negative = train.size() - positive;
        double positiveWeight = Math.min(6.0, train.size() / (2.0 * Math.max(1, positive)));
        double negativeWeight = Math.min(6.0, train.size() / (2.0 * Math.max(1, negative)));

        double[] weights = new double[FeatureVector.SIZE];
        double bias = 0.0;
        for (int epoch = 0; epoch < epochs; epoch++) {
            double rate = learningRate / (1.0 + epoch * 0.01);
            for (LabeledSample sample : train) {
                double z = bias;
                for (int i = 0; i < FeatureVector.SIZE; i++) {
                    z += weights[i] * ((sample.features()[i] - means[i]) / stds[i]);
                }
                double prediction = LogisticModel.sigmoid(z);
                double weight = sample.label() == 1 ? positiveWeight : negativeWeight;
                double error = (prediction - sample.label()) * weight;
                bias -= rate * error;
                for (int i = 0; i < FeatureVector.SIZE; i++) {
                    double normalized = (sample.features()[i] - means[i]) / stds[i];
                    weights[i] -= rate * (error * normalized + l2 * weights[i]);
                }
            }
        }

        double loss = 0.0;
        int correct = 0;
        for (LabeledSample sample : test) {
            double z = bias;
            for (int i = 0; i < FeatureVector.SIZE; i++) {
                z += weights[i] * ((sample.features()[i] - means[i]) / stds[i]);
            }
            double prediction = LogisticModel.sigmoid(z);
            double clipped = Math.max(0.000001, Math.min(0.999999, prediction));
            loss -= sample.label() == 1 ? Math.log(clipped) : Math.log(1.0 - clipped);
            if ((prediction >= 0.5 ? 1 : 0) == sample.label()) {
                correct++;
            }
        }
        loss /= Math.max(1, test.size());

        ModelData data = new ModelData();
        data.trained = true;
        data.weights = weights;
        data.bias = bias;
        data.means = means;
        data.stds = stds;
        data.samples = source.size();
        data.accuracy = test.isEmpty() ? 0.0 : correct / (double) test.size();
        data.loss = loss;
        data.trainedAt = System.currentTimeMillis();
        return new LogisticModel(data);
    }

    public void load() {
        try {
            if (modelFile.exists()) {
                try (Reader reader = Files.newBufferedReader(modelFile.toPath(), StandardCharsets.UTF_8)) {
                    ModelData data = GSON.fromJson(reader, ModelData.class);
                    if (data != null) {
                        model = new LogisticModel(data);
                    }
                }
            }
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not load model: " + exception.getMessage());
        }
        try {
            if (samplesFile.exists()) {
                try (Reader reader = Files.newBufferedReader(samplesFile.toPath(), StandardCharsets.UTF_8)) {
                    SampleFile data = GSON.fromJson(reader, SampleFile.class);
                    if (data != null && data.samples != null) {
                        synchronized (samples) {
                            samples.clear();
                            for (SampleEntry entry : data.samples) {
                                if (entry.features != null && entry.features.length == FeatureVector.SIZE) {
                                    samples.add(new LabeledSample(entry.features, entry.label, entry.player, entry.time));
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not load samples: " + exception.getMessage());
        }
    }

    public void saveSamplesAsync() {
        dirty.set(true);
        if (!saving.compareAndSet(false, true)) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                while (dirty.getAndSet(false)) {
                    List<LabeledSample> copy;
                    synchronized (samples) {
                        copy = new ArrayList<>(samples);
                    }
                    saveSamples(copy);
                }
            } finally {
                saving.set(false);
            }
        });
    }

    public void saveSamplesNow() {
        List<LabeledSample> copy;
        synchronized (samples) {
            copy = new ArrayList<>(samples);
        }
        saveSamples(copy);
    }

    private void saveSamples(List<LabeledSample> copy) {
        try {
            Files.createDirectories(plugin.getDataFolder().toPath());
            SampleFile file = new SampleFile();
            file.samples = new ArrayList<>();
            for (LabeledSample sample : copy) {
                SampleEntry entry = new SampleEntry();
                entry.features = sample.features();
                entry.label = sample.label();
                entry.player = sample.player();
                entry.time = sample.time();
                file.samples.add(entry);
            }
            try (Writer writer = Files.newBufferedWriter(samplesFile.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(file, writer);
            }
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not save samples: " + exception.getMessage());
        }
    }

    public void saveModelNow(ModelData data) {
        try {
            Files.createDirectories(plugin.getDataFolder().toPath());
            try (Writer writer = Files.newBufferedWriter(modelFile.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not save model: " + exception.getMessage());
        }
    }

    private static final class SampleFile {
        private List<SampleEntry> samples = new ArrayList<>();
    }

    private static final class SampleEntry {
        private double[] features;
        private int label;
        private String player;
        private long time;
    }
}

