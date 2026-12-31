package net.picklejar.ignemadferrum.smithing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class AssemblyGuessTest {
    @Test
    void standardHandlesComeFromItsOwnCombos() {
        List<String> implied = List.of("epos:combo/long_sword/normal", "epos:combo/long_sword/short", "epos:combo/spear/long", "epos:part/guard");
        assertEquals(List.of("normal", "short"), AssemblyGuess.lengths("long_sword", implied));
        assertEquals(List.of(), AssemblyGuess.lengths("pick", implied));
    }
}
