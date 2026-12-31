package net.picklejar.ignemadferrum.faction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

public record Unrest(double calm, double wild) {
    public static final Codec<Unrest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.0, 1.0).fieldOf("calm").forGetter(Unrest::calm),
            Codec.doubleRange(0.0, 1.0).fieldOf("wild").forGetter(Unrest::wild)
    ).apply(instance, Unrest::new));

    public double at(double unrest) {
        return Mth.lerp(unrest, calm, wild);
    }
}
