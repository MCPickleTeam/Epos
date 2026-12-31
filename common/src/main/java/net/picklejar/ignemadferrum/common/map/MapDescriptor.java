package net.picklejar.ignemadferrum.common.map;

import java.util.List;
import java.util.Optional;

public record MapDescriptor(String map, int blocksPerPixel, int originX, int originZ, SpawnPixel spawn,
                            Optional<Rivers> rivers, Optional<Cliffs> cliffs, int size, double metresPerBlock) {
    public MapDescriptor {
        if (map == null || map.isBlank()) {
            throw new IllegalArgumentException("Map path must not be blank");
        }
        if (blocksPerPixel < 4 || size < 1 || metresPerBlock < 0) {
            throw new IllegalArgumentException("blocksPerPixel must be at least 4, size at least 1 and metresPerBlock not negative");
        }
    }

    public MapDescriptor enlarged(int times) {
        return new MapDescriptor(map, blocksPerPixel * times, originX * times, originZ * times, spawn,
                rivers.map(style -> style.enlarged(times)), cliffs, size * times, metresPerBlock / times);
    }

    public record Rivers(int color, int level, double narrowest, double widening, double depth, double deepening, double valley, double winding,
                         List<String> bed, List<String> bank, List<String> marsh, List<Islets.Style> islands) {
        private static final double DEEPEST = 28.0;

        public Rivers {
            bed = List.copyOf(bed);
            bank = List.copyOf(bank);
            islands = List.copyOf(islands);
            marsh = List.copyOf(marsh);
            if (narrowest <= 0.0 || widening < 0.0 || depth <= 0.0 || deepening < 0.0 || valley <= 0.0 || winding < 0.0) {
                throw new IllegalArgumentException("River sizes must be positive");
            }
        }

        Rivers enlarged(int times) {
            double deeper = Math.sqrt(times);
            return new Rivers(color, level, narrowest * times, widening * times, depth * deeper, deepening * deeper,
                    valley * deeper, winding * times, bed, bank, marsh,
                    islands.stream().map(island -> island.enlarged(times)).toList());
        }

        public boolean drawn(int pixel) {
            return (pixel & 0xFFFFFF) == color;
        }

        public double width(double breadth) {
            return narrowest + widening * (breadth - 1.0);
        }

        public double depth(double breadth) {
            return Math.min(Math.min(DEEPEST, 1.5 + width(breadth) * 0.16), depth + deepening * Math.max(0.0, breadth - 1.0));
        }

        public double breadth(double width) {
            return widening == 0.0 ? 1.0 : 1.0 + (width - narrowest) / widening;
        }
    }

    public record Cliffs(int reach, int drop, int depth, String noise, double turf, List<Face> faces) {
        public Cliffs {
            faces = List.copyOf(faces);
            if (reach < 0 || drop < 1 || depth < 1) {
                throw new IllegalArgumentException("Cliff reach must not be negative, drop and depth must be at least 1");
            }
        }
    }

    public record Face(String rock, List<Part> mix, Optional<Seam> seam) {
        public Face {
            mix = List.copyOf(mix);
            if (mix.stream().noneMatch(part -> part.minDownfall() <= 0.0)) {
                throw new IllegalArgumentException("Cliff face of " + rock + " needs a block that suits any climate");
            }
        }

        public List<Part> suiting(double downfall) {
            return mix.stream().filter(part -> downfall >= part.minDownfall()).toList();
        }
    }

    public record Part(String block, int weight, double minDownfall) {
        public Part {
            if (weight < 1) {
                throw new IllegalArgumentException("Cliff block weight must be positive: " + block);
            }
        }

        public static Part pick(List<Part> mix, double roll) {
            double left = roll * mix.stream().mapToInt(Part::weight).sum();
            for (Part part : mix) {
                left -= part.weight();
                if (left < 0.0) {
                    return part;
                }
            }
            return mix.getLast();
        }
    }

    public record Seam(String rock, double share) {
    }

    public record SpawnPixel(int x, int z) {
        public SpawnPixel {
            if (x < 0 || z < 0) {
                throw new IllegalArgumentException("Spawn pixel coordinates must be non-negative");
            }
        }
    }
}