package net.picklejar.ignemadferrum.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.registry.ModSounds;
import org.jspecify.annotations.Nullable;

public class Rearer extends Hoofed {
    private static final double UNEASY = 6;
    private static final double KICKS_WITHIN = 1.8;
    private static final double HERD = 16;
    private static final int RUNS_FOR = 160;
    private static final int WARNS_EVERY = 300;

    private @Nullable LivingEntity threat;
    private int afraid;
    private int warned;

    public Rearer(EntityType<? extends Rearer> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.6)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SAFE_FALL_DISTANCE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Bolt());
        goalSelector.addGoal(2, new Warn());
        goalSelector.addGoal(4, new Gather());
        goalSelector.addGoal(5, new Graze(this, 0.008F));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (warned > 0) {
            warned--;
        }
        if (afraid > 0 && (--afraid == 0 || threat == null || !threat.isAlive() || threat.level() != level)) {
            afraid = 0;
            threat = null;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker && attacker != this && !harmless(attacker)) {
            fear(attacker);
            herd(Rearer.class, HERD).forEach(other -> other.fear(attacker));
        }
        return hurt;
    }

    private void fear(LivingEntity who) {
        threat = who;
        afraid = RUNS_FOR;
        if (!busy() && move() != Move.NONE) {
            start(Move.NONE);
        }
    }

    private final class Bolt extends Goal {
        private Bolt() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return afraid > 0 && threat != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (threat == null || move() == Move.KICK) {
                return;
            }
            if (reaches(threat, KICKS_WITHIN) && ready() && getSensing().hasLineOfSight(threat)) {
                strike(threat, Move.KICK);
                return;
            }
            if (move() == Move.REAR) {
                Rearer.this.start(Move.NONE);
            }
            if (getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(Rearer.this, 18, 7, threat.position());
                if (away != null) {
                    getNavigation().moveTo(away.x, away.y, away.z, 1.7);
                }
            }
        }
    }

    private final class Warn extends Goal {
        private @Nullable LivingEntity who;

        private Warn() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (warned > 0 || !ready() || getRandom().nextInt(5) != 0 || !onGround()) {
                return false;
            }
            List<LivingEntity> near = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(UNEASY),
                    other -> other.isAlive() && (other instanceof Player || other instanceof Person || other instanceof Blindling)
                            && !harmless(other) && !other.isCrouching() && getSensing().hasLineOfSight(other));
            who = near.stream().min(Comparator.comparingDouble(Rearer.this::distanceToSqr)).orElse(null);
            return who != null;
        }

        @Override
        public void start() {
            warned = WARNS_EVERY;
            Rearer.this.start(Move.REAR);
            playSound(ModSounds.REARER_WARN.get(), 1, getVoicePitch());
        }

        @Override
        public boolean canContinueToUse() {
            return move() == Move.REAR && who != null && who.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (who != null) {
                face(who);
            }
        }

        @Override
        public void stop() {
            if (move() == Move.REAR && afraid <= 0) {
                Rearer.this.start(Move.NONE);
            }
            if (afraid <= 0 && who != null && who.isAlive() && distanceTo(who) < UNEASY) {
                fear(who);
            }
            who = null;
        }
    }

    private final class Gather extends Goal {
        private @Nullable Rearer mate;

        private Gather() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (move() != Move.NONE || getRandom().nextInt(60) != 0) {
                return false;
            }
            mate = herd(Rearer.class, HERD * 1.5).stream().min(Comparator.comparingDouble(Rearer.this::distanceToSqr)).orElse(null);
            return mate != null && distanceTo(mate) > 8;
        }

        @Override
        public boolean canContinueToUse() {
            return mate != null && mate.isAlive() && distanceTo(mate) > 4 && !getNavigation().isDone();
        }

        @Override
        public void start() {
            if (mate != null) {
                getNavigation().moveTo(mate, 0.9);
            }
        }

        @Override
        public void stop() {
            mate = null;
            getNavigation().stop();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.REARER_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.REARER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.REARER_DEATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 500;
    }
}
