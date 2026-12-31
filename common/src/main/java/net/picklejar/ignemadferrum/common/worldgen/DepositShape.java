package net.picklejar.ignemadferrum.common.worldgen;

public record DepositShape(Kind kind, long seed, int x, int y, int z, double reach, double rise, double thickness,
                           int beds, double yaw, double tilt) {
    private static final double LODE_WARP = 4.0;
    private static final double SEAM_WARP = 3.0;
    private static final int OUTLINE = 24;

    public enum Kind {
        LODE,
        SEAM,
        STOCK,
        PIPE
    }

    public enum Grain {
        NONE,
        POOR,
        RICH
    }

    public Grain grain(double density, double richShare, int blockX, int blockY, int blockZ) {
        double grade = grade(blockX, blockY, blockZ);
        if (grade <= 0.0 || roll(4, blockX, blockY, blockZ) >= density * (0.5 + 0.5 * grade)) {
            return Grain.NONE;
        }
        return roll(5, blockX, blockY, blockZ) >= richShare * (0.5 + grade) ? Grain.POOR : Grain.RICH;
    }

    private double roll(int salt, int blockX, int blockY, int blockZ) {
        long mixed = seed + salt * 0x9E3779B97F4A7C15L;
        for (int part : new int[]{blockX, blockY, blockZ}) {
            mixed = (mixed ^ part) * 0xBF58476D1CE4E5B9L;
            mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
            mixed ^= mixed >>> 31;
        }
        return (mixed >>> 11) * 0x1.0p-53;
    }

    public double grade(int blockX, int blockY, int blockZ) {
        double dx = blockX - x;
        double dy = blockY - y;
        double dz = blockZ - z;
        double along = dx * Math.cos(yaw) + dz * Math.sin(yaw);
        double across = dz * Math.cos(yaw) - dx * Math.sin(yaw);
        return switch (kind) {
            case LODE -> lode(along, across, dy);
            case SEAM -> seam(along, across, dy);
            case STOCK -> stock(along, across, dy);
            case PIPE -> pipe(along, across, dy);
        };
    }

    private double lode(double along, double across, double dy) {
        double down = across * Math.cos(tilt) - dy * Math.sin(tilt);
        double off = across * Math.sin(tilt) + dy * Math.cos(tilt);
        double edge = square(along / reach) + square(down / rise);
        if (edge >= 1.0 || Math.abs(off) > spread() + LODE_WARP) {
            return 0.0;
        }
        off += LODE_WARP * noise(1, along / 40.0, down / 40.0);
        double swell = 1.0 + 0.6 * noise(2, along / 14.0, down / 14.0);
        double shoots = 0.75 + 0.6 * noise(3, along / 22.0, down / 30.0);
        return sheets(off, Math.sqrt(1.0 - edge) * swell) * clamp(shoots);
    }

    private double seam(double along, double across, double dy) {
        double far = Math.hypot(along, across / 0.7) / reach;
        if (far >= 1.0) {
            return 0.0;
        }
        far *= 1.15 + 0.15 * noise(1, along / 20.0, across / 20.0);
        if (far >= 1.0) {
            return 0.0;
        }
        double off = dy - across * Math.tan(tilt) + SEAM_WARP * noise(2, along / 50.0, across / 50.0);
        return sheets(off, Math.sqrt(1.0 - far * far) * (1.0 + 0.3 * noise(3, along / 16.0, across / 16.0)));
    }

    private double stock(double along, double across, double dy) {
        double far = Math.sqrt(square(along / reach) + square(across / (0.75 * reach)) + square(dy / rise));
        if (far >= 1.0) {
            return 0.0;
        }
        return Math.max(0.0, 1.0 - far * (1.2 + 0.2 * noise(1, (along + dy) / 14.0, (across - dy) / 14.0)));
    }

    private double pipe(double along, double across, double dy) {
        if (Math.abs(dy) > rise) {
            return 0.0;
        }
        double wide = thickness * (0.7 + 0.3 * dy / rise);
        return Math.max(0.0, 1.0 - Math.hypot(along, across) / wide);
    }

    private double sheets(double off, double share) {
        double half = thickness / 2.0 * share;
        double best = 0.0;
        for (int bed = 0; bed < beds; bed++) {
            double away = Math.abs(off - (bed - (beds - 1) / 2.0) * gap());
            best = Math.max(best, 1.0 - away / half);
        }
        return best;
    }

    private double gap() {
        return thickness * 2.0 + 4.0;
    }

    private double spread() {
        return (beds - 1) / 2.0 * gap() + thickness;
    }

    public int span() {
        return (int) Math.ceil(switch (kind) {
            case LODE -> Math.hypot(reach, rise * Math.cos(tilt) + spread() + LODE_WARP);
            case SEAM, STOCK -> reach;
            case PIPE -> thickness;
        }) + 1;
    }

    public int tall() {
        return (int) Math.ceil(switch (kind) {
            case LODE -> rise * Math.sin(tilt) + spread() + LODE_WARP;
            case SEAM -> 0.7 * reach * Math.tan(tilt) + spread() + SEAM_WARP;
            case STOCK, PIPE -> rise;
        }) + 1;
    }

    public double footprint() {
        return Math.PI * (kind == Kind.PIPE ? thickness : reach) * wide();
    }

    private double wide() {
        return switch (kind) {
            case LODE -> rise * Math.cos(tilt) + spread();
            case SEAM -> 0.7 * reach;
            case STOCK -> 0.75 * reach;
            case PIPE -> thickness;
        };
    }

    public int[] outline() {
        double wide = wide();
        double far = kind == Kind.PIPE ? thickness : reach;
        int[] line = new int[2 * OUTLINE + 2];
        for (int i = 0; i <= OUTLINE; i++) {
            double turn = 2.0 * Math.PI * (i % OUTLINE) / OUTLINE;
            double along = far * Math.cos(turn);
            double across = wide * Math.sin(turn);
            line[2 * i] = (int) Math.round(x + along * Math.cos(yaw) - across * Math.sin(yaw));
            line[2 * i + 1] = (int) Math.round(z + along * Math.sin(yaw) + across * Math.cos(yaw));
        }
        return line;
    }

    private double noise(int salt, double u, double v) {
        return GradientNoise.sample(seed + salt, u, v);
    }

    private static double square(double value) {
        return value * value;
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
