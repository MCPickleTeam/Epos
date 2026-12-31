package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.picklejar.ignemadferrum.common.worldgen.GradientNoise;

import java.util.Optional;

public record Mound(int rise, int steep, int gentle, int path, BlockStateProvider rock, Optional<Ditch> ditch) {
    private static final int LEDGE = 6;
    private static final int LEAST = 4;
    private static final int WAY_SIDE = 8;
    private static final double SPREAD = 15.0;
    private static final double LOBE = 9.0;
    private static final double GULLY = 6.0;
    private static final double RUNNEL = 22.0;
    private static final double WASH = 2.6;
    private static final double SINK = 0.35;
    private static final double BARE = 1.1;
    private static final double PATCH = 0.7;
    static final Codec<Mound> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 12).fieldOf("rise").forGetter(Mound::rise),
            Codec.intRange(1, 24).fieldOf("steep").forGetter(Mound::steep),
            Codec.intRange(1, 24).fieldOf("gentle").forGetter(Mound::gentle),
            Codec.intRange(0, 3).optionalFieldOf("path", 1).forGetter(Mound::path),
            BlockStateProvider.CODEC.fieldOf("rock").forGetter(Mound::rock),
            Ditch.CODEC.optionalFieldOf("ditch").forGetter(Mound::ditch)
    ).apply(instance, Mound::new));

    public record Ditch(int width, int depth, BlockStateProvider deck, BlockStateProvider post, BlockStateProvider rail) {
        static final Codec<Ditch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(2, 12).fieldOf("width").forGetter(Ditch::width),
                Codec.intRange(1, 8).fieldOf("depth").forGetter(Ditch::depth),
                BlockStateProvider.CODEC.fieldOf("deck").forGetter(Ditch::deck),
                BlockStateProvider.CODEC.fieldOf("post").forGetter(Ditch::post),
                BlockStateProvider.CODEC.fieldOf("rail").forGetter(Ditch::rail)
        ).apply(instance, Ditch::new));
    }

    int reach() {
        return Math.max(steep, gentle) + LEDGE + ditch.map(Ditch::width).orElse(0);
    }

    int floor(Terrain terrain, int half, int x, int z, int natural, int road) {
        int grown = natural + Math.max(Math.min(LEAST, rise), rise - (int) Math.max(0.0, terrain.prominence(x, z, half + reach())));
        return Math.clamp(grown, road + 1, road + Math.max(1, gentle * 2 / 3));
    }

    private static double noise(YardPlan yard, int salt, double x, double z) {
        return GradientNoise.sample(yard.x() * 31L + yard.z() + salt, x, z);
    }

    private double way(YardPlan yard, int x, int z) {
        return yard.forward(x, z) <= 0 ? 1.0
                : Terrain.ease((Math.abs(yard.side(x, z) - yard.door()) - path - 1.0) / WAY_SIDE);
    }

    private double ledge(YardPlan yard, int x, int z) {
        double wide = 1.0 + (LEDGE - 1.0) * Terrain.ease(0.4 + 0.8 * noise(yard, 1, x / LOBE, z / LOBE));
        return Mth.lerp(way(yard, x, z), 2.0, wide);
    }

    private double moat(YardPlan yard, int x, int z) {
        return ditch.map(cut -> Terrain.ease((yard.forward(x, z) - yard.building().depth() / 2) / 3.0) * cut.width()).orElse(0.0);
    }

    double ground(YardPlan yard, int x, int z, double around) {
        double out = yard.away(x, z) - ledge(yard, x, z);
        if (out <= 0.0) {
            return yard.floor();
        }
        double way = way(yard, x, z);
        double moat = moat(yard, x, z);
        double beyond = yard.floor() - (moat > 0.0 ? way * Math.max(0.0, yard.floor() - around) * SINK : 0.0);
        if (out < moat) {
            double across = out / moat;
            return Mth.lerp(across, yard.floor(), beyond) - moat / ditch.orElseThrow().width() * ditch.get().depth()
                    * Math.sin(Math.PI * across) * (1.0 + 0.25 * noise(yard, 2, x / GULLY, z / GULLY));
        }
        double run = Mth.lerp(way * Terrain.ease(0.5 + 0.9 * noise(yard, 0, x / SPREAD, z / SPREAD)), gentle, steep);
        double part = (out - moat) / run;
        if (part >= 1.0) {
            return around;
        }
        double turn = Math.atan2(z - yard.z(), x - yard.x()) * RUNNEL / GULLY;
        double worn = way * WASH * 4.0 * part * (1.0 - part) * (noise(yard, 3, turn, out / RUNNEL) + 0.15 * noise(yard, 4, x / GULLY, z / GULLY));
        return Mth.lerp(Mth.lerp(0.5, part, Terrain.ease(part)), beyond, around) + worn;
    }

    void bridge(WorldGenLevel level, Terrain terrain, YardPlan yard, int x, int z) {
        int out = yard.forward(x, z) - yard.building().depth() / 2 - 2;
        if (ditch.isEmpty() || out < 0 || out > ditch.get().width() || !yard.walked(x, z, path + 1)) {
            return;
        }
        BlockPos deck = new BlockPos(x, yard.floor(), z);
        boolean edge = !yard.walked(x, z, path);
        int ground = terrain.found(level, x, z);
        if (edge && out % 3 == 1) {
            for (int y = ground + 1; y < deck.getY(); y++) {
                level.setBlock(deck.atY(y), ditch.get().post().getState(level, level.getRandom(), deck), 2);
            }
        }
        level.setBlock(deck.atY(ground), rock.getState(level, level.getRandom(), deck), 2);
        BlockState joist = ditch.get().post().getState(level, level.getRandom(), deck);
        level.setBlock(deck, out % 3 == 1 && joist.hasProperty(BlockStateProperties.AXIS)
                ? joist.setValue(BlockStateProperties.AXIS, yard.front().getClockWise().getAxis())
                : ditch.get().deck().getState(level, level.getRandom(), deck), 2);
        level.setBlock(deck.above(), edge ? ditch.get().rail().getState(level, level.getRandom(), deck.above())
                : Blocks.AIR.defaultBlockState(), 2);
        level.getChunk(deck).markPosForPostprocessing(deck.above());
    }

    void bare(WorldGenLevel level, Terrain terrain, YardPlan yard, int x, int z) {
        double out = yard.away(x, z) - ledge(yard, x, z);
        if (out <= moat(yard, x, z) || out > reach() || yard.walked(x, z, path + 1)) {
            return;
        }
        double here = ground(yard, x, z, terrain.top(x, z));
        double slope = 0.0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nextX = x + side.getStepX();
            int nextZ = z + side.getStepZ();
            slope = Math.max(slope, here - ground(yard, nextX, nextZ, terrain.top(nextX, nextZ)));
        }
        if (slope + PATCH * noise(yard, 5, x / LOBE, z / LOBE) < BARE) {
            return;
        }
        BlockPos top = new BlockPos(x, terrain.found(level, x, z), z);
        for (int down = 0; down <= Mth.ceil(slope); down++) {
            BlockPos pos = top.below(down);
            level.setBlock(pos, rock.getState(level, level.getRandom(), pos), 2);
        }
    }
}
