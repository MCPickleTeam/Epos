package net.picklejar.ignemadferrum.common.worldgen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DepositShapeTest {
    private static DepositShape shape(DepositShape.Kind kind, long seed) {
        double tilt = Math.toRadians(kind == DepositShape.Kind.LODE ? 55 : 8);
        return new DepositShape(kind, seed, 100, 10, -300, 60, 30, kind == DepositShape.Kind.PIPE ? 10 : 3, 3, 0.7 * seed, tilt);
    }

    @ParameterizedTest
    @EnumSource(DepositShape.Kind.class)
    void oreStaysInsideItsBounds(DepositShape.Kind kind) {
        for (long seed = 1; seed <= 4; seed++) {
            DepositShape shape = shape(kind, seed);
            int span = shape.span();
            int tall = shape.tall();
            int ore = 0;
            for (int x = -span - 6; x <= span + 6; x++) {
                for (int y = -tall - 6; y <= tall + 6; y++) {
                    for (int z = -span - 6; z <= span + 6; z++) {
                        double grade = shape.grade(100 + x, 10 + y, -300 + z);
                        assertTrue(grade >= 0 && grade <= 1, kind + " " + grade);
                        if (grade > 0) {
                            ore++;
                            assertTrue(Math.abs(x) <= span && Math.abs(y) <= tall && Math.abs(z) <= span,
                                    kind + " seed " + seed + " leaks at " + x + " " + y + " " + z);
                        }
                    }
                }
            }
            System.out.println(kind + " seed " + seed + ": " + ore + " blocks");
            assertTrue(ore > 2000, kind + " is only " + ore + " blocks");
        }
    }

    @Test
    void grainsAreTheSameEveryTimeAndAsManyAsAsked() {
        DepositShape shape = shape(DepositShape.Kind.STOCK, 3);
        int[] found = new int[DepositShape.Grain.values().length];
        double wanted = 0;
        for (int x = -60; x <= 60; x++) {
            for (int y = -30; y <= 30; y++) {
                for (int z = -60; z <= 60; z++) {
                    double grade = shape.grade(100 + x, 10 + y, -300 + z);
                    DepositShape.Grain grain = shape.grain(0.6, 0.5, 100 + x, 10 + y, -300 + z);
                    assertEquals(grain, shape.grain(0.6, 0.5, 100 + x, 10 + y, -300 + z));
                    assertTrue(grade > 0 || grain == DepositShape.Grain.NONE);
                    wanted += grade > 0 ? 0.6 * (0.5 + 0.5 * grade) : 0;
                    found[grain.ordinal()]++;
                }
            }
        }
        int ore = found[DepositShape.Grain.POOR.ordinal()] + found[DepositShape.Grain.RICH.ordinal()];
        assertEquals(1.0, ore / wanted, 0.05);
        assertTrue(found[DepositShape.Grain.POOR.ordinal()] > ore / 5 && found[DepositShape.Grain.RICH.ordinal()] > ore / 5);
    }

    @Test
    void sameSeedGivesTheSameDeposit() {
        assertEquals(shape(DepositShape.Kind.LODE, 5).grade(103, 12, -298), shape(DepositShape.Kind.LODE, 5).grade(103, 12, -298));
    }
}
