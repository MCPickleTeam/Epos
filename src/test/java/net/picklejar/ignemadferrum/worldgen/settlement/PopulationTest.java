package net.picklejar.ignemadferrum.worldgen.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PopulationTest {
    @Test
    void fourTimesThePeopleHalveTheDistance() {
        assertEquals(1270, placement(1.0F).spacing(1));
        assertEquals(635, placement(4.0F).spacing(1));
        assertEquals(2540, placement(0.25F).spacing(1));
    }

    private static SettlementType.Placement placement(float population) {
        return new SettlementType.Placement(1270, 0.6F, 150, 0.25F, population, 0.0F, Map.of());
    }
}
