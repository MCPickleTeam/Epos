package net.picklejar.ignemadferrum.common.worldgen;

public final class ParamField {
    public static final int BLOCK_SAMPLE_STEP = 16;
    public static final int RUN = 8;
    private static final int RUN_BLOCKS = RUN * BLOCK_SAMPLE_STEP;

    private ParamField() {
    }

    public static double sample(double pixelX, double pixelZ, int radiusPixels, PixelSampler sampler) {
        return sampleProfile(pixelX, pixelZ, radiusPixels,
                (x, z) -> Sample.single(sampler.sample(x, z), 1.0, 2.0)).value(0);
    }

    public static Sample sampleProfile(double pixelX, double pixelZ, int radiusPixels, PixelProfileSampler sampler) {
        if (radiusPixels < 1) {
            throw new IllegalArgumentException("radiusPixels must be positive");
        }

        int minX = (int) Math.floor(pixelX) - radiusPixels;
        int maxX = (int) Math.ceil(pixelX) + radiusPixels;
        int minZ = (int) Math.floor(pixelZ) - radiusPixels;
        int maxZ = (int) Math.ceil(pixelZ) + radiusPixels;
        Sample first = null;
        double[] weightedValues = null;
        double totalWeight = 0.0;

        for (int z = minZ; z <= maxZ; z++) {
            double zWeight = pixelWeight(pixelZ - z, radiusPixels);
            if (zWeight == 0.0) {
                continue;
            }
            for (int x = minX; x <= maxX; x++) {
                double weight = pixelWeight(pixelX - x, radiusPixels) * zWeight;
                if (weight == 0.0) {
                    continue;
                }
                Sample sample = sampler.sample(x, z);
                if (first == null) {
                    first = sample;
                    weightedValues = new double[sample.size()];
                }
                requireSameSize(sample, weightedValues.length);
                for (int index = 0; index < weightedValues.length; index++) {
                    weightedValues[index] += sample.value(index) * weight;
                }
                totalWeight += weight;
            }
        }

        if (first == null) {
            throw new IllegalStateException("No profile samples fall within the requested radius");
        }
        for (int index = 0; index < weightedValues.length; index++) {
            weightedValues[index] /= totalWeight;
        }
        return new Sample(weightedValues, first.transitionRadius(), first.transitionFalloff());
    }

    public static Sample sampleProfileInBlocks(int blockX, int blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        return sampleProfileInBlocks((double) blockX, blockZ, radiusBlocks, seed, sampler);
    }

    public static Sample sampleProfileInBlocks(double blockX, double blockZ, int radiusBlocks, long seed,
                                               ProfileSampler sampler) {
        Sample center = sampler.sample((int) Math.floor(blockX), (int) Math.floor(blockZ), seed);
        double[] values = blend(blockX, blockZ, radiusBlocks, seed, sampler);
        return values == null ? center : new Sample(values, center.transitionRadius(), center.transitionFalloff());
    }

    public static Sample valuesInBlocks(int blockX, int blockZ, int radiusBlocks, long seed, ProfileSampler sampler, ProfileSampler own) {
        double[] values = blend(blockX, blockZ, radiusBlocks, seed, sampler);
        return values == null ? own.sample(blockX, blockZ, seed) : new Sample(values, 0.0, 1.0);
    }

