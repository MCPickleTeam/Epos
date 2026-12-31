package net.picklejar.epos.entity.behavior;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Person;
import org.jspecify.annotations.Nullable;

public interface Act {
    ResourceKey<Registry<MapCodec<? extends Act>>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "act"));

    MapCodec<? extends Act> codec();

    @Nullable Goal goal(Person person);

    default boolean targeting() {
        return false;
    }

    default boolean threatens(Person person, Player player) {
        return false;
    }
}
