package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.picklejar.ignemadferrum.registry.ModSounds;

public class Moose extends Hoofed {
    private static final int FORGIVES_AFTER = 240;

    private int angry;

    public Moose(EntityType<? extends Moose> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Charge());
        goalSelector.addGoal(5, new Graze(this, 0.006F));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (angry > 0 && --angry == 0) {
            setTarget(null);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker && attacker != this && !harmless(attacker)) {
            setTarget(attacker);
            angry = FORGIVES_AFTER;
        }
        return hurt;
    }

    private final class Charge extends Goal {
        private Charge() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && !harmless(target);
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
            LivingEntity target = getTarget();
            if (target == null || busy()) {
                return;
            }
            getLookControl().setLookAt(target);
            if (reaches(target, 0.9)) {
                getNavigation().stop();
                face(target);
                if (ready() && getSensing().hasLineOfSight(target)) {
                    strike(target, Move.BUTT);
                    playSound(ModSounds.MOOSE_WARN.get(), 1, getVoicePitch());
                }
            } else if (tickCount % 5 == 0) {
                getNavigation().moveTo(target, 1.6);
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.MOOSE_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MOOSE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MOOSE_DEATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }
}
