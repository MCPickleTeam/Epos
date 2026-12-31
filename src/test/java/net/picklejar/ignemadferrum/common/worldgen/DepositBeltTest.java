package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DepositBeltTest {
    @ParameterizedTest
    @EnumSource(DepositShape.Kind.class)
    void beltsTakeHalfOfTheLand(DepositShape.Kind kind) {
        int held = 0;
        int all = 0;
        for (long seed = 1; seed <= 20; seed++) {
            DepositBelt belt = new DepositBelt(seed, 3000);
            for (int x = -60000; x < 60000; x += 700) {
                for (int z = -60000; z < 60000; z += 700) {
                    all++;
                    held += belt.holds(kind, x, z) ? 1 : 0;
                }
            }
        }
        assertEquals(0.5, (double) held / all, 0.03);
    }

    @ParameterizedTest
    @EnumSource(value = DepositShape.Kind.class, names = "LODE")
    void lodesFollowTheirBelt(DepositShape.Kind kind) {
        DepositBelt belt = new DepositBelt(5, 3000);
        int along = 0;
        int across = 0;
        for (int x = -30000; x < 30000; x += 500) {
            for (int z = -30000; z < 30000; z += 500) {
                if (belt.holds(kind, x, z)) {
                    double course = belt.course(x, z);
                    int dx = (int) (200 * Math.cos(course));
                    int dz = (int) (200 * Math.sin(course));
                    along += belt.holds(kind, x + dx, z + dz) ? 1 : 0;
                    across += belt.holds(kind, x - dz, z + dx) ? 1 : 0;
                }
            }
        }
        assertTrue(along > across, along + " along, " + across + " across");
    }
}
