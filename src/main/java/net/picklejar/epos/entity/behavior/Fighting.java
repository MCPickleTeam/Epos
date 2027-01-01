package net.picklejar.epos.entity.behavior;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.combat.BladeSweep;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.MobSwing;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.entity.Person;
import org.jspecify.annotations.Nullable;

final class Fighting extends Goal {
    private static final int THINKS_EVERY = 8;
    private static final int STRIKES_EVERY = 20;
    private static final int SEARCHES = 240;
    private static final int FALLS_BACK_FOR = 160;
    private static final double TOGETHER = 14;
    private static final double RING = 3.8;
    private static final double OFF_PLACE = 1.3;
    private static final double SAFE = 7;
    private static final double ROOM = 0.9;
    private static final float BADLY_HURT = 0.35F;

    private enum Move { PRESS, RING, BACK, BEHIND }

    private final Person person;
    private final double speed;
    private Move move = Move.PRESS;
    private Vec3 seenAt = Vec3.ZERO;
    private int seen;
    private int strikes;
    private int behind;
    private int side = 1;
    private int place;
    private int many = 1;

    Fighting(Person person, double speed) {
        this.person = person;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private @Nullable LivingEntity foe() {
        LivingEntity foe = person.getTarget();
        return foe != null && foe.isAlive() && person.canAttack(foe) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(foe) ? foe : null;
    }

    @Override
    public boolean canUse() {
        return foe() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return foe() != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        person.setAggressive(true);
        move = Move.PRESS;
        seen = person.tickCount;
        seenAt = person.getTarget().position();
        behind = FALLS_BACK_FOR;
        side = person.getRandom().nextBoolean() ? 1 : -1;
    }

    @Override
    public void stop() {
        if (person.getTarget() != null && foe() == null) {
            person.setTarget(null);
        }
        person.setAggressive(false);
        person.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity foe = foe();
        if (foe == null) {
            return;
        }
        strikes--;
        if (person.getSensing().hasLineOfSight(foe)) {
            seen = person.tickCount;
            seenAt = foe.position();
        } else if (person.tickCount - seen > THINKS_EVERY) {
            search();
            return;
        }
        person.getLookControl().setLookAt(foe, 30.0F, 30.0F);
        if ((person.tickCount + person.getId()) % THINKS_EVERY == 0) {
            think(foe);
        }
        switch (move) {
            case PRESS -> press(foe);
            case RING -> ring(foe);
            case BACK -> back(foe);
            case BEHIND -> behind(foe);
        }
        strike(foe);
    }

    private void search() {
        if (person.tickCount - seen > SEARCHES) {
            if (person.voice() != null) {
                person.voice().bark("lost_sight");
            }
            person.setTarget(null);
        } else if (person.getNavigation().isDone()) {
            Vec3 to = person.position().closerThan(seenAt, 3) ? DefaultRandomPos.getPos(person, 8, 4) : seenAt;
            if (to != null) {
                person.getNavigation().moveTo(to.x, to.y, to.z, speed);
            }
        }
    }

    private void think(LivingEntity foe) {
        List<Person> own = person.level().getEntitiesOfClass(Person.class, foe.getBoundingBox().inflate(TOGETHER), one -> one.isAlive() && one.getTarget() == foe)
                .stream().sorted(Comparator.comparingInt(Person::getId)).toList();
        many = Math.max(1, own.size());
        place = Math.max(0, own.indexOf(person));
        boolean seasoned = !person.novice();
        if (person.getHealth() < person.getMaxHealth() * BADLY_HURT && behind > 0
                && own.stream().anyMatch(one -> one != person && one.getHealth() > one.getMaxHealth() * BADLY_HURT)) {
            move = Move.BEHIND;
        } else if (Stamina.catchingBreath(person)) {
            move = Move.BACK;
        } else if (many > 1 && MobSwing.attackingOther(foe, person)) {
            move = Move.RING;
        } else if (seasoned && MobSwing.resting(person) && person.distanceTo(foe) < reach() + ROOM) {
            move = Move.BACK;
        } else {
            move = Move.PRESS;
        }
        if (person.getRandom().nextInt(12) == 0) {
            side = -side;
        }
    }

    private double reach() {
        return Math.max(1.8, CombatData.weapon(person).reach());
    }

    private void press(LivingEntity foe) {
        if (person.distanceTo(foe) < reach() * 0.75 && person.onGround()) {
            person.getNavigation().stop();
        } else if (person.getNavigation().isDone() || person.tickCount % 6 == 0) {
            person.getNavigation().moveTo(foe, speed);
        }
    }

    private void ring(LivingEntity foe) {
        double first = Math.toRadians(foe.getYRot()) + Math.PI / 2;
        double angle = first + Math.PI * 2 * place / many;
        Vec3 spot = foe.position().add(Math.cos(angle) * RING, 0, Math.sin(angle) * RING);
        if (person.position().closerThan(spot, OFF_PLACE) || person.distanceTo(foe) < RING - 1) {
            step(foe, person.distanceTo(foe) < RING ? -0.5F : 0, 0.5F * side);
        } else if (person.getNavigation().isDone() || person.tickCount % 10 == 0) {
            person.getNavigation().moveTo(spot.x, spot.y, spot.z, speed);
        }
    }

    private void back(LivingEntity foe) {
        step(foe, -0.8F, 0.4F * side);
    }

    private void step(LivingEntity foe, float ahead, float aside) {
        person.getNavigation().stop();
        person.lookAt(foe, 30.0F, 30.0F);
        person.getMoveControl().strafe(ahead, aside);
    }

    private void behind(LivingEntity foe) {
        behind--;
        if (person.distanceTo(foe) >= SAFE) {
            person.getNavigation().stop();
            person.lookAt(foe, 30.0F, 30.0F);
        } else if (person.getNavigation().isDone()) {
            Vec3 away = DefaultRandomPos.getPosAway(person, 10, 4, foe.position());
            if (away == null) {
                back(foe);
            } else {
                person.getNavigation().moveTo(away.x, away.y, away.z, speed * 1.1);
            }
        }
    }

    private void strike(LivingEntity foe) {
        if (strikes > 0 || move == Move.BEHIND || !person.isWithinMeleeAttackRange(foe) && !BladeSweep.within(person, foe, reach() - 0.25)) {
            return;
        }
        if (MobSwing.directional(foe)) {
            MobSwing.swipe(person, foe);
        } else {
            strikes = STRIKES_EVERY;
            person.swing(InteractionHand.MAIN_HAND);
            person.doHurtTarget(getServerLevel(person), foe);
        }
    }
}
