package net.picklejar.epos.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class PatterTest {
    private static final Manner EVEN = new Manner(1, 1, 1, 0);

    private static Patter say(String text, Manner manner) {
        return Patter.of(text, manner, new Random(1));
    }

    @Test
    void lettersComeOneByOne() {
        Patter line = say("Aye, friend.", EVEN);
        assertEquals(1, line.shown(0));
        assertTrue(line.shown(100) < 12);
        assertEquals(12, line.shown(line.length()));
        assertEquals(0, say("", EVEN).length());
    }

    @Test
    void silenceAtStopsAndNoSoundWithoutLetters() {
        assertTrue(say("Aye. No.", EVEN).length() > say("Aye, No.", EVEN).length());
        assertTrue(say("Aye, No.", EVEN).length() > say("Ayes No.", EVEN).length());
        assertTrue(say("... !", EVEN).beats().isEmpty());
    }

    @Test
    void toneFollowsTheSentenceAndTheTemper() {
        Patter asks = say("Where are you going?", EVEN);
        Patter tells = say("Where are you going.", EVEN);
        assertTrue(asks.beats().getLast().pitch() > asks.beats().getFirst().pitch());
        assertTrue(tells.beats().getLast().pitch() < tells.beats().getFirst().pitch());
        assertTrue(say("Stop!", EVEN).beats().getFirst().loud() > say("Stop.", EVEN).beats().getFirst().loud());
        assertTrue(say("Where to?", new Manner(1.5F, 1, 1, 0)).length() < say("Where to?", EVEN).length());
    }
}
