package net.picklejar.epos.entity.creature;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.picklejar.epos.Epos;
import org.jspecify.annotations.Nullable;

public interface CreatureAct {
    ResourceKey<Registry<MapCodec<? extends CreatureAct>>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Epos.MODID, "creature_act"));

    MapCodec<? extends CreatureAct> codec();

    @Nullable Goal goal(Creature creature);

    default void hurt(Creature creature, LivingEntity attacker) {
    }
}
