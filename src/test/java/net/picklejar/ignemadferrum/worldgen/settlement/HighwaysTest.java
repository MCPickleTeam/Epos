package net.picklejar.ignemadferrum.worldgen.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HighwaysTest {
    @Test
    void oneLineRunsFromEndToEndAndABranchJoinsIt() {
        int[][] keys = {{0, 0}, {1000, 100}, {2000, 0}, {3000, 100}, {4000, 0}, {2000, 1500}, {2100, 3000}};
        Highways.Toil toil = (a, b) -> Math.hypot(keys[a][0] - keys[b][0], keys[a][1] - keys[b][1]);
        List<List<Integer>> lines = Highways.plan(keys.length, toil, toil, 3, 5000, 1000);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).size() >= 4);
        Set<Integer> first = new HashSet<>(lines.get(0));
        assertTrue(first.contains(lines.get(1).getFirst()) && !first.contains(lines.get(1).getLast()));
    }

    @Test
    void neverMoreThanWantedAndAlwaysJoined() {
        for (int seed = 0; seed < 40; seed++) {
            Random random = new Random(seed);
            double[][] keys = new double[40][];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = new double[] {random.nextDouble() * 40_000, random.nextDouble() * 36_000};
            }
            Highways.Toil toil = (a, b) -> Math.hypot(keys[a][0] - keys[b][0], keys[a][1] - keys[b][1]);
            List<List<Integer>> lines = Highways.plan(40, toil, toil, 3, 18_000, 5000);
            assertTrue(!lines.isEmpty() && lines.size() <= 3);
            Set<Integer> on = new HashSet<>(lines.getFirst());
            for (List<Integer> line : lines.subList(1, lines.size())) {
                assertTrue(on.contains(line.getFirst()));
                on.addAll(line);
            }
        }
    }

    @Test
    void biggerLandsGetMore() {
        assertEquals(0, Highways.wanted(1, 8, 3));
        assertEquals(1, Highways.wanted(5, 8, 3));
        assertEquals(2, Highways.wanted(16, 8, 3));
        assertEquals(3, Highways.wanted(90, 8, 3));
    }
}
