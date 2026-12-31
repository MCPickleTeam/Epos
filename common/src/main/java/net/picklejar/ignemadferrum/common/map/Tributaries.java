package net.picklejar.ignemadferrum.common.map;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

public final class Tributaries {
    private static final double SPACING = 700.0;
    private static final double LAKE_SPACING = 1500.0;
    private static final double STANDING_CHANCE = 0.4;
    private static final double LEAST_STANDING = 60.0;
    private static final double MOST_STANDING = 170.0;
    private static final double POND_SPACING = 850.0;
    private static final double POND_CHANCE = 0.4;
    private static final double LEAST_POND = 14.0;
    private static final double MOST_POND = 38.0;
    private static final double OUTLET_LONGEST = 1200.0;
    private static final double OUTLET_WIDTH = 9.0;
    private static final double STEP = 28.0;
    private static final double MEANDER = 260.0;
    private static final double RIPPLE = 80.0;
    private static final double CLEARANCE = 90.0;
    private static final double REACH = 260.0;
    private static final double CELL = 256.0;
    private static final double LEAST_RUN = 900.0;
    private static final double MOST_RUN = 5200.0;
    private static final double NEAREST = 0.3;
    private static final double FORK = 0.65;
    private static final double LEAST_SLANT = 0.3;
    private static final double MOST_SLANT = 1.0;
    private static final double MEETING = 180.0;
    private static final double SOURCE = 6.0;
    private static final double MOUTH = 22.0;
    private static final double GROWTH = 26.0;
    private static final double SWING = 1500.0;
    private static final double SWING_WIDTH = 560.0;
    private static final int COARSE = 8;

    public interface Ground {
        boolean open(int pixelX, int pixelZ);

        default boolean low(int pixelX, int pixelZ) {
            return open(pixelX, pixelZ);
        }
    }

    private Tributaries() {
    }

    public static RiverNetwork grow(RiverNetwork rivers, MapDescriptor map, int width, long seed, Ground ground) {
        MapDescriptor.Rivers style = map.rivers().orElse(null);
        if (style == null || rivers.size() == 0) {
            return RiverNetwork.EMPTY;
        }
        double scale = map.blocksPerPixel();
        double longer = Math.sqrt(map.size());
        double spread = Math.pow(map.size(), 0.75);
        SplittableRandom random = new SplittableRandom(seed);
        List<double[]> streams = new ArrayList<>(run(rivers, style, scale, longer, width, SPACING * spread, random.split(), ground));
        RiverNetwork running = network(streams, style, width, scale);
        standing(streams, List.of(rivers, running), style, scale, width, map.size(), LAKE_SPACING * spread, STANDING_CHANCE,
                LEAST_STANDING, MOST_STANDING, true, random.split(), ground);
        standing(streams, List.of(rivers, network(streams, style, width, scale)), style, scale, width, map.size(), POND_SPACING * spread, POND_CHANCE,
                LEAST_POND, MOST_POND, false, random.split(), ground);
        return network(streams, style, width, scale);
    }

    private static RiverNetwork network(List<double[]> lines, MapDescriptor.Rivers style, int width, double scale) {
        return new RiverNetwork(lines, width, REACH / scale, CELL / scale, (REACH + style.winding() * 1.5) / scale);
    }

    private static List<double[]> run(RiverNetwork rivers, MapDescriptor.Rivers style, double scale, double longer, int width, double spacing,
                                      SplittableRandom random, Ground ground) {
        double most = MOST_RUN * longer / scale;
        double least = LEAST_RUN * longer / scale;
        Goals drawn = new Goals();
        Goals added = new Goals();
        rivers.lines().forEach(drawn::add);
        List<double[]> sources = new ArrayList<>();
        double cell = spacing / scale;
        for (double fromZ = 0.0; fromZ < width; fromZ += cell) {
            for (double fromX = 0.0; fromX < width; fromX += cell) {
                double x = fromX + random.nextDouble() * cell;
                double z = fromZ + random.nextDouble() * cell;
                double far = most * (NEAREST + (1.0 - NEAREST) * Math.pow(random.nextDouble(), 1.6));
                double[] goal = ground.low((int) x, (int) z) ? drawn.closest(x, z, far) : null;
                if (goal != null) {
                    sources.add(new double[]{x, z, goal[0], goal[1], Math.hypot(goal[0] - x, goal[1] - z)});
                }
            }
        }
        sources.sort(Comparator.comparingDouble(source -> -source[4]));
        List<double[]> found = new ArrayList<>();
        for (double[] source : sources) {
            SplittableRandom own = random.split();
            if (source[4] < least || added.closest(source[0], source[1], least) != null) {
                continue;
            }
            double[] beside = added.closest(source[0], source[1], source[4] * FORK);
            double[] goal = beside != null ? beside : slanted(source, drawn, own);
            double[] line = descend(source, goal, added, style, scale, longer, own, ground);
            if (line != null) {
                found.add(line);
                added.add(line);
            }
        }
        return found;
    }

