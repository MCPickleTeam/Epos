package net.picklejar.ignemadferrum.common.map;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TributariesTest {
    private static final int SIZE = 240;

    private static RiverNetwork grow(long seed) {
        boolean[] river = new boolean[SIZE * SIZE];
        for (int x = 5; x < SIZE - 5; x++) {
            river[80 * SIZE + x] = true;
        }
        MapDescriptor.Rivers style = new MapDescriptor.Rivers(0, 63, 64, 64, 7, 2.2, 60, 40, List.of(), List.of(), List.of(), List.of());
        MapDescriptor map = new MapDescriptor("test", 64, 0, 0, new MapDescriptor.SpawnPixel(0, 0), Optional.of(style), Optional.empty(), 1, 16.0);
        RiverNetwork rivers = RiverNetwork.trace(river, new boolean[SIZE * SIZE], SIZE, SIZE, 8.0);
        return Tributaries.grow(rivers, map, SIZE, seed, (x, z) -> x >= 0 && z >= 0 && x < SIZE && z < 160);
    }

    @Test
    void sameSeedGivesSameWater() {
        List<double[]> first = grow(7L).lines();
        List<double[]> second = grow(7L).lines();
        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) {
            assertArrayEquals(first.get(i), second.get(i));
        }
    }

    @Test
    void waterStaysOnOpenLand() {
        for (double[] line : grow(7L).lines()) {
            for (int at = 0; at < line.length; at += 3) {
                assertTrue(line[at + 1] < 160.0);
            }
        }
    }

    @Test
    void lakesStandFarFromTheDrawnRiver() {
        assertTrue(grow(7L).lines().stream().anyMatch(line -> Math.abs(line[1] - 80.5) > 45.0));
    }
}
