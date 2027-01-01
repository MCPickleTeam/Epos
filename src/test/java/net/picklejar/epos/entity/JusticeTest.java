package net.picklejar.epos.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.picklejar.epos.furniture.FettersBlock;
import org.junit.jupiter.api.Test;

class JusticeTest {
    @Test
    void worseDeedsMeanWorsePunishments() {
        assertEquals("PILLORY", Justice.Sentence.due(5).name());
        assertEquals("PILLORY", Justice.Sentence.due(20).name());
        assertEquals("SHACKLES", Justice.Sentence.due(21).name());
        assertEquals("HEADSMAN_BLOCK", Justice.Sentence.due(80).name());
        assertTrue(Justice.Sentence.lasts(FettersBlock.Kind.PILLORY) < Justice.Sentence.lasts(FettersBlock.Kind.SHACKLES));
    }

    @Test
    void theftsNeverAddUpToMurder() {
        int owed = 0;
        for (int i = 0; i < 50; i++) {
            owed = Reports.Fines.sum(owed, 5);
        }
        assertEquals("SHACKLES", Justice.Sentence.due(owed).name());
        assertEquals(80, Reports.Fines.sum(80, 5));
    }
}