    private static double[] slanted(double[] source, Goals drawn, SplittableRandom random) {
        double angle = (random.nextBoolean() ? 1.0 : -1.0) * (LEAST_SLANT + (MOST_SLANT - LEAST_SLANT) * random.nextDouble());
        double dx = source[2] - source[0];
        double dz = source[3] - source[1];
        double x = source[0] + dx * Math.cos(angle) - dz * Math.sin(angle);
        double z = source[1] + dx * Math.sin(angle) + dz * Math.cos(angle);
        double[] goal = drawn.closest(x, z, source[4]);
        return goal != null ? goal : new double[]{source[2], source[3]};
    }

    private static final class Goals {
        private static final double CELL = 8.0;
        private final Map<Long, List<double[]>> cells = new HashMap<>();

        private static long key(int x, int z) {
            return (long) x << 32 | z & 0xFFFFFFFFL;
        }

        private void add(double[] line) {
            for (int at = 0; at < line.length; at += 3 * COARSE) {
                cells.computeIfAbsent(key((int) Math.floor(line[at] / CELL), (int) Math.floor(line[at + 1] / CELL)), ignored -> new ArrayList<>())
                        .add(new double[]{line[at], line[at + 1]});
            }
        }

        private double[] closest(double x, double z, double reach) {
            int rings = (int) Math.ceil(reach / CELL);
            int atX = (int) Math.floor(x / CELL);
            int atZ = (int) Math.floor(z / CELL);
            double[] best = null;
            double least = reach;
            for (int ring = 0; ring <= rings && least > (ring - 1) * CELL; ring++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    int step = Math.abs(dz) == ring ? 1 : ring * 2;
                    for (int dx = -ring; dx <= ring; dx += step) {
                        for (double[] goal : cells.getOrDefault(key(atX + dx, atZ + dz), List.of())) {
                            double away = Math.hypot(goal[0] - x, goal[1] - z);
                            if (away < least) {
                                least = away;
                                best = goal;
                            }
                        }
                    }
                }
            }
            return best;
        }
    }

    private static double[] descend(double[] source, double[] goal, Goals added, MapDescriptor.Rivers style, double scale, double longer,
                                    SplittableRandom random, Ground ground) {
        double dx = goal[0] - source[0];
        double dz = goal[1] - source[1];
        double length = Math.hypot(dx, dz);
        double run = length * scale;
        int steps = (int) (run / STEP);
        long bends = random.nextLong();
        double mouth = MOUTH + GROWTH * run / (MOST_RUN * longer);
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i <= steps; i++) {
            double part = (double) i / steps;
            double walked = part * run;
            double away = (GradientNoise.sample(bends, walked / (SWING * longer), 0.5) * SWING_WIDTH * longer
                    + GradientNoise.sample(bends ^ 1L, walked / MEANDER, 0.5) * RIPPLE) * Math.min(1.0, Math.sin(part * Math.PI) * 2.0) / scale;
            double x = source[0] + dx * part - dz / length * away;
            double z = source[1] + dz * part + dx / length * away;
            if (!ground.open((int) Math.floor(x), (int) Math.floor(z))) {
                return null;
            }
            double breadth = SOURCE + (mouth - SOURCE) * Math.pow(part, 0.7);
            points.add(new double[]{x, z, breadth});
            double[] meeting = added.closest(x, z, MEETING / scale);
            if (meeting != null) {
                points.add(new double[]{meeting[0], meeting[1], breadth});
                break;
            }
        }
        return line(points, style);
    }

    private static double free(List<RiverNetwork> waters, MapDescriptor.Rivers style, double scale, double x, double z) {
        double free = Double.MAX_VALUE;
        for (RiverNetwork water : waters) {
            RiverNetwork.Near near = water.nearest(x, z);
            free = near == null ? free : Math.min(free, near.distance() * scale - style.width(near.breadth()) * 0.5);
        }
        return free;
    }

    private static void standing(List<double[]> lines, List<RiverNetwork> waters, MapDescriptor.Rivers style, double scale, int width, int size,
                                 double spacing, double chance, double least, double most, boolean outlet, SplittableRandom random, Ground ground) {
        double cell = spacing / scale;
        for (double fromZ = 0.0; fromZ < width; fromZ += cell) {
            for (double fromX = 0.0; fromX < width; fromX += cell) {
                SplittableRandom own = random.split();
                double x = fromX + own.nextDouble() * cell;
                double z = fromZ + own.nextDouble() * cell;
                if (own.nextDouble() >= chance || !ground.low((int) x, (int) z)) {
                    continue;
                }
                double wide = (least + (most - least) * Math.pow(own.nextDouble(), 1.6)) * Math.sqrt(size);
                double free = free(waters, style, scale, x, z);
                if (free < wide + CLEARANCE) {
                    continue;
                }
                double heading = own.nextDouble() * Math.PI * 2.0;
                List<double[]> shape = new ArrayList<>();
                int steps = outlet ? 3 + own.nextInt(3) : 2;
                for (int i = 0; i < steps; i++) {
                    double middle = 1.0 - Math.abs(i * 2.0 / (steps - 1) - 1.0) * 0.45;
                    shape.add(new double[]{x, z, wide * middle});
                    x += Math.cos(heading) * wide * 0.45 / scale;
                    z += Math.sin(heading) * wide * 0.45 / scale;
                    heading += own.nextDouble() * 1.4 - 0.7;
                }
                if (shape.stream().anyMatch(point -> !ground.low((int) Math.floor(point[0]), (int) Math.floor(point[1])))) {
                    continue;
                }
                if (outlet) {
                    outlet(shape, waters, style, scale, own, ground);
                }
                lines.add(line(shape, style));
            }
        }
    }

    private static void outlet(List<double[]> shape, List<RiverNetwork> waters, MapDescriptor.Rivers style, double scale,
                               SplittableRandom random, Ground ground) {
        double[] end = shape.getLast();
        RiverNetwork.Near goal = null;
        for (RiverNetwork water : waters) {
            RiverNetwork.Near near = water.nearest(end[0], end[1]);
            goal = near != null && (goal == null || near.distance() < goal.distance()) ? near : goal;
        }
        if (goal == null || goal.distance() * scale > OUTLET_LONGEST) {
            return;
        }
        int steps = Math.max(2, (int) (goal.distance() * scale / STEP));
        double sideX = -(goal.z() - end[1]) / goal.distance();
        double sideZ = (goal.x() - end[0]) / goal.distance();
        long bends = random.nextLong();
        List<double[]> way = new ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            double part = (double) i / steps;
            double away = GradientNoise.sample(bends, i * STEP / RIPPLE, 0.5) * STEP * 1.5 / scale * Math.sin(part * Math.PI);
            double x = end[0] + (goal.x() - end[0]) * part + sideX * away;
            double z = end[1] + (goal.z() - end[1]) * part + sideZ * away;
            if (!ground.open((int) Math.floor(x), (int) Math.floor(z))) {
                return;
            }
            way.add(new double[]{x, z, OUTLET_WIDTH});
        }
        shape.addAll(way);
    }

    private static double[] line(List<double[]> points, MapDescriptor.Rivers style) {
        double[] line = new double[points.size() * 3];
        for (int i = 0; i < points.size(); i++) {
            line[i * 3] = points.get(i)[0];
            line[i * 3 + 1] = points.get(i)[1];
            line[i * 3 + 2] = style.breadth(points.get(i)[2]);
        }
        return line;
    }
}
