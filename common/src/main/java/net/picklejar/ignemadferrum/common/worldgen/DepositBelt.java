package net.picklejar.ignemadferrum.common.worldgen;

public record DepositBelt(long seed, int width) {
    private static final double HALF_OF_LAND = 0.218;
    private static final double STEP = 0.05;

    public boolean holds(DepositShape.Kind kind, int x, int z) {
        double height = height(x, z, 0, 0);
        return switch (kind) {
            case LODE, STOCK -> Math.abs(height) < HALF_OF_LAND;
            case SEAM, PIPE -> height > 0;
        };
    }

    public double course(int x, int z) {
        double east = height(x, z, STEP, 0) - height(x, z, -STEP, 0);
        double south = height(x, z, 0, STEP) - height(x, z, 0, -STEP);
        return Math.atan2(east, -south);
    }

    private double height(int x, int z, double east, double south) {
        return GradientNoise.sample(seed, (double) x / width + east, (double) z / width + south);
    }
}
