package net.picklejar.ignemadferrum.movement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.Stamina;
import org.jspecify.annotations.Nullable;

public record Wading(float walk, float fall, float climb, float staminaWalk, float staminaClimb) {
    private static final Codec<Wading> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0, 1).optionalFieldOf("walk", 1.0F).forGetter(Wading::walk),
            Codec.floatRange(0, 1).optionalFieldOf("fall", 1.0F).forGetter(Wading::fall),
            Codec.floatRange(0, 20).optionalFieldOf("climb", 0.0F).forGetter(Wading::climb),
            Codec.floatRange(0, 1000).optionalFieldOf("stamina_walk", 0.0F).forGetter(Wading::staminaWalk),
            Codec.floatRange(0, 1000).optionalFieldOf("stamina_climb", 0.0F).forGetter(Wading::staminaClimb)).apply(instance, Wading::new));
    public static final DataMapType<Block, Wading> MAP = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "wading"), Registries.BLOCK, CODEC).synced(CODEC, false).build();
    private static final TagKey<EntityType<?>> THROUGH_THICKETS =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "through_thickets"));
    private static final int RUSTLE_TICKS = 9;
    private static final double TICKS = 20;
    private static final double STILL = 1.0E-4;
    private static final double LONGEST_STEP = 1.0;

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(MAP));
        NeoForge.EVENT_BUS.addListener(Wading::onTick);
    }

    public static boolean passes(Entity entity, BlockState state) {
        if (entity instanceof Player) {
            return of(state) != null;
        }
        return entity.typeHolder().is(THROUGH_THICKETS) && state.is(BlockTags.LEAVES);
    }

    public static @Nullable Wading of(BlockState state) {
        return state.isAir() ? null : state.typeHolder().getData(MAP);
    }

    public static @Nullable Wading through(Player player) {
        BlockState state = around(player);
        return state == null ? null : of(state);
    }

    private static @Nullable BlockState around(Player player) {
        if (player.isSpectator() || player.getAbilities().flying || player.isPassenger()) {
            return null;
        }
        Level level = player.level();
        AABB box = player.getBoundingBox().expandTowards(0, Math.min(0, motion(player).y), 0).deflate(STILL);
        BlockState thickest = null;
        float walk = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(box)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            Wading wading = of(state);
            if (wading != null && wading.walk < walk) {
                thickest = state;
                walk = wading.walk;
            }
        }
        return thickest;
    }

    private static Vec3 motion(Player player) {
        return player.level().isClientSide() ? player.getDeltaMovement() : player.getKnownMovement();
    }

    private static void onTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        BlockState state = around(player);
        if (state == null) {
            return;
        }
        Wading wading = of(state);
        Vec3 moved = motion(player);
        if (moved.y >= 0) {
            player.resetFallDistance();
        } else {
            player.fallDistance *= wading.fall * wading.fall;
        }
        double spent = Math.min(LONGEST_STEP, moved.horizontalDistance()) * wading.staminaWalk
                + Math.clamp(moved.y, 0, LONGEST_STEP) * wading.staminaClimb;
        if (spent > STILL) {
            Stamina.spend(player, spent);
        }
        if (player.tickCount % RUSTLE_TICKS == 0 && moved.lengthSqr() > STILL) {
            SoundType sound = state.getSoundType(player.level(), player.blockPosition(), player);
            RandomSource random = player.getRandom();
            player.level().playSound(null, player.blockPosition(), sound.getStepSound(), SoundSource.BLOCKS, sound.getVolume() * 0.5F,
                    sound.getPitch() * (0.85F + random.nextFloat() * 0.3F));
        }
    }

    public double climbed() {
        return climb / TICKS;
    }
}
