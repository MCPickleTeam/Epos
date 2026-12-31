package net.picklejar.ignemadferrum.vat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.fire.Burning;
import net.picklejar.ignemadferrum.fire.CharcoalPileBlock;
import net.picklejar.ignemadferrum.fire.EmberBlock;
import net.picklejar.ignemadferrum.wood.FirewoodBlock;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public record Dripping(Fluid fluid, int amount) {
    private static final Codec<Dripping> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Dripping::fluid),
            Codec.intRange(1, 1000).fieldOf("amount").forGetter(Dripping::amount)).apply(instance, Dripping::new));
    public static final DataMapType<Block, Dripping> MAP = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "drips"), Registries.BLOCK, CODEC).synced(CODEC, false).build();
    public static final TagKey<Block> CATCHES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "catches_drips"));
    private static final int FARTHEST = 256;

    public static void from(ServerLevel level, BlockPos pos, BlockState wood, double pieces) {
        Dripping dripping = wood.typeHolder().getData(MAP);
        if (dripping == null) {
            return;
        }
        double wanted = dripping.amount * pieces * ModConfigs.getGameplay().getTarYield();
        int left = (int) wanted + (level.getRandom().nextDouble() < wanted % 1 ? 1 : 0);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(pos);
        seen.add(pos);
        while (left > 0 && !next.isEmpty() && seen.size() < FARTHEST) {
            BlockPos at = next.poll();
            for (Direction way : Direction.values()) {
                BlockPos to = at.relative(way);
                if (way == Direction.UP || !level.isLoaded(to) || !seen.add(to)) {
                    continue;
                }
                BlockState there = level.getBlockState(to);
                if (way == Direction.DOWN && there.is(CATCHES)) {
                    left -= caught(level, to, dripping.fluid, left);
                } else if (carries(there)) {
                    next.add(to);
                }
            }
        }
    }

    private static boolean carries(BlockState state) {
        return state.getBlock() instanceof EmberBlock || state.getBlock() instanceof FirewoodBlock || state.getBlock() instanceof CharcoalPileBlock || state.is(Burning.CHARRED_WOOD);
    }

    private static int caught(ServerLevel level, BlockPos pos, Fluid fluid, int amount) {
        var tank = level.getCapability(Capabilities.Fluid.BLOCK, pos, Direction.UP);
        if (tank == null) {
            return 0;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int caught = tank.insert(FluidResource.of(fluid), amount, transaction);
            transaction.commit();
            return caught;
        }
    }
}
