package net.picklejar.epos.entity.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import org.jspecify.annotations.Nullable;

public final class CreatureActs {
    private static final DeferredRegister<MapCodec<? extends CreatureAct>> ACTS = DeferredRegister.create(CreatureAct.REGISTRY, Epos.MODID);
    private static final Registry<MapCodec<? extends CreatureAct>> REGISTRY = ACTS.makeRegistry(builder -> { });
    static final MapCodec<CreatureAct> CODEC = REGISTRY.byNameCodec().dispatchMap("type", CreatureAct::codec, codec -> codec);

    private static final Codec<Double> SPEED = Codec.doubleRange(0.1, 4);
    private static final Codec<Double> BLOCKS = Codec.doubleRange(0, 64);
    private static final Codec<HolderSet<EntityType<?>>> ENTITIES = RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE);

    private CreatureActs() {
    }

    public static void register(IEventBus modEventBus) {
        ACTS.register("nothing", () -> Simple.NOTHING.codec);
        ACTS.register("swim", () -> Simple.SWIM.codec);
        ACTS.register("look_around", () -> Simple.LOOK_AROUND.codec);
        ACTS.register("look_at_players", () -> LookAtPlayers.CODEC);
        ACTS.register("stroll", () -> Stroll.CODEC);
        ACTS.register("graze", () -> Graze.CODEC);
        ACTS.register("herd", () -> Herd.CODEC);
        ACTS.register("attack", () -> Attack.CODEC);
        ACTS.register("fight_back", () -> FightBack.CODEC);
        ACTS.register("hunt", () -> Hunt.CODEC);
        ACTS.register("flee", () -> Flee.CODEC);
        ACTS.register("wary", () -> Wary.CODEC);
        ACTS.register(modEventBus);
        modEventBus.addListener(CreatureKind::registries);
        modEventBus.addListener(CreatureVariant::registries);
    }

    private enum Simple implements CreatureAct {
        NOTHING, SWIM, LOOK_AROUND;

        private final MapCodec<CreatureAct> codec = MapCodec.unit(this);

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return codec;
        }

        @Override
        public @Nullable Goal goal(Creature creature) {
            return switch (this) {
                case NOTHING -> null;
                case SWIM -> new FloatGoal(creature);
                case LOOK_AROUND -> new RandomLookAroundGoal(creature);
            };
        }
    }

    private record LookAtPlayers(double within) implements CreatureAct {
        private static final MapCodec<LookAtPlayers> CODEC = BLOCKS.optionalFieldOf("within", 10.0).xmap(LookAtPlayers::new, LookAtPlayers::within);

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Creature creature) {
            return new LookAtPlayerGoal(creature, Player.class, (float) within);
        }
    }

    private record Stroll(double speed) implements CreatureAct {
        private static final MapCodec<Stroll> CODEC = SPEED.optionalFieldOf("speed", 0.7).xmap(Stroll::new, Stroll::speed);

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Creature creature) {
            return new WaterAvoidingRandomStrollGoal(creature, speed);
        }
    }

    private record Graze(String move, float chance, Optional<HolderSet<Block>> on) implements CreatureAct {
        private static final MapCodec<Graze> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("move", "graze").forGetter(Graze::move),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 0.006F).forGetter(Graze::chance),
                RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("on").forGetter(Graze::on)
        ).apply(instance, Graze::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        private boolean food(BlockState ground) {
            return on.map(ground::is).orElseGet(() -> ground.is(BlockTags.GRASS_BLOCKS));
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                {
                    setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
                }

                @Override
                public boolean canUse() {
                    return !creature.moving() && creature.getTarget() == null && creature.onGround() && creature.getRandom().nextFloat() < chance
                            && food(creature.level().getBlockState(creature.blockPosition().below()));
                }

                @Override
                public boolean canContinueToUse() {
                    return creature.moving() && creature.moveName().equals(move) && creature.getTarget() == null;
                }

                @Override
                public void start() {
                    creature.start(move, true);
                }

                @Override
                public void stop() {
                    if (creature.moveName().equals(move)) {
                        creature.start("");
                    }
                }
            };
        }
    }

    private record Herd(double within, double apart, double speed) implements CreatureAct {
        private static final MapCodec<Herd> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BLOCKS.optionalFieldOf("within", 24.0).forGetter(Herd::within),
                BLOCKS.optionalFieldOf("apart", 8.0).forGetter(Herd::apart),
                SPEED.optionalFieldOf("speed", 0.9).forGetter(Herd::speed)
        ).apply(instance, Herd::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                private @Nullable Creature mate;

                {
                    setFlags(EnumSet.of(Flag.MOVE));
                }

                @Override
                public boolean canUse() {
                    if (creature.moving() || creature.getRandom().nextInt(60) != 0) {
                        return false;
                    }
                    mate = creature.herd(within).stream().min(Comparator.comparingDouble(creature::distanceToSqr)).orElse(null);
                    return mate != null && creature.distanceTo(mate) > apart;
                }

                @Override
                public boolean canContinueToUse() {
                    return mate != null && mate.isAlive() && creature.distanceTo(mate) > apart / 2 && !creature.getNavigation().isDone();
                }

                @Override
                public void start() {
                    if (mate != null) {
                        creature.getNavigation().moveTo(mate, speed);
                    }
                }

                @Override
                public void stop() {
                    mate = null;
                    creature.getNavigation().stop();
                }
            };
        }
    }

    private record Attack(List<String> moves, double speed, double startsWithin) implements CreatureAct {
        private static final MapCodec<Attack> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.nonEmptyList(Codec.STRING.listOf()).optionalFieldOf("moves", List.of("attack")).forGetter(Attack::moves),
                SPEED.optionalFieldOf("speed", 1.6).forGetter(Attack::speed),
                BLOCKS.optionalFieldOf("starts_within", 0.9).forGetter(Attack::startsWithin)
        ).apply(instance, Attack::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                {
                    setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
                }

                @Override
                public boolean canUse() {
                    LivingEntity target = creature.getTarget();
                    return target != null && target.isAlive() && !Creature.harmless(target);
                }

                @Override
                public boolean requiresUpdateEveryTick() {
                    return true;
                }

                @Override
                public void stop() {
                    creature.getNavigation().stop();
                }

                @Override
                public void tick() {
                    LivingEntity target = creature.getTarget();
                    if (target == null || creature.busy()) {
                        return;
                    }
                    creature.getLookControl().setLookAt(target);
                    if (creature.reaches(target, startsWithin)) {
                        creature.getNavigation().stop();
                        creature.face(target);
                        if (creature.ready() && creature.getSensing().hasLineOfSight(target)) {
                            creature.strike(target, moves.get(creature.getRandom().nextInt(moves.size())));
                        }
                    } else if (creature.tickCount % 5 == 0) {
                        creature.getNavigation().moveTo(target, speed);
                    }
                }
            };
        }
    }

    private record FightBack(int ticks, double herdWithin) implements CreatureAct {
        private static final MapCodec<FightBack> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("for", 240).forGetter(FightBack::ticks),
                BLOCKS.optionalFieldOf("herd_within", 0.0).forGetter(FightBack::herdWithin)
        ).apply(instance, FightBack::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public @Nullable Goal goal(Creature creature) {
            return null;
        }

        @Override
        public void hurt(Creature creature, LivingEntity attacker) {
            creature.enrage(attacker, ticks);
            creature.herd(herdWithin).forEach(other -> other.enrage(attacker, ticks));
        }
    }

    private record Hunt(HolderSet<EntityType<?>> who, double within, int every, int ticks) implements CreatureAct {
        private static final MapCodec<Hunt> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ENTITIES.fieldOf("who").forGetter(Hunt::who),
                BLOCKS.optionalFieldOf("within", 16.0).forGetter(Hunt::within),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("every", 40).forGetter(Hunt::every),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("for", 400).forGetter(Hunt::ticks)
        ).apply(instance, Hunt::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                @Override
                public boolean canUse() {
                    if (creature.getTarget() == null && creature.getRandom().nextInt(reducedTickDelay(every)) == 0) {
                        nearest(creature, who, within, within).ifPresent(prey -> creature.enrage(prey, ticks));
                    }
                    return false;
                }
            };
        }
    }

    private record Flee(int ticks, double speed, double herdWithin, Optional<String> kick, double kickWithin) implements CreatureAct {
        private static final MapCodec<Flee> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("for", 160).forGetter(Flee::ticks),
                SPEED.optionalFieldOf("speed", 1.7).forGetter(Flee::speed),
                BLOCKS.optionalFieldOf("herd_within", 16.0).forGetter(Flee::herdWithin),
                Codec.STRING.optionalFieldOf("kick").forGetter(Flee::kick),
                BLOCKS.optionalFieldOf("kick_within", 1.8).forGetter(Flee::kickWithin)
        ).apply(instance, Flee::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        @Override
        public void hurt(Creature creature, LivingEntity attacker) {
            creature.fear(attacker, ticks);
            creature.herd(herdWithin).forEach(other -> other.fear(attacker, ticks));
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                {
                    setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
                }

                @Override
                public boolean canUse() {
                    return creature.threat() != null;
                }

                @Override
                public boolean requiresUpdateEveryTick() {
                    return true;
                }

                @Override
                public void stop() {
                    creature.getNavigation().stop();
                }

                @Override
                public void tick() {
                    LivingEntity threat = creature.threat();
                    CreatureKind.Move move = creature.move();
                    if (threat == null || move != null && move.hitsAt() > 0) {
                        return;
                    }
                    if (move != null) {
                        creature.start("");
                    }
                    if (kick.isPresent() && creature.reaches(threat, kickWithin) && creature.ready()
                            && creature.getSensing().hasLineOfSight(threat) && creature.strike(threat, kick.get())) {
                        return;
                    }
                    if (creature.getNavigation().isDone()) {
                        Vec3 away = DefaultRandomPos.getPosAway(creature, 18, 7, threat.position());
                        if (away != null) {
                            creature.getNavigation().moveTo(away.x, away.y, away.z, speed);
                        }
                    }
                }
            };
        }
    }

    private enum Then implements StringRepresentable {
        NOTHING, ATTACK, FLEE;

        private static final Codec<Then> CODEC = StringRepresentable.fromEnum(Then::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private record Wary(Optional<HolderSet<EntityType<?>>> who, double within, double sneakingWithin, Optional<String> move, Optional<Identifier> sound,
            Then then, int ticks, int every, double herdWithin) implements CreatureAct {
        private static final MapCodec<Wary> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ENTITIES.optionalFieldOf("who").forGetter(Wary::who),
                BLOCKS.optionalFieldOf("within", 6.0).forGetter(Wary::within),
                BLOCKS.optionalFieldOf("sneaking_within", 0.0).forGetter(Wary::sneakingWithin),
                Codec.STRING.optionalFieldOf("move").forGetter(Wary::move),
                Identifier.CODEC.optionalFieldOf("sound").forGetter(Wary::sound),
                Then.CODEC.optionalFieldOf("then", Then.FLEE).forGetter(Wary::then),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("for", 160).forGetter(Wary::ticks),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("every", 300).forGetter(Wary::every),
                BLOCKS.optionalFieldOf("herd_within", 0.0).forGetter(Wary::herdWithin)
        ).apply(instance, Wary::new));

        @Override
        public MapCodec<? extends CreatureAct> codec() {
            return CODEC;
        }

        private void answer(Creature creature, LivingEntity to) {
            switch (then) {
                case NOTHING -> { }
                case ATTACK -> {
                    creature.enrage(to, ticks);
                    creature.herd(herdWithin).forEach(other -> other.enrage(to, ticks));
                }
                case FLEE -> {
                    creature.fear(to, ticks);
                    creature.herd(herdWithin).forEach(other -> other.fear(to, ticks));
                }
            }
        }

        @Override
        public Goal goal(Creature creature) {
            return new Goal() {
                private @Nullable LivingEntity seen;
                private int again;

                {
                    setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
                }

                @Override
                public boolean canUse() {
                    if (creature.tickCount < again || !creature.ready() || creature.getTarget() != null || creature.threat() != null
                            || !creature.onGround() || creature.getRandom().nextInt(5) != 0) {
                        return false;
                    }
                    seen = nearest(creature, who.orElse(null), within, sneakingWithin).orElse(null);
                    return seen != null;
                }

                @Override
                public void start() {
                    again = creature.tickCount + every;
                    sound.ifPresent(creature::say);
                    move.ifPresent(creature::start);
                }

                @Override
                public boolean canContinueToUse() {
                    return move.isPresent() && creature.moveName().equals(move.get()) && seen != null && seen.isAlive()
                            && creature.threat() == null && creature.getTarget() == null;
                }

                @Override
                public boolean requiresUpdateEveryTick() {
                    return true;
                }

                @Override
                public void tick() {
                    if (seen != null) {
                        creature.face(seen);
                    }
                }

                @Override
                public void stop() {
                    if (creature.threat() == null && creature.getTarget() == null) {
                        if (move.isPresent() && creature.moveName().equals(move.get())) {
                            creature.start("");
                        }
                        if (seen != null && seen.isAlive() && creature.distanceTo(seen) < within) {
                            answer(creature, seen);
                        }
                    }
                    seen = null;
                }
            };
        }
    }

    private static Optional<LivingEntity> nearest(Creature creature, @Nullable HolderSet<EntityType<?>> who, double within, double sneakingWithin) {
        return creature.level().getEntitiesOfClass(LivingEntity.class, creature.getBoundingBox().inflate(within), other -> other != creature
                        && other.isAlive() && (who == null ? other instanceof Player : who.contains(other.typeHolder())) && !Creature.harmless(other)
                        && (!other.isCrouching() || creature.distanceTo(other) < sneakingWithin) && creature.getSensing().hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(creature::distanceToSqr));
    }
}
