package net.picklejar.ignemadferrum.common.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CliffsTest {
    private static final MapDescriptor.Part ROCK = new MapDescriptor.Part("rock", 5, 0.0);
    private static final MapDescriptor.Part COBBLED = new MapDescriptor.Part("cobbled", 2, 0.0);
    private static final MapDescriptor.Part MOSSY = new MapDescriptor.Part("mossy", 1, 0.35);

    @Test
    void weightsShareTheFace() {
        List<MapDescriptor.Part> mix = List.of(ROCK, COBBLED, MOSSY);
        assertEquals(ROCK, MapDescriptor.Part.pick(mix, 0.0));
        assertEquals(ROCK, MapDescriptor.Part.pick(mix, 0.62));
        assertEquals(COBBLED, MapDescriptor.Part.pick(mix, 0.63));
        assertEquals(COBBLED, MapDescriptor.Part.pick(mix, 0.87));
        assertEquals(MOSSY, MapDescriptor.Part.pick(mix, 0.88));
        assertEquals(MOSSY, MapDescriptor.Part.pick(mix, 1.0));
    }

    @Test
    void mossKeepsOutOfDryLands() {
        MapDescriptor.Face face = new MapDescriptor.Face("rock", List.of(ROCK, COBBLED, MOSSY), Optional.empty());
        assertEquals(List.of(ROCK, COBBLED), face.suiting(0.1));
        assertEquals(List.of(ROCK, COBBLED, MOSSY), face.suiting(0.6));
    }

    @Test
    void aFaceNeedsABlockForAnyClimate() {
        assertThrows(IllegalArgumentException.class, () -> new MapDescriptor.Face("rock", List.of(MOSSY), Optional.empty()));
    }
}
