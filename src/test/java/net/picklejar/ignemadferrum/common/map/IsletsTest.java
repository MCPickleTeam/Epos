package net.picklejar.ignemadferrum.common.map;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IsletsTest {
    private static final int SIZE = 240;
    private static final double SCALE = 64;

    private static int count(double from, long seed) {
        boolean[] river = new boolean[SIZE * SIZE];
        for (int x = 5; x < SIZE - 5; x++) {
            for (int z = 78; z < 83; z++) {
                river[z * SIZE + x] = true;
            }
        }
        RiverNetwork rivers = RiverNetwork.trace(river, new boolean[SIZE * SIZE], SIZE, SIZE, 8.0);
        MapDescriptor.Rivers look = new MapDescriptor.Rivers(0, 63, 64, 64, 7, 2.2, 60, 40, List.of(), List.of(), List.of(),
                List.of(new Islets.Style(700, 0.8, from, 0.24, 0.4, 1.2, 2.8, 0.1)));
        Islets islets = new Islets(rivers, look, SCALE, seed);
        Islets again = new Islets(rivers, look, SCALE, seed);
        int found = 0;
        for (double x = 10; x < SIZE - 10; x += 0.25) {
            for (double z = 74; z < 87; z += 0.25) {
                RiverNetwork.Near near = rivers.nearest(x, z);
                double inside = near == null ? Islets.NONE : islets.inside(x, z, near);
                assertEquals(inside, near == null ? Islets.NONE : again.inside(x, z, near));
                if (inside > 0) {
                    found++;
                    assertTrue(near.distance() * SCALE < look.width(near.breadth()) * 0.5);
                }
            }
        }
        return found;
    }

    @Test
    void isletsStayInWideRivers() {
        assertTrue(count(120, 7L) > 0);
        assertEquals(0, count(5000, 7L));
    }
}
