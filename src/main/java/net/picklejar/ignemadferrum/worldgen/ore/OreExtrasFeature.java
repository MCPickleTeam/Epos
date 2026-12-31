package net.picklejar.ignemadferrum.worldgen.ore;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.config.OreConfig;

import java.util.ArrayList;
import java.util.List;

public final class OreExtrasFeature extends Feature<NoneFeatureConfiguration> {
    private static final List<String> ORES = List.of("tin_ore", "poor_tin_ore", "silver_ore", "poor_silver_ore",
            "poor_iron_ore", "poor_copper_ore", "poor_gold_ore");
    private static final int MOST_VEINS = 256;
    private static final int LARGEST_VEIN = 64;

    private record Vein(OreConfiguration ore, int count, int minY, int maxY) {
    }

    private record Veins(OreConfig from, List<Vein> list) {
    }

    private volatile Veins veins;

    public OreExtrasFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        OreConfig ores = ModConfigs.getOres();
        if (!ores.scattered()) {
            return false;
        }
        Veins known = veins;
        if (known == null || known.from() != ores) {
            known = new Veins(ores, read(ores));
            veins = known;
        }
        RandomSource random = context.random();
        boolean placed = false;
        for (Vein vein : known.list()) {
            for (int i = 0; i < vein.count(); i++) {
                BlockPos pos = new BlockPos(context.origin().getX() + random.nextInt(16),
                        Mth.nextInt(random, vein.minY(), vein.maxY()), context.origin().getZ() + random.nextInt(16));
                placed |= Feature.ORE.place(vein.ore(), context.level(), context.chunkGenerator(), random, pos);
            }
        }
        return placed;
    }

    private static List<Vein> read(OreConfig config) {
        List<Vein> veins = new ArrayList<>();
        for (String id : ORES) {
            OreConfig.OreSettings settings = config.getOreSettings(id);
            if (!settings.isEnabled() || settings.getMinY() > settings.getMaxY()) {
                continue;
            }
            Block ore = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
            veins.add(new Vein(new OreConfiguration(new BlockMatchTest(Blocks.STONE), ore.defaultBlockState(),
                    Mth.clamp(settings.getVeinSize(), 1, LARGEST_VEIN)),
                    Mth.clamp(settings.getVeinsPerChunk(), 0, MOST_VEINS), settings.getMinY(), settings.getMaxY()));
        }
        return List.copyOf(veins);
    }
}
