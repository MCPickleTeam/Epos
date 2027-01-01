package net.picklejar.epos.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.picklejar.epos.common.config.PlayStyle;
import net.picklejar.epos.settings.Features.Feature;
import org.junit.jupiter.api.Test;

class PlayStyleTest {
    @Test
    void switchesOnlyWhatExists() {
        for (PlayStyle style : PlayStyle.values()) {
            style.features().keySet().forEach(key -> assertNotNull(Feature.byKey(key), key));
        }
        assertTrue(PlayStyle.REALISTIC.features().values().stream().allMatch(on -> on));
    }

    @Test
    void readsItsOwnName() {
        for (PlayStyle style : PlayStyle.values()) {
            assertEquals(style, PlayStyle.of(style.id()));
        }
        assertEquals(PlayStyle.STANDARD, PlayStyle.of("nonsense"));
    }
}
