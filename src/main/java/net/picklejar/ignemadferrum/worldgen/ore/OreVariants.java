package net.picklejar.ignemadferrum.worldgen.ore;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RandomBlockMatchTest;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.handler.ServerState;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class OreVariants {
    private static final TagKey<Block> SCATTERED = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "scattered_ores"));
    private static final String DEEPSLATE = "deepslate_";

    private record Key(Block host, Block ore, boolean poor) {
    }

    private static final Map<Key, BlockState> STATES = new ConcurrentHashMap<>();
    private static final Map<OreConfiguration, OreConfiguration> MIXED = ServerState.perServer(new ConcurrentHashMap<>());

    private OreVariants() {
    }

    public static boolean scattered(OreConfiguration config) {
        return !config.targetStates.isEmpty() && config.targetStates.getFirst().state.is(SCATTERED);
    }

    public static OreConfiguration mixed(OreConfiguration config) {
        return MIXED.computeIfAbsent(config, OreVariants::mix);
    }

    private static OreConfiguration mix(OreConfiguration config) {
        Block ore = plain(config.targetStates.getFirst().state.getBlock());
        float poorShare = (float) ModConfigs.getOres().getPoorShare();
        Set<Block> hosts = new LinkedHashSet<>();
        for (TagKey<Block> tag : List.of(BlockTags.STONE_ORE_REPLACEABLES, BlockTags.DEEPSLATE_ORE_REPLACEABLES)) {
            for (Holder<Block> host : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) {
                hosts.add(host.value());
            }
        }
        ImmutableList.Builder<OreConfiguration.TargetBlockState> targets = ImmutableList.builder();
        for (Block host : hosts) {
            BlockState rich = in(host, ore, false);
            BlockState poor = in(host, ore, true);
            if (poor != rich) {
                targets.add(OreConfiguration.target(new RandomBlockMatchTest(host, poorShare), poor));
            }
            targets.add(OreConfiguration.target(new BlockMatchTest(host), rich));
        }
        return new OreConfiguration(targets.build(), config.size, config.discardChanceOnAirExposure);
    }

    public static BlockState in(Block host, Block ore, boolean poor) {
        return STATES.computeIfAbsent(new Key(host, ore, poor), OreVariants::find);
    }

    public static boolean is(Block block, Block ore) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        Identifier wanted = BuiltInRegistries.BLOCK.getKey(ore);
        return block == ore || (id.getNamespace().equals(wanted.getNamespace()) || id.getNamespace().equals(IgnemAdFerrum.MODID))
                && id.getPath().endsWith("_" + wanted.getPath());
    }

    public static boolean poor(Block block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        return name.startsWith("poor_") || name.contains("_poor_");
    }

    private static BlockState find(Key key) {
        Identifier host = BuiltInRegistries.BLOCK.getKey(key.host());
        Identifier ore = BuiltInRegistries.BLOCK.getKey(key.ore());
        String prefix = key.host() == Blocks.STONE ? "" : key.host() == Blocks.TUFF ? DEEPSLATE : host.getPath() + "_";
        if (host.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) || host.getNamespace().equals(IgnemAdFerrum.MODID)) {
            for (String name : key.poor() ? List.of("poor_" + ore.getPath(), ore.getPath()) : List.of(ore.getPath())) {
                for (String namespace : List.of(ore.getNamespace(), IgnemAdFerrum.MODID)) {
                    Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(
                            Identifier.fromNamespaceAndPath(namespace, prefix + name));
                    if (block.isPresent()) {
                        return block.get().defaultBlockState();
                    }
                }
            }
        }
        return key.ore().defaultBlockState();
    }

    private static Block plain(Block ore) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(ore);
        return id.getPath().startsWith(DEEPSLATE)
                ? BuiltInRegistries.BLOCK.getOptional(id.withPath(id.getPath().substring(DEEPSLATE.length()))).orElse(ore) : ore;
    }
}