    private static double[] blend(double blockX, double blockZ, int radiusBlocks, long seed, ProfileSampler sampler) {
        if (radiusBlocks < 0) {
            throw new IllegalArgumentException("Invalid block-space blend radius");
        }

        double[] values = null;
        double totalWeight = 0.0;
        double reach = (double) radiusBlocks * radiusBlocks;
        int minX = Math.floorDiv((int) Math.floor(blockX - radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int maxX = Math.floorDiv((int) Math.floor(blockX + radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int minZ = Math.floorDiv((int) Math.floor(blockZ - radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        int maxZ = Math.floorDiv((int) Math.floor(blockZ + radiusBlocks - 8), BLOCK_SAMPLE_STEP)
                * BLOCK_SAMPLE_STEP + 8;
        for (int sampleZ = minZ; sampleZ <= maxZ; sampleZ += BLOCK_SAMPLE_STEP) {
            double offZ = (sampleZ - blockZ) * (sampleZ - blockZ);
            for (int sampleX = minX; sampleX <= maxX; sampleX += BLOCK_SAMPLE_STEP) {
                int run = Math.floorDiv(sampleX, RUN_BLOCKS) * RUN_BLOCKS;
                if (sampleX == minX || sampleX == run + BLOCK_SAMPLE_STEP / 2) {
                    double widest = sampler.widest(sampleX, sampleZ, seed);
                    double last = run + RUN_BLOCKS - BLOCK_SAMPLE_STEP / 2.0;
                    double offX = Math.max(0.0, Math.max(run + BLOCK_SAMPLE_STEP / 2.0 - blockX, blockX - last));
                    if (offX * offX + offZ > widest * widest) {
                        sampleX = (int) last;
                        continue;
                    }
                }
                double distance = (sampleX - blockX) * (sampleX - blockX) + offZ;
                if (distance > reach) {
                    continue;
                }
                Sample sample = sampler.sample(sampleX, sampleZ, seed);
                if (values == null) {
                    values = new double[sample.size()];
                }
                requireSameSize(sample, values.length);
                double weight = blockWeight(distance, sample.transitionRadius, sample.transitionFalloff);
                if (weight == 0.0) {
                    continue;
                }
                double[] own = sample.values;
                for (int index = 0; index < values.length; index++) {
                    values[index] += own[index] * weight;
                }
                totalWeight += weight;
            }
        }
        if (totalWeight == 0.0) {
            return null;
        }
        for (int index = 0; index < values.length; index++) {
            values[index] /= totalWeight;
        }
        return values;
    }

    private static void requireSameSize(Sample sample, int expectedSize) {
        if (sample.size() != expectedSize) {
            throw new IllegalArgumentException("All parameter profiles must have the same number of values");
        }
    }

    private static double pixelWeight(double distance, int radiusPixels) {
        double normalizedDistance = Math.abs(distance) / radiusPixels;
        if (normalizedDistance >= 1.0) {
            return 0.0;
        }
        double remaining = 1.0 - normalizedDistance * normalizedDistance;
        return remaining * remaining;
    }

    private static double blockWeight(double squared, double radius, double falloff) {
        if (squared == 0.0) {
            return 1.0;
        }
        if (squared >= radius * radius) {
            return 0.0;
        }
        double remaining = 1.0 - squared / (radius * radius);
        return falloff == 2.0 ? remaining * remaining : Math.pow(remaining, falloff);
    }

    @FunctionalInterface
    public interface PixelSampler {
        double sample(int pixelX, int pixelZ);
    }

    @FunctionalInterface
    public interface PixelProfileSampler {
        Sample sample(int pixelX, int pixelZ);
    }

    @FunctionalInterface
    public interface ProfileSampler {
        Sample sample(int blockX, int blockZ, long seed);

        default double widest(int blockX, int blockZ, long seed) {
            return Double.POSITIVE_INFINITY;
        }
    }

    public static final class Sample {
        private final double[] values;
        private final double transitionRadius;
        private final double transitionFalloff;

        public Sample(double[] values, double transitionRadius, double transitionFalloff) {
            if (values == null || values.length == 0 || !Double.isFinite(transitionRadius)
                    || transitionRadius < 0.0 || !Double.isFinite(transitionFalloff)
                    || transitionFalloff <= 0.0) {
                throw new IllegalArgumentException("Invalid parameter field sample");
            }
            this.values = values.clone();
            for (double value : this.values) {
                if (!Double.isFinite(value)) {
                    throw new IllegalArgumentException("Parameter field values must be finite");
                }
            }
            this.transitionRadius = transitionRadius;
            this.transitionFalloff = transitionFalloff;
        }

        private Sample(Sample shared, double transitionRadius, double transitionFalloff) {
            this.values = shared.values;
            this.transitionRadius = transitionRadius;
            this.transitionFalloff = transitionFalloff;
        }

        public Sample within(double radius, double falloff) {
            return new Sample(this, radius, falloff);
        }

        public static Sample single(double value, double transitionRadius, double transitionFalloff) {
            return new Sample(new double[]{value}, transitionRadius, transitionFalloff);
        }

        public int size() {
            return values.length;
        }

        public double value(int index) {
            return values[index];
        }

        public double[] values() {
            return values.clone();
        }

        public double transitionRadius() {
            return transitionRadius;
        }

        public double transitionFalloff() {
            return transitionFalloff;
        }
    }
}
