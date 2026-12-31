package net.picklejar.ignemadferrum.worldgen.settlement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;

final class Highways {
    private static final double STOPS_OVER = 1.35;

    interface Toil {
        double between(int from, int to);
    }

    private Highways() {
    }

    static int wanted(int keys, int each, int most) {
        return keys < 2 ? 0 : Math.clamp(Math.round(keys / (float) each), 1, most);
    }

    static List<List<Integer>> plan(int keys, Toil straight, Toil toil, int wanted, double reach, double apart) {
        List<List<Integer>> lines = new ArrayList<>();
        if (keys < 2 || wanted < 1) {
            return lines;
        }
        double[][] ways = ways(keys, straight, toil, reach);
        BitSet on = new BitSet(keys);
        BitSet end = new BitSet(keys);
        end.set(end(keys, ways));
        Walk first = walk(ways, end);
        if (first.farthest(end) >= 0) {
            lines.add(first.line(first.farthest(end)));
            lines.getLast().forEach(on::set);
        }
        while (!lines.isEmpty() && lines.size() < wanted) {
            Walk walk = walk(ways, on);
            int to = walk.farthest(on);
            if (to < 0 || walk.length[to] < apart) {
                break;
            }
            lines.add(walk.line(to));
            lines.getLast().forEach(on::set);
        }
        return lines;
    }

    private static int end(int keys, double[][] ways) {
        int best = 0;
        double most = -1;
        for (int key = 0; key < keys; key++) {
            BitSet from = new BitSet(keys);
            from.set(key);
            Walk walk = walk(ways, from);
            double length = 0;
            for (double one : walk.length) {
                length = one == Double.MAX_VALUE ? length : Math.max(length, one);
            }
            if (length > most) {
                most = length;
                best = key;
            }
        }
        return best;
    }

    private static double[][] ways(int keys, Toil straight, Toil toil, double reach) {
        double[][] all = new double[keys][keys];
        for (int a = 0; a < keys; a++) {
            for (int b = 0; b < a; b++) {
                all[a][b] = all[b][a] = straight.between(a, b);
            }
        }
        double[][] ways = new double[keys][keys];
        Crew.each(IntStream.range(0, keys).boxed().toList(), 4, a -> {
            ways[a][a] = Double.MAX_VALUE;
            for (int b = 0; b < a; b++) {
                double length = all[a][b];
                boolean open = length <= reach;
                for (int c = 0; open && c < keys; c++) {
                    open = c == a || c == b || all[a][c] * all[a][c] + all[b][c] * all[b][c] >= length * length;
                }
                ways[a][b] = ways[b][a] = open ? toil.between(a, b) : Double.MAX_VALUE;
            }
            return a;
        });
        return ways;
    }

    private record Walk(double[] length, int[] before) {
        int farthest(BitSet except) {
            int best = -1;
            for (int key = 0; key < length.length; key++) {
                if (!except.get(key) && length[key] < Double.MAX_VALUE && (best < 0 || length[key] > length[best])) {
                    best = key;
                }
            }
            return best;
        }

        List<Integer> line(int to) {
            List<Integer> line = new ArrayList<>();
            for (int at = to; at >= 0; at = before[at]) {
                line.addFirst(at);
            }
            return line;
        }
    }

    private static Walk walk(double[][] ways, BitSet from) {
        int keys = ways.length;
        double[] cost = new double[keys];
        double[] length = new double[keys];
        int[] before = new int[keys];
        Arrays.fill(cost, Double.MAX_VALUE);
        Arrays.fill(length, Double.MAX_VALUE);
        Arrays.fill(before, -1);
        from.stream().forEach(key -> cost[key] = length[key] = 0);
        BitSet done = new BitSet(keys);
        for (int step = 0; step < keys; step++) {
            int at = -1;
            for (int key = 0; key < keys; key++) {
                if (!done.get(key) && cost[key] < Double.MAX_VALUE && (at < 0 || cost[key] < cost[at])) {
                    at = key;
                }
            }
            if (at < 0) {
                break;
            }
            done.set(at);
            for (int next = 0; next < keys; next++) {
                double way = ways[at][next];
                if (way < Double.MAX_VALUE && cost[at] + Math.pow(way, STOPS_OVER) < cost[next]) {
                    cost[next] = cost[at] + Math.pow(way, STOPS_OVER);
                    length[next] = length[at] + way;
                    before[next] = at;
                }
            }
        }
        return new Walk(length, before);
    }
}
