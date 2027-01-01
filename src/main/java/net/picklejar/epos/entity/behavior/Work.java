package net.picklejar.epos.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.entity.Person;
import org.jspecify.annotations.Nullable;

public record Work(HolderSet<Block> blocks, double speed, int within, int lasts, int rests, int stroke, Optional<Holder<SoundEvent>> sound,
                   Optional<ParticleOptions> particle, Acts.When when) implements Act {
    static final MapCodec<Work> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("blocks").forGetter(Work::blocks),
            Acts.SPEED.optionalFieldOf("speed", 0.85).forGetter(Work::speed),
            Codec.intRange(1, 32).optionalFieldOf("within", 12).forGetter(Work::within),
            Codec.intRange(1, 24000).optionalFieldOf("lasts", 500).forGetter(Work::lasts),
            Codec.intRange(0, 24000).optionalFieldOf("rests", 500).forGetter(Work::rests),
            Codec.intRange(5, 1200).optionalFieldOf("stroke", 25).forGetter(Work::stroke),
            SoundEvent.CODEC.optionalFieldOf("sound").forGetter(Work::sound),
            ParticleTypes.CODEC.optionalFieldOf("particle").forGetter(Work::particle),
            Acts.When.CODEC.optionalFieldOf("when", Acts.When.DAY).forGetter(Work::when)
    ).apply(instance, Work::new));

    @Override
    public MapCodec<? extends Act> codec() {
        return CODEC;
    }

    @Override
    public Goal goal(Person person) {
        return new Working(person, this);
    }

    private static final class Working extends Errand {
        private static final int NEAREST = 8;
        private static final int SPARKS = 4;
        private static final float LOUD = 0.5F;

        private final Work way;
        private int worked;

        private Working(Person person, Work way) {
            super(person, way.speed(), way.within());
            this.way = way;
        }

        @Override
        protected boolean suits(BlockState state) {
            return state.is(way.blocks());
        }

        @Override
        protected boolean due() {
            return way.when().now(person);
        }

        private boolean ripe(BlockPos pos) {
            BlockState state = level().getBlockState(pos);
            return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        }

        @Override
        protected @Nullable BlockPos choose(List<BlockPos> places) {
            List<BlockPos> some = places.stream().filter(this::ripe).limit(NEAREST).toList();
            some = some.isEmpty() ? places.stream().limit(NEAREST).toList() : some;
            return some.isEmpty() ? null : some.get(person.getRandom().nextInt(some.size()));
        }

        @Override
        protected void arrive() {
            worked = 0;
        }

        @Override
        protected boolean busy() {
            Vec3 at = Vec3.atCenterOf(place);
            person.getLookControl().setLookAt(at.x, at.y, at.z);
            if (++worked % way.stroke() == 0) {
                person.swing(InteractionHand.MAIN_HAND);
                way.sound().ifPresent(sound -> level().playSound(null, place, sound.value(), SoundSource.NEUTRAL, LOUD, 0.9F + person.getRandom().nextFloat() * 0.2F));
                way.particle().ifPresent(particle -> level().sendParticles(particle, at.x, place.getY() + 1, at.z, SPARKS, 0.2, 0.05, 0.2, 0.02));
            }
            if (worked < way.lasts()) {
                return suits(level().getBlockState(place));
            }
            finish();
            return false;
        }

        private void finish() {
            BlockState state = level().getBlockState(place);
            if (state.getBlock() instanceof CropBlock crop) {
                if (!crop.isMaxAge(state)) {
                    return;
                }
                level().levelEvent(2001, place, Block.getId(state));
                level().setBlock(place, crop.getStateForAge(0), Block.UPDATE_ALL);
            }
            person.makes();
        }

        @Override
        protected int rests() {
            return way.rests() == 0 ? 0 : way.rests() / 2 + person.getRandom().nextInt(way.rests());
        }
    }
}
