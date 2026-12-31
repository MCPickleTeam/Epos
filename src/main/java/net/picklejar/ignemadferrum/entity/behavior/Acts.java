package net.picklejar.ignemadferrum.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Dread;
import net.picklejar.ignemadferrum.entity.Gang;
import net.picklejar.ignemadferrum.entity.Person;
import net.picklejar.ignemadferrum.faction.Faction;
import net.picklejar.ignemadferrum.faction.Reputation;

public final class Acts {
    private static final DeferredRegister<MapCodec<? extends Act>> ACTS = DeferredRegister.create(Act.REGISTRY, IgnemAdFerrum.MODID);
    private static final Registry<MapCodec<? extends Act>> REGISTRY = ACTS.makeRegistry(builder -> { });
    static final MapCodec<Act> CODEC = REGISTRY.byNameCodec().dispatchMap("type", Act::codec, codec -> codec);

    private static final Codec<Double> SPEED = Codec.doubleRange(0.1, 4.0);
    private static final Codec<Double> BLOCKS = Codec.doubleRange(1.0, 128.0);

    private Acts() {
    }

    public static void register(IEventBus modEventBus) {
        ACTS.register("nothing", () -> Simple.NOTHING.codec);
        ACTS.register("swim", () -> Simple.SWIM.codec);
        ACTS.register("open_doors", () -> Simple.OPEN_DOORS.codec);
        ACTS.register("flee_feared", () -> Simple.FLEE_FEARED.codec);
        ACTS.register("look_around", () -> Simple.LOOK_AROUND.codec);
        ACTS.register("fight_back", () -> Simple.FIGHT_BACK.codec);
        ACTS.register("arm_when_needed", () -> Simple.ARM_WHEN_NEEDED.codec);
        ACTS.register("panic", () -> Panic.CODEC);
        ACTS.register("fight", () -> Fight.CODEC);
        ACTS.register("keep_near_home", () -> KeepNearHome.CODEC);
        ACTS.register("go_home", () -> GoHome.CODEC);
        ACTS.register("stroll", () -> Stroll.CODEC);
        ACTS.register("visit_blocks", () -> VisitBlocks.CODEC);
        ACTS.register("look_at_players", () -> LookAtPlayers.CODEC);
        ACTS.register("hunt_players", () -> HuntPlayers.CODEC);
        ACTS.register("hunt_enemies", () -> HuntEnemies.CODEC);
        ACTS.register("hunt_creatures", () -> HuntCreatures.CODEC);
        ACTS.register("help_own", () -> HelpOwn.CODEC);
        ACTS.register("call_gang", () -> CallGang.CODEC);
        ACTS.register(modEventBus);
        modEventBus.addListener(Behavior::registries);
    }

    public enum When implements StringRepresentable {
        ALWAYS, DAY, NIGHT;

        static final Codec<When> CODEC = StringRepresentable.fromEnum(When::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean now(Person person) {
            return this == ALWAYS || person.level().isDarkOutside() == (this == NIGHT);
        }
    }

    private enum Simple implements Act {
        NOTHING(false), SWIM(false), OPEN_DOORS(false), FLEE_FEARED(false), LOOK_AROUND(false), FIGHT_BACK(true), ARM_WHEN_NEEDED(false);

        private final boolean targeting;
        private final MapCodec<Act> codec = MapCodec.unit(this);

        Simple(boolean targeting) {
            this.targeting = targeting;
        }

        @Override
        public MapCodec<? extends Act> codec() {
            return codec;
        }

        @Override
        public boolean targeting() {
            return targeting;
        }

        @Override
        public Goal goal(Person person) {
            return switch (this) {
                case NOTHING -> null;
                case SWIM -> new FloatGoal(person);
                case OPEN_DOORS -> {
                    person.getNavigation().setCanOpenDoors(true);
                    yield new OpenDoorGoal(person, true);
                }
                case FLEE_FEARED -> new Dread(person);
                case LOOK_AROUND -> new RandomLookAroundGoal(person);
                case FIGHT_BACK -> new HurtByTargetGoal(person);
                case ARM_WHEN_NEEDED -> new Arming(person);
            };
        }
    }

    private static final class Arming extends Goal {
        private static final int CALMS_IN = 80;

        private final Person person;
        private int calm;

        private Arming(Person person) {
            this.person = person;
            setFlags(EnumSet.noneOf(Flag.class));
            person.putAway();
        }

        @Override
        public boolean canUse() {
            return person.getTarget() != null;
        }

        @Override
        public boolean canContinueToUse() {
            calm = person.getTarget() != null ? 0 : calm + 1;
            return calm < reducedTickDelay(CALMS_IN);
        }

