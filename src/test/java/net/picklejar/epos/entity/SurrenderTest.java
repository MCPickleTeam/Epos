package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SurrenderTest {
    @Test
    void mercyGrowsWithTemperAndLiking() {
        assertTrue(Surrender.mercy(0.9F, 0, false) > Surrender.mercy(0.2F, 0, false));
        assertTrue(Surrender.mercy(0.5F, 40, false) > Surrender.mercy(0.5F, -40, false));
        assertTrue(Surrender.mercy(0.5F, 0, true) < Surrender.mercy(0.5F, 0, false));
        assertEquals(0.02F, Surrender.mercy(0, -100, true));
        assertEquals(0.98F, Surrender.mercy(1, 100, false));
    }

    @Test
    void robbersFinishTheWeakAndThePoor() {
        assertTrue(Surrender.robbery(5, 1.2, 100) < 0.1F);
        assertEquals(0, Surrender.robbery(0.1, 1.2, 0));
        assertTrue(Surrender.robbery(0.3, 1.2, 100) > Surrender.robbery(1, 1.2, 100));
        assertTrue(Surrender.robbery(1, 1.2, 100) > 0);
    }
}
