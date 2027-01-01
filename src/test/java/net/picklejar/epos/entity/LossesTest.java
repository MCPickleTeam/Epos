package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LossesTest {
    @Test
    void onlyThoseSeenAboutAreSuspected() {
        assertFalse(Losses.near(5000, null));
        assertTrue(Losses.near(5000, 4000L));
        assertTrue(Losses.near(5000, 6000L));
        assertFalse(Losses.near(5000, 1000L));
    }
}
