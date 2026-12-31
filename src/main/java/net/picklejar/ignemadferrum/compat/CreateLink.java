package net.picklejar.ignemadferrum.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.Turning;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class CreateLink {
    private static final String KINETICS = "com.simibubi.create.content.kinetics.base.";

    private CreateLink() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        if (!ModList.get().isLoaded("create")) {
            return;
        }
        try {
            Class<?> kinetic = Class.forName(KINETICS + "KineticBlockEntity");
            Class<?> rotating = Class.forName(KINETICS + "IRotate");
            MethodHandle speed = MethodHandles.publicLookup().findVirtual(kinetic, "getSpeed", MethodType.methodType(float.class))
                    .asType(MethodType.methodType(float.class, Object.class));
            MethodHandle shaft = MethodHandles.publicLookup().findVirtual(rotating, "hasShaftTowards",
                    MethodType.methodType(boolean.class, LevelReader.class, BlockPos.class, BlockState.class, Direction.class))
                    .asType(MethodType.methodType(boolean.class, Object.class, LevelReader.class, BlockPos.class, BlockState.class, Direction.class));
            Block[] blocks = BuiltInRegistries.BLOCK.stream().filter(rotating::isInstance).toArray(Block[]::new);
            event.registerBlock(Turning.BLOCK, (level, pos, state, entity, side) -> kinetic.isInstance(entity) && turns(shaft, level, pos, state, side)
                    ? () -> speed(speed, entity) : null, blocks);
        } catch (ReflectiveOperationException exception) {
            IgnemAdFerrum.LOGGER.warn("Create is installed, but its shafts cannot turn millstones: {}", exception.toString());
        }
    }

    private static boolean turns(MethodHandle shaft, LevelReader level, BlockPos pos, BlockState state, Direction side) {
        try {
            return (boolean) shaft.invokeExact((Object) state.getBlock(), level, pos, state, side);
        } catch (Throwable failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static float speed(MethodHandle speed, Object entity) {
        try {
            return (float) speed.invokeExact(entity);
        } catch (Throwable failure) {
            throw new IllegalStateException(failure);
        }
    }
}
