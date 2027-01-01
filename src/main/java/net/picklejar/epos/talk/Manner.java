package net.picklejar.epos.talk;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record Manner(float tempo, float pitch, float loud, float lively) {
    public static final Manner PLAIN = new Manner(1, 1, 1, 1);
    public static final Codec<Manner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0.5F, 2).optionalFieldOf("tempo", 1.0F).forGetter(Manner::tempo),
            Codec.floatRange(0.5F, 2).optionalFieldOf("pitch", 1.0F).forGetter(Manner::pitch),
            Codec.floatRange(0, 2).optionalFieldOf("loud", 1.0F).forGetter(Manner::loud),
            Codec.floatRange(0, 3).optionalFieldOf("lively", 1.0F).forGetter(Manner::lively)
    ).apply(instance, Manner::new));
}
