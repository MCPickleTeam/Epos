package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StrikesTest {
    @Test
    void aBlowIsBelievedOnlyAsLateAsTheConnectionIs() {
        assertTrue(Strikes.believed(1000.5, 1000, 0));
        assertTrue(Strikes.believed(997, 1000, 0));
        assertFalse(Strikes.believed(990, 1000, 0));
        assertTrue(Strikes.believed(990, 1000, 400));
        assertFalse(Strikes.believed(970, 1000, 5000));
        assertFalse(Strikes.believed(1010, 1000, 5000));
        assertFalse(Strikes.believed(Double.NaN, 1000, 0));
    }
}
