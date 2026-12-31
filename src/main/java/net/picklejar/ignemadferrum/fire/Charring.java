package net.picklejar.ignemadferrum.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import org.jspecify.annotations.Nullable;

public record Charring(Optional<Block> into, double chance, Optional<Integer> seconds) {
    private static final double USUAL = 0.65;
    private static final Codec<Charring> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("into").forGetter(Charring::into),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance", USUAL).forGetter(Charring::chance),
            Codec.intRange(1, Integer.MAX_VALUE / 20).optionalFieldOf("seconds").forGetter(Charring::seconds)).apply(instance, Charring::new));
    public static final DataMapType<Block, Charring> MAP = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "charring"), Registries.BLOCK, CODEC).synced(CODEC, false).build();

    public static @Nullable Charring of(BlockState state) {
        return state.typeHolder().getData(MAP);
    }

    public static @Nullable BlockState charred(BlockState state) {
        Charring charring = of(state);
        return charring == null ? null : charring.into().map(block -> block.withPropertiesOf(state)).orElse(null);
    }
}
