package net.picklejar.ignemadferrum.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public record Gang(IntProvider size, WeightedList<Identifier> members) {
    public static final MapCodec<Gang> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IntProviders.codec(1, 16).fieldOf("size").forGetter(Gang::size),
            WeightedList.nonEmptyCodec(Identifier.CODEC).fieldOf("members").forGetter(Gang::members)
    ).apply(instance, Gang::new));
    private static final double SEES = 128;
    private static final double EYES = 1.6;
    private static final double EDGE_OF_VIEW = 0.2;

    public List<Identifier> roll(RandomSource random) {
        return Stream.generate(() -> members.getRandomOrThrow(random)).limit(size.sample(random)).toList();
    }

    public static boolean unseen(ServerLevel level, BlockPos pos) {
        Vec3 head = Vec3.atBottomCenterOf(pos).add(0, EYES, 0);
        return level.players().stream().filter(player -> !player.isSpectator()).noneMatch(player -> sees(level, player, head));
    }

    private static boolean sees(ServerLevel level, ServerPlayer player, Vec3 head) {
        Vec3 way = head.subtract(player.getEyePosition());
        return way.length() < SEES && way.normalize().dot(player.getLookAngle()) > EDGE_OF_VIEW
                && level.clip(new ClipContext(player.getEyePosition(), head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }
}
