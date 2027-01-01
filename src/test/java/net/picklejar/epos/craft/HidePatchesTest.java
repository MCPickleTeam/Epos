package net.picklejar.epos.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HidePatchesTest {
    @Test
    void plainHideTakesSixPatchesAndNeverSpoils() {
        HidePatches hide = new HidePatches(false);
        for (int i = 0; i < 6; i++) {
            assertFalse(hide.clean());
            assertEquals(HidePatches.CLEAN, hide.scrape(i, true));
            assertEquals(-1, hide.scrape(i, true));
        }
        assertTrue(hide.clean());
        assertEquals(0, hide.harm());
        assertEquals(hide.at(0.5, 0.5, false), hide.at(0.5, 0.5, true));
    }

    @Test
    void carefulHideHasTwoSides() {
        HidePatches hide = new HidePatches(true);
        assertNotEquals(hide.at(0.5, 0.5, false), hide.at(0.5, 0.5, true));
        for (int i = 0; i < 16; i++) {
            hide.scrape(i, false);
        }
        assertFalse(hide.clean());
        for (int i = 16; i < 32; i++) {
            hide.scrape(i, false);
        }
        assertTrue(hide.clean());
    }

    @Test
    void lingeringCutsAndAnAxeCutsSooner() {
        HidePatches hide = new HidePatches(true);
        hide.scrape(0, false);
        assertEquals(HidePatches.THIN, hide.scrape(0, false));
        assertEquals(HidePatches.CUT, hide.scrape(0, false));
        assertEquals(-1, hide.scrape(0, false));
        hide.scrape(1, true);
        assertEquals(HidePatches.CUT, hide.scrape(1, true));
        assertTrue(hide.worth(10) < new HidePatches(true).worth(10));
        assertEquals(hide.harm(), new HidePatches(true, hide.saved()).harm());
    }

    @Test
    void offTheHideIsTheNearestPatch() {
        HidePatches hide = new HidePatches(true);
        assertEquals(0, hide.at(-3, -3, false));
        assertEquals(15, hide.at(3, 3, false));
        assertEquals(31, hide.at(3, 3, true));
    }
}
