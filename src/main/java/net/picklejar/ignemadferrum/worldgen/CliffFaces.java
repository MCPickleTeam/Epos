package net.picklejar.ignemadferrum.worldgen;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;

public final class CliffFaces {
    private static final int SOIL_DEPTH = 12;

    private final MapDescriptor.Cliffs style;
    private final Identifier noise;
    private final Map<Identifier, MapDescriptor.Face> faces = new HashMap<>();

    CliffFaces(MapDescriptor.Cliffs style) {
        this.style = style;
        this.noise = Identifier.parse(style.noise());
        for (MapDescriptor.Face face : style.faces()) {
            faces.put(Identifier.parse(face.rock()), face);
        }
    }

    int reach() {
        return style.reach();
    }

    int drop() {
        return style.drop();
    }

    int depth() {
        return style.depth();
    }

    Identifier noise() {
        return noise;
    }

    double turf() {
        return style.turf();
    }

    boolean ownFace(TerrumbraMapData.SurfaceMaterialProfile profile) {
        return profile.strata() != null || profile.patches().stream()
                .anyMatch(patch -> patch.minNeighborHeightDifference() != null && !faces.containsKey(patch.block()));
    }

    MapDescriptor.Face faceOf(TerrumbraMapData.SurfaceMaterialProfile profile, ChunkAccess chunk, int blockX, int surfaceY, int blockZ) {
        if (profile.rockLayers() == null) {
            for (TerrumbraMapData.PatchMaterial patch : profile.patches()) {
                if (patch.minNeighborHeightDifference() != null && faces.containsKey(patch.block())) {
                    return faces.get(patch.block());
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = surfaceY; y > surfaceY - SOIL_DEPTH; y--) {
            BlockState state = chunk.getBlockState(pos.set(blockX, y, blockZ));
            if (!state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
                return faces.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            }
        }
        return null;
    }

    MapDescriptor.Face seam(MapDescriptor.Face face, double stretch) {
        return face.seam().filter(seam -> stretch >= 1.0 - seam.share())
                .map(seam -> faces.get(Identifier.parse(seam.rock()))).orElse(face);
    }
}
