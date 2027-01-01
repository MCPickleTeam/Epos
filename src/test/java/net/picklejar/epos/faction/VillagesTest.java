package net.picklejar.epos.faction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class VillagesTest {
    @Test
    void oneOffendedNeighbourIsNotTheWholeSettlement() {
        List<Float> people = new java.util.ArrayList<>(Collections.nCopies(19, 0.0F));
        people.add(-40.0F);
        assertEquals(-2, Villages.average(people), 1.0E-4);
    }

    @Test
    void aLoneFarmIsNotJudgedByOneMan() {
        assertEquals(-20, Villages.average(List.of(-100.0F)), 1.0E-4);
        assertEquals(0, Villages.average(List.of()), 1.0E-4);
    }

    @Test
    void rumourTravelsSlowlyButArrives() {
        float told = 0;
        int steps = 0;
        while (Villages.rumour(-20 - told) != 0) {
            float step = Villages.rumour(-20 - told);
            assertTrue(step < 0 && step >= -5);
            told += step;
            assertTrue(++steps < 100);
        }
        assertEquals(-20, told, 0.06);
        assertTrue(steps > 5);
    }
}
