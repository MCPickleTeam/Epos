package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TheftTest {
    @Test
    void whoLooksSeesTheThief() {
        assertTrue(Theft.Eyes.notice(12, 1, false));
        assertFalse(Theft.Eyes.notice(25, 1, false));
    }

    @Test
    void whoLooksAwayOnlyHearsNearby() {
        assertFalse(Theft.Eyes.notice(6, -1, false));
        assertTrue(Theft.Eyes.notice(2, -1, false));
    }

    @Test
    void sneakingHelps() {
        assertFalse(Theft.Eyes.notice(12, 1, true));
        assertFalse(Theft.Eyes.notice(2, -1, true));
        assertTrue(Theft.Eyes.notice(5, 1, true));
    }
}
