package net.picklejar.epos.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LooksTest {
    @Test
    void wearTakesTheShineAway() {
        assertEquals(4, Looks.Eye.worn(4, 0.1F));
        assertEquals(2, Looks.Eye.worn(4, 0.5F));
        assertEquals(-2, Looks.Eye.worn(4, 0.9F));
        assertEquals(-5, Looks.Eye.worn(-4, 0.5F));
    }

    @Test
    void brightClothIsNoticed() {
        assertTrue(Looks.Eye.vivid(0xA02020));
        assertFalse(Looks.Eye.vivid(0xCFC3A0));
        assertFalse(Looks.Eye.vivid(0x3E3E46));
    }

    @Test
    void dirtAndBloodShame() {
        assertEquals(0, Looks.Eye.soiled(0.1, 0));
        assertEquals(-3, Looks.Eye.soiled(0.3, 0));
        assertEquals(-15, Looks.Eye.soiled(0.9, 0.9));
    }
}
