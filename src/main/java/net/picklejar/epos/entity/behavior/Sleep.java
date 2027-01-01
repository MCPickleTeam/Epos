package net.picklejar.epos.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.furniture.Seat;
import net.picklejar.epos.handler.ServerState;
import org.jspecify.annotations.Nullable;

public record Sleep(int from, int to, double speed, int within) implements Act {
    static final MapCodec<Sleep> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(0, 23999).optionalFieldOf("from", 12800).forGetter(Sleep::from),
            Codec.intRange(0, 23999).optionalFieldOf("to", 23000).forGetter(Sleep::to),
            Acts.SPEED.optionalFieldOf("speed", 0.9).forGetter(Sleep::speed),
            Codec.intRange(1, 32).optionalFieldOf("within", 16).forGetter(Sleep::within)
    ).apply(instance, Sleep::new));
    private static final Map<GlobalPos, UUID> BEDS = ServerState.perServer(new HashMap<>());
    private static final float ANGERS = -2;

    @Override
    public MapCodec<? extends Act> codec() {
        return CODEC;
    }

    @Override
    public Goal goal(Person person) {
        return new Sleeping(person, this);
    }

    public static void rouse(Person person, Player player) {
        up(person);
        person.getLookControl().setLookAt(player);
        if (person.voice() != null) {
            person.voice().bark("woken");
        }
        if (person.once(player, "woken")) {
            person.think(player, ANGERS);
        }
    }

    private static void up(Person person) {
        if (person.isSleeping()) {
            person.stopSleeping();
        }
        if (person.asleep()) {
            person.dozes(false);
            person.stopRiding();
        }
    }

    private static final class Sleeping extends Errand {
        private static final int LISTENS_EVERY = 10;
        private static final int STAYS_UP = 400;
        private static final int APART = 900;
        private static final double HEARS = 4;
        private static final double STILL = 0.0004;
        private static final float WAKES = 0.12F;
        private static final float WAKES_FROM_RUNNING = 0.5F;

        private final Sleep way;

        private Sleeping(Person person, Sleep way) {
            super(person, way.speed(), way.within());
            this.way = way;
        }

        @Override
        protected boolean suits(BlockState state) {
            return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD;
        }

        @Override
        protected boolean due() {
            return between(hour(person, APART), way.from(), way.to());
        }

        @Override
        public boolean canUse() {
            if (person.isSleeping()) {
                if (due()) {
                    place = person.getSleepingPos().orElse(null);
                    return place != null;
                }
                person.stopSleeping();
            }
            return super.canUse();
        }

        @Override
        public void start() {
            if (person.isSleeping()) {
                BEDS.put(bed(place), person.getUUID());
                there = true;
            } else {
                super.start();
            }
        }

        private GlobalPos bed(BlockPos pos) {
            return GlobalPos.of(level().dimension(), pos);
        }

        private boolean free(BlockPos pos) {
            UUID owner = BEDS.get(bed(pos));
            return !level().getBlockState(pos).getValue(BedBlock.OCCUPIED)
                    && (owner == null || owner.equals(person.getUUID()) || !(level().getEntity(owner) instanceof LivingEntity other) || !other.isAlive());
        }

        @Override
        protected @Nullable BlockPos choose(List<BlockPos> places) {
            List<BlockPos> free = places.stream().filter(this::free).toList();
            BlockPos mine = free.stream().filter(pos -> person.getUUID().equals(BEDS.get(bed(pos)))).findFirst().orElse(free.isEmpty() ? null : free.getFirst());
            if (mine != null) {
                BEDS.put(bed(mine), person.getUUID());
            }
            return mine == null && level().getBlockState(person.getHomePosition()).getCollisionShape(level(), person.getHomePosition()).isEmpty() ? person.getHomePosition() : mine;
        }

        @Override
        protected void arrive() {
            if (!suits(level().getBlockState(place))) {
                person.dozes(true);
                Seat.floor(person);
            } else if (free(place)) {
                person.startSleeping(place);
            }
        }

        @Override
        protected boolean busy() {
            if (!person.asleep() || !person.isSleeping() && !person.isPassenger()) {
                return false;
            }
            if (!person.isSleeping()) {
                person.getLookControl().setLookAt(person.getX() + Math.sin(-Math.toRadians(person.yBodyRot)) * 0.4, person.getY(), person.getZ() + Math.cos(Math.toRadians(person.yBodyRot)) * 0.4);
            }
            if (person.tickCount % LISTENS_EVERY == 0) {
                for (Player player : level().getEntitiesOfClass(Player.class, person.getBoundingBox().inflate(HEARS), other -> other.isAlive() && !other.isSpectator() && !other.isCrouching())) {
                    if (player.getKnownMovement().horizontalDistanceSqr() > STILL && person.getRandom().nextFloat() < (player.isSprinting() ? WAKES_FROM_RUNNING : WAKES)) {
                        rouse(person, player);
                        return false;
                    }
                }
            }
            return true;
        }

        @Override
        protected int rests() {
            return STAYS_UP;
        }

        @Override
        public void stop() {
            super.stop();
            up(person);
        }
    }
}
