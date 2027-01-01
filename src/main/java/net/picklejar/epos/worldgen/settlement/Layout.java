package net.picklejar.epos.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.storage.loot.LootTable;
import net.picklejar.epos.common.worldgen.GradientNoise;
import net.picklejar.epos.furniture.StockedBlockEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public record Layout(Map<String, Mark> key, List<List<String>> layers, Map<String, List<List<String>>> pieces,
                     List<WeightedList<List<Placed>>> groups, int sunk, Optional<String> sign, Optional<RoadStyle.Patch> ground,
                     boolean walled, boolean mirrored, Optional<Integer> door) {
    private static final int SIDE = 64;
    private static final int HIGHEST = 32;
    private static final int HEADROOM = 3;
    private static final double PATCH = 3.0;
    private static final int STANDS = 2;

    private static final Codec<List<List<String>>> LAYERS = Codec.string(0, SIDE).listOf(1, SIDE).listOf(1, HIGHEST);
    static final Codec<Layout> CODEC = RecordCodecBuilder.<Layout>create(instance -> instance.group(
            Codec.unboundedMap(Codec.string(1, 1), Mark.CODEC).fieldOf("key").forGetter(Layout::key),
            LAYERS.optionalFieldOf("layers", List.of(List.of(" "))).forGetter(Layout::layers),
            Codec.unboundedMap(Codec.STRING, LAYERS).optionalFieldOf("pieces", Map.of()).forGetter(Layout::pieces),
            WeightedList.nonEmptyCodec(Placed.CODEC.listOf()).listOf().optionalFieldOf("groups", List.of()).forGetter(Layout::groups),
            Codec.intRange(0, HIGHEST).optionalFieldOf("sunk", 0).forGetter(Layout::sunk),
            Codec.string(1, 1).optionalFieldOf("sign").forGetter(Layout::sign),
            RoadStyle.Patch.CODEC.optionalFieldOf("ground").forGetter(Layout::ground),
            Codec.BOOL.optionalFieldOf("walled", false).forGetter(Layout::walled),
            Codec.BOOL.optionalFieldOf("mirrored", false).forGetter(Layout::mirrored),
            Codec.intRange(0, 255).optionalFieldOf("door").forGetter(Layout::door)
    ).apply(instance, Layout::new)).validate(Layout::check);

    record Mark(BlockStateProvider block, Optional<CompoundTag> data, Optional<ResourceKey<LootTable>> loot, float chance, boolean flipped) {
        private Mark(BlockStateProvider block, Optional<CompoundTag> data, Optional<ResourceKey<LootTable>> loot, float chance) {
            this(block, data, loot, chance, false);
        }

        private Mark mirrored() {
            return new Mark(block, data, loot, chance, true);
        }

        private BlockState state(WorldGenLevel level, RandomSource random, BlockPos pos) {
            BlockState state = block.getState(level, random, pos);
            return flipped ? state.mirror(Mirror.FRONT_BACK) : state;
        }

        static final Codec<Mark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("block").forGetter(Mark::block),
                CompoundTag.CODEC.optionalFieldOf("data").forGetter(Mark::data),
                ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("loot").forGetter(Mark::loot),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Mark::chance)
        ).apply(instance, Mark::new));
    }

    record Placed(String piece, Vec3i at, float chance) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("piece").forGetter(Placed::piece),
                Vec3i.offsetCodec(SIDE).fieldOf("at").forGetter(Placed::at),
                Codec.floatRange(0.0F, 1.0F).optionalFieldOf("chance", 1.0F).forGetter(Placed::chance)
        ).apply(instance, Placed::new));
    }

    private static DataResult<Layout> check(Layout layout) {
        Optional<String> unknown = Stream.concat(Stream.of(layout.layers), layout.pieces.values().stream()).flatMap(List::stream).flatMap(List::stream)
                .flatMapToInt(String::chars).mapToObj(Character::toString)
                .filter(mark -> !mark.equals(" ") && !layout.key.containsKey(mark) && !layout.sign.equals(Optional.of(mark))).findFirst();
        if (unknown.isPresent()) {
            return DataResult.error(() -> "Layout has no key for '" + unknown.get() + "'");
        }
        return layout.groups.stream().flatMap(group -> group.unwrap().stream()).flatMap(choice -> choice.value().stream())
                .filter(placed -> !layout.fits(placed)).findFirst()
                .map(placed -> DataResult.<Layout>error(() -> "Layout piece '" + placed.piece() + "' is missing or sticks out at " + placed.at()))
                .orElseGet(() -> DataResult.success(layout));
    }

    private boolean fits(Placed placed) {
        List<List<String>> piece = pieces.get(placed.piece());
        return piece != null && Math.min(placed.at().getX(), Math.min(placed.at().getY(), placed.at().getZ())) >= 0
                && placed.at().getX() + width(piece) <= width() && placed.at().getZ() + depth(piece) <= depth()
                && placed.at().getY() + piece.size() <= HIGHEST;
    }

    Layout built(RandomSource random) {
        return built(random, mirrored && random.nextBoolean());
    }

    static Layout pick(WeightedList<Layout> layouts, RandomSource random, double luck) {
        List<Weighted<Layout>> all = layouts.unwrap();
        double left = luck * all.stream().mapToInt(Weighted::weight).sum();
        int next = 0;
        while (next < all.size() - 1 && left >= all.get(next).weight()) {
            left -= all.get(next++).weight();
        }
        Layout layout = all.get(next).value();
        return layout.built(random, layout.mirrored && left * 2.0 < all.get(next).weight());
    }

    private Layout built(RandomSource random, boolean flipped) {
        if (groups.isEmpty() && !flipped) {
            return this;
        }
        List<List<StringBuilder>> drawn = new ArrayList<>();
        draw(drawn, layers, Vec3i.ZERO, width(), depth());
        for (WeightedList<List<Placed>> group : groups) {
            for (Placed placed : group.getRandomOrThrow(random)) {
                if (random.nextFloat() < placed.chance()) {
                    draw(drawn, pieces.get(placed.piece()), placed.at(), width(), depth());
                }
            }
        }
        if (!flipped) {
            return new Layout(key, rows(drawn), Map.of(), List.of(), sunk, sign, ground, walled, false, door);
        }
        drawn.forEach(rows -> rows.forEach(StringBuilder::reverse));
        Map<String, Mark> marks = new HashMap<>();
        key.forEach((name, mark) -> marks.put(name, mark.mirrored()));
        return new Layout(Map.copyOf(marks), rows(drawn), Map.of(), List.of(), sunk, sign, ground, walled, false, door.map(side -> width() - 1 - side));
    }

    private static List<List<String>> rows(List<List<StringBuilder>> drawn) {
        return drawn.stream().map(rows -> rows.stream().map(StringBuilder::toString).toList()).toList();
    }

    Layout with(Map<String, Mark> marks) {
        Map<String, Mark> merged = new HashMap<>(key);
        merged.putAll(marks);
        return new Layout(Map.copyOf(merged), layers, pieces, groups, sunk, sign, ground, walled, mirrored, door);
    }

    private void draw(List<List<StringBuilder>> drawn, List<List<String>> piece, Vec3i at, int width, int depth) {
        while (drawn.size() < at.getY() + piece.size()) {
            drawn.add(Stream.generate(() -> new StringBuilder(" ".repeat(width))).limit(depth).toList());
        }
        for (int layer = 0; layer < piece.size(); layer++) {
            for (int deep = 0; deep < piece.get(layer).size(); deep++) {
                String row = piece.get(layer).get(deep);
                for (int side = 0; side < row.length(); side++) {
                    if (row.charAt(side) != ' ') {
                        drawn.get(at.getY() + layer).get(at.getZ() + deep).setCharAt(at.getX() + side, row.charAt(side));
                    }
                }
            }
        }
    }

    int width() {
        return width(layers);
    }

    private static int width(List<List<String>> layers) {
        return layers.stream().flatMap(List::stream).mapToInt(String::length).max().orElse(0);
    }

    int depth() {
        return depth(layers);
    }

    private static int depth(List<List<String>> layers) {
        return layers.stream().mapToInt(List::size).max().orElse(0);
    }

    private String at(int side, int layer, int deep) {
        List<String> rows = layer >= 0 && layer < layers.size() ? layers.get(layer) : List.of();
        return deep >= rows.size() || side >= rows.get(deep).length() ? " " : rows.get(deep).substring(side, side + 1);
    }

    void column(WorldGenLevel level, BlockPos ground, int side, int deep, Direction inward, Optional<Identifier> land) {
        RandomSource random = RandomSource.create(level.getSeed() ^ Mth.getSeed(ground.getX(), 61, ground.getZ()));
        this.ground.filter(patch -> 0.5 + GradientNoise.sample(level.getSeed(), ground.getX() / PATCH, ground.getZ() / PATCH) < patch.chance())
                .ifPresent(patch -> level.setBlock(ground, patch.blocks().getState(level, random, ground), 2));
        for (int layer = 0; layer < Math.max(sunk + HEADROOM, layers.size()); layer++) {
            BlockPos pos = ground.above(layer - sunk + 1);
            Optional<Mark> mark = Optional.ofNullable(key.get(at(side, layer, deep))).filter(found -> random.nextFloat() < found.chance());
            if (mark.isEmpty()) {
                if (layer >= sunk && !level.isEmptyBlock(pos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                continue;
            }
            BlockState state = Room.rotated(mark.get().state(level, random, pos), inward);
            level.setBlock(pos, state, 2);
            if (!state.hasProperty(BlockStateProperties.BED_PART)) {
                level.getChunk(pos).markPosForPostprocessing(pos);
            }
            Room.fill(level, pos, mark.get().data());
            if (land.isPresent() && mark.get().loot().isPresent() && level.getBlockEntity(pos) instanceof StockedBlockEntity stocked) {
                stocked.stock(mark.get().loot().get(), level.getSeed() ^ Mth.getSeed(pos), land.get());
            }
        }
    }

    boolean stands(int side, int deep) {
        return IntStream.rangeClosed(sunk - 1, sunk + STANDS).anyMatch(layer -> !at(side, layer, deep).equals(" "));
    }

    boolean bare(int side, int deep) {
        return IntStream.range(0, layers.size()).allMatch(layer -> at(side, layer, deep).equals(" "));
    }

    Optional<Integer> signed(int side, int deep) {
        for (int layer = 0; layer < layers.size(); layer++) {
            if (sign.equals(Optional.of(at(side, layer, deep)))) {
                return Optional.of(layer - sunk + 1);
            }
        }
        return Optional.empty();
    }
}
