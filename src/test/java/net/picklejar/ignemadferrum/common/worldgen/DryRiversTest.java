package net.picklejar.ignemadferrum.common.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DryRiversTest {
    private static final DryRivers.Shape SHAPE = new DryRivers.Shape(0, 190, 0.85, 160, 460, 46, 0.2, 5, 0.9, 0.18, false);

    @Test
    void theOrderOfAskingChangesNothing() {
        DryRivers forward = new DryRivers(SHAPE, 5, (x, z) -> null);
        DryRivers backward = new DryRivers(SHAPE, 5, (x, z) -> null);
        double[] seen = new double[1600];
        for (int at = 0; at < seen.length; at++) {
            seen[at] = forward.depthAt(at * 37 - 30000, at * 53 % 9000);
        }
        for (int at = seen.length - 1; at >= 0; at--) {
            assertEquals(seen[at], backward.depthAt(at * 37 - 30000, at * 53 % 9000));
        }
    }

    @Test
    void wallsHaveNoCutsAcrossTiles() {
        DryRivers rivers = new DryRivers(SHAPE, 9, (x, z) -> null);
        int cut = 0;
        for (int z = 0; z < 1200; z += 3) {
            double before = rivers.depthAt(-600, z);
            for (int x = -599; x < 600; x++) {
                double here = rivers.depthAt(x, z);
                assertTrue(here >= 0.0 && here <= 1.0);
                assertTrue(Math.abs(here - before) < 0.35, x + " " + z);
                cut += here > 0.0 ? 1 : 0;
                before = here;
            }
        }
        double part = cut / (1200.0 * 400.0);
        assertTrue(part > 0.03 && part < 0.6, "part " + part);
    }

    @Test
    void ravinesOpenIntoTheRiver() {
        DryRivers rivers = new DryRivers(SHAPE, 3, (x, z) -> new DryRivers.River(0, z, Math.abs(x), 10));
        int open = 0;
        for (int z = 0; z < 4000; z++) {
            open += rivers.depthAt(14, z) > 0.6 ? 1 : 0;
        }
        assertTrue(open > 100, "open " + open);
    }

    @Test
    void withoutLowerLandThereIsNoRavineThatNeedsAnOutlet() {
        DryRivers rivers = new DryRivers(new DryRivers.Shape(0, 170, 1, 160, 460, 46, 0.2, 5, 0.9, 0.18, true), 3, (x, z) -> null);
        for (int at = 0; at < 90000; at++) {
            assertEquals(0.0, rivers.depthAt(at % 300 * 5, at / 300 * 5));
        }
    }

    @Test
    void impossibleSizesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new DryRivers.Shape(0, 1, 1, 160, 460, 46, 0.2, 5, 0.9, 0.18, false));
    }
}