        @Override
        public void start() {
            calm = 0;
            person.draw();
        }

        @Override
        public void stop() {
            person.putAway();
        }
    }

    public record Panic(double speed) implements Act {
        static final MapCodec<Panic> CODEC = SPEED.optionalFieldOf("speed", 1.3).xmap(Panic::new, Panic::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new PanicGoal(person, speed);
        }
    }

    public record Fight(double speed) implements Act {
        static final MapCodec<Fight> CODEC = SPEED.optionalFieldOf("speed", 1.1).xmap(Fight::new, Fight::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MeleeAttackGoal(person, speed, false);
        }
    }

    public record KeepNearHome(double speed) implements Act {
        static final MapCodec<KeepNearHome> CODEC = SPEED.optionalFieldOf("speed", 0.9).xmap(KeepNearHome::new, KeepNearHome::speed);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MoveTowardsRestrictionGoal(person, speed);
        }
    }

    public record GoHome(double speed, double within, When when) implements Act {
        static final MapCodec<GoHome> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.95).forGetter(GoHome::speed),
                BLOCKS.optionalFieldOf("within", 2.0).forGetter(GoHome::within),
                When.CODEC.optionalFieldOf("when", When.NIGHT).forGetter(GoHome::when)
        ).apply(instance, GoHome::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Homing(person, this);
        }
    }

    private static final class Homing extends Goal {
        private static final int THINKS_EVERY = 40;

        private final Person person;
        private final GoHome way;

        private Homing(Person person, GoHome way) {
            this.person = person;
            this.way = way;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean called() {
            return person.hasHome() && way.when().now(person) && person.getTarget() == null
                    && !person.getHomePosition().closerToCenterThan(person.position(), way.within());
        }

        @Override
        public boolean canUse() {
            return called() && person.getRandom().nextInt(reducedTickDelay(THINKS_EVERY)) == 0;
        }

        @Override
        public void start() {
            Vec3 home = Vec3.atBottomCenterOf(person.getHomePosition());
            person.getNavigation().moveTo(home.x, home.y, home.z, way.speed());
        }

        @Override
        public boolean canContinueToUse() {
            return called() && !person.getNavigation().isDone();
        }

        @Override
        public void stop() {
            person.getNavigation().stop();
        }
    }

    public record Stroll(double speed, When when) implements Act {
        static final MapCodec<Stroll> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SPEED.optionalFieldOf("speed", 0.85).forGetter(Stroll::speed),
                When.CODEC.optionalFieldOf("when", When.ALWAYS).forGetter(Stroll::when)
        ).apply(instance, Stroll::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new WaterAvoidingRandomStrollGoal(person, speed) {
                @Override
                public boolean canUse() {
                    return when.now(person) && super.canUse();
                }
            };
        }
    }

    public record VisitBlocks(HolderSet<Block> blocks, double speed, int within, When when) implements Act {
        static final MapCodec<VisitBlocks> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("blocks").forGetter(VisitBlocks::blocks),
                SPEED.optionalFieldOf("speed", 0.85).forGetter(VisitBlocks::speed),
                Codec.intRange(1, 32).optionalFieldOf("within", 16).forGetter(VisitBlocks::within),
                When.CODEC.optionalFieldOf("when", When.DAY).forGetter(VisitBlocks::when)
        ).apply(instance, VisitBlocks::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new MoveToBlockGoal(person, speed, within, 3) {
                @Override
                public boolean canUse() {
                    return when.now(person) && person.getTarget() == null && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return when.now(person) && person.getTarget() == null && super.canContinueToUse();
                }

                @Override
                public double acceptedDistance() {
                    return 2.0;
                }

                @Override
                protected boolean isValidTarget(LevelReader level, BlockPos pos) {
                    return level.getBlockState(pos).is(blocks);
                }
            };
        }
    }

    public record LookAtPlayers(double within) implements Act {
        static final MapCodec<LookAtPlayers> CODEC = BLOCKS.optionalFieldOf("within", 8.0).xmap(LookAtPlayers::new, LookAtPlayers::within);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new LookAtPlayerGoal(person, Player.class, (float) within);
        }
    }

    public record HuntPlayers(boolean onlyOutlaws) implements Act {
        static final MapCodec<HuntPlayers> CODEC = Codec.BOOL.optionalFieldOf("only_outlaws", false).xmap(HuntPlayers::new, HuntPlayers::onlyOutlaws);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public boolean threatens(Person person, Player player) {
            return !onlyOutlaws || person.faction() != null && Reputation.outlawed(player, person.faction());
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, Player.class, true, (other, level) -> other instanceof Player player && threatens(person, player));
        }
    }

    private record HuntEnemies() implements Act {
        static final MapCodec<HuntEnemies> CODEC = MapCodec.unit(HuntEnemies::new);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, Person.class, true, (other, level) -> person.relation(other).hostile());
        }
    }

    public record HuntCreatures(HolderSet<EntityType<?>> creatures) implements Act {
        static final MapCodec<HuntCreatures> CODEC = RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).fieldOf("creatures")
                .xmap(HuntCreatures::new, HuntCreatures::creatures);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new NearestAttackableTargetGoal<>(person, LivingEntity.class, true, (other, level) -> creatures.contains(other.typeHolder()));
        }
    }

    public record CallGang(Gang gang, int near, int far) implements Act {
        static final MapCodec<CallGang> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Gang.CODEC.forGetter(CallGang::gang),
                Codec.intRange(8, 64).optionalFieldOf("near", 16).forGetter(CallGang::near),
                Codec.intRange(9, 64).optionalFieldOf("far", 28).forGetter(CallGang::far)
        ).apply(instance, CallGang::new));

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public Goal goal(Person person) {
            return new Calling(person, this);
        }
    }

    private static final class Calling extends Goal {
        private static final int TRIES_EVERY = 20;
        private static final int TRIES = 16;
        private static final int REMEMBERS = 200;
        private static final int UNEVEN = 12;

        private final Person person;
        private final CallGang call;

        private Calling(Person person, CallGang call) {
            this.person = person;
            this.call = call;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return !person.called() && person.getTarget() != null && person.getLastHurtByMob() != null
                    && person.tickCount - person.getLastHurtByMobTimestamp() <= REMEMBERS
                    && person.getRandom().nextInt(reducedTickDelay(TRIES_EVERY)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            ServerLevel level = getServerLevel(person);
            LivingEntity foe = person.getTarget();
            for (int i = 0; i < TRIES; i++) {
                double angle = person.getRandom().nextDouble() * Math.PI * 2;
                double away = call.near() + person.getRandom().nextDouble() * Math.max(0, call.far() - call.near());
                BlockPos place = BlockPos.containing(person.getX() + Math.cos(angle) * away, person.getY(), person.getZ() + Math.sin(angle) * away);
                if (!level.isLoaded(place)) {
                    continue;
                }
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place);
                if (Math.abs(ground.getY() - person.getY()) <= UNEVEN && level.getFluidState(ground.below()).isEmpty() && Gang.unseen(level, ground)) {
                    person.call();
                    for (Identifier kind : call.gang().roll(person.getRandom())) {
                        Person helper = Person.arrive(level, kind, ground, EntitySpawnReason.REINFORCEMENT);
                        if (helper != null) {
                            helper.setTarget(foe);
                        }
                    }
                    return;
                }
            }
        }
    }

    public record HelpOwn(double within) implements Act {
        static final MapCodec<HelpOwn> CODEC = BLOCKS.optionalFieldOf("within", 24.0).xmap(HelpOwn::new, HelpOwn::within);

        @Override
        public MapCodec<? extends Act> codec() {
            return CODEC;
        }

        @Override
        public boolean targeting() {
            return true;
        }

        @Override
        public Goal goal(Person person) {
            return new Helping(person, within);
        }
    }

    private static final class Helping extends Goal {
        private static final int LISTENS_EVERY = 10;
        private static final int REMEMBERS = 60;

        private final Person person;
        private final double within;
        private LivingEntity foe;

        private Helping(Person person, double within) {
            this.person = person;
            this.within = within;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (person.getTarget() != null || person.faction() == null || person.getRandom().nextInt(reducedTickDelay(LISTENS_EVERY)) != 0) {
                return false;
            }
            foe = person.level().getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(within), one -> one != person
                            && person.relation(one) == Faction.Relation.ALLY && person.distanceTo(one) <= within).stream()
                    .filter(one -> one.getLastHurtByMob() != null && one.tickCount - one.getLastHurtByMobTimestamp() <= REMEMBERS)
                    .map(LivingEntity::getLastHurtByMob)
                    .filter(one -> one.isAlive() && person.relation(one) != Faction.Relation.ALLY && person.canAttack(one)).findFirst().orElse(null);
            return foe != null;
        }

        @Override
        public void start() {
            person.setTarget(foe);
        }

        @Override
        public boolean canContinueToUse() {
            return person.getTarget() == foe && foe.isAlive() && person.canAttack(foe);
        }

        @Override
        public void stop() {
            if (person.getTarget() == foe) {
                person.setTarget(null);
            }
            foe = null;
        }
    }
}
