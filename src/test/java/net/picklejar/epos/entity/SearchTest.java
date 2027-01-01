package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SearchTest {
    @Test
    void aboutFortyPercentIsFound() {
        assertEquals(0, Search.found(0));
        assertEquals(1, Search.found(1));
        assertEquals(4, Search.found(10));
        assertEquals(12, Search.found(30));
    }
}
