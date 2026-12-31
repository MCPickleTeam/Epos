package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.registry.ModSounds;
import org.jspecify.annotations.Nullable;

final class Stalking extends Goal {
    private static final int SNIFFS_EVERY = 40;
    private static final int THINKS_EVERY = 20;
    private static final int SEARCHES_EVERY = 60;
    private static final int GIVES_UP_CLIMBING = 200;
    private static final int BORED = 200;
    private static final double CALLS_FROM = 14;
    private static final double FOLLOWS_FROM = 24;
    private static final double LEAPS_FROM_ABOVE = 12;
    private static final double LEAPS = 9;
    private static final double TOO_CLOSE = 4;
    private static final double POINT_BLANK = 2.5;
    private static final double SHY = 9;
    private static final double NEAR = 6;
    private static final double FAR = 14;
    private static final int TREES = 9;
    private static final int BUSHES = 8;
    private static final double AHEAD = 0.3;

    private final Blindling mob;
    private @Nullable Encounter encounter;
    private @Nullable LivingEntity prey;
    private @Nullable Perch perch;
    private @Nullable BlockPos bush;
    private int patience;
    private int think;
    private int search;
    private int climbing;
    private int restless;
    private int ready;
    private int turning = 1;
    private boolean dares;
    private boolean onFoot;
    private boolean treeless;
    private boolean murmured;

    Stalking(Blindling mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || mob.getRandom().nextInt(reducedTickDelay(SNIFFS_EVERY)) != 0) {
            return false;
        }
        encounter = Encounter.of(mob);
        if (encounter == null || !encounter.hungry()) {
            return false;
        }
        prey = Lure.find(mob, encounter::eats);
        encounter.stalk(prey);
        return prey != null;
    }

    @Override
    public boolean canContinueToUse() {
        return prey != null && encounter != null && encounter.stalks(prey) && prey.isAlive() && mob.getTarget() == null && patience > 0
                && mob.canAttack(prey) && mob.distanceTo(prey) < ModConfigs.getGameplay().getBlindlingLureBlocks() * 1.5;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        patience = ModConfigs.getGameplay().getBlindlingPatienceSeconds() * 20;
        perch = mob.perched() ? mob.perch() : null;
        bush = null;
        think = 0;
        search = 0;
        restless = THINKS_EVERY;
        ready = 0;
        dares = false;
        onFoot = false;
        treeless = false;
        murmured = false;
        turning = mob.getRandom().nextBoolean() ? 1 : -1;
        mob.getNavigation().stop();
        if (mob.distanceTo(prey) > CALLS_FROM && encounter.firstOnTrail(prey)) {
            mob.playSound(ModSounds.BLINDLING_SCREAM.get(), 1.0F, mob.getVoicePitch());
        }
    }

    @Override
    public void stop() {
        if (encounter != null) {
            encounter.stalk(null);
            if (mob.getTarget() == null) {
                if (patience <= 0) {
                    encounter.rest();
                }
                mob.letGo();
            }
        }
        mob.getNavigation().stop();
        prey = null;
        perch = null;
        bush = null;
    }

    @Override
    public void tick() {
        if (prey == null || encounter == null) {
            return;
        }
        patience--;
        if (mob.flying()) {
            return;
        }
        if (--think <= 0) {
            think = THINKS_EVERY;
            boolean tempting = Lure.tempts(prey);
            dares = tempting && Lure.wins(mob, prey) && !FireFright.guards(mob, prey);
            if (!tempting) {
                patience -= THINKS_EVERY * 3;
            }
        }
        mob.getLookControl().setLookAt(prey, 30, 30);
        double distance = prey.position().subtract(mob.position()).horizontalDistance();
        ready = dares && distance < CALLS_FROM ? ready + 1 : 0;
        if (dares && strikes(distance)) {
            encounter.pounce(prey);
            return;
        }
        if (mob.perched()) {
            above(distance);
        } else {
            below(distance);
        }
    }

    private boolean strikes(double distance) {
        if (distance > (mob.hold() == Blindling.Hold.CLINGING ? LEAPS_FROM_ABOVE : LEAPS) || !mob.getSensing().hasLineOfSight(prey)) {
            return false;
        }
        if (mob.hold() == Blindling.Hold.CLIMBING || !mob.perched() && !treeless && ready < BORED * 2 && distance > POINT_BLANK) {
            return false;
        }
        return distance < TOO_CLOSE || ready > BORED || ready > THINKS_EVERY && (prey.isUsingItem() || unaware());
    }

    private boolean unaware() {
        Vec3 to = mob.getEyePosition().subtract(prey.getEyePosition()).normalize();
        return prey.getLookAngle().dot(to) < AHEAD;
    }

    private void above(double distance) {
        Perch on = mob.perch();
        if (on == null || !on.stands(mob.level(), mob.getY())) {
            mob.letGo();
            perch = null;
            return;
        }
        perch = on;
        if (restless < 0) {
            if (mob.climb(on, false)) {
                mob.letGo();
                perch = null;
                onFoot = true;
                search = SEARCHES_EVERY;
            }
            return;
        }
        if (!mob.climb(on, true)) {
            return;
        }
        if (!murmured && distance < LEAPS_FROM_ABOVE) {
            murmured = true;
            mob.playSound(ModSounds.BLINDLING_MURMUR.get(), 1.0F, mob.getVoicePitch());
        }
        if (--restless > 0) {
            return;
        }
        restless = 25 + mob.getRandom().nextInt(35);
        double wanted = dares ? NEAR : FAR;
        if (dares ? distance <= LEAPS_FROM_ABOVE && mob.getSensing().hasLineOfSight(prey) : distance <= FAR * 1.5) {
            return;
        }
        if (mob.across(prey, wanted, TREES)) {
            restless = THINKS_EVERY;
        } else if (distance > LEAPS_FROM_ABOVE) {
            restless = -1;
        }
    }

    private void below(double distance) {
        restless = Math.max(restless, THINKS_EVERY);
        if (!dares && distance < SHY) {
            perch = null;
            bush = null;
            if (mob.getNavigation().isDone()) {
                Encounter.wander(mob, prey, 1.25);
            }
            return;
        }
        if (perch != null) {
            if (--climbing <= 0) {
                perch = null;
                treeless = true;
            } else if (Perching.reach(mob, perch, 1.15)) {
                mob.climb(perch, true);
            }
            return;
        }
        double wanted = dares ? NEAR : FAR;
        if (--search <= 0) {
            search = SEARCHES_EVERY;
            perch = Perch.beside(mob, prey, wanted, TREES);
            treeless = perch == null;
            if (perch != null && onFoot && perch.centre().subtract(prey.position()).horizontalDistance() > LEAPS_FROM_ABOVE) {
                perch = null;
            }
            if (perch != null) {
                onFoot = false;
                climbing = GIVES_UP_CLIMBING;
                mob.getNavigation().stop();
                return;
            }
            bush = Perch.bush(mob, prey, wanted, BUSHES);
            if (bush != null) {
                mob.getNavigation().stop();
            }
        }
        if (!mob.getNavigation().isDone()) {
            return;
        }
        if (bush != null) {
            if (bush.closerToCenterThan(mob.position(), 1.2)) {
                return;
            }
            if (!mob.vault(Vec3.atBottomCenterOf(bush))) {
                mob.getNavigation().moveTo(bush.getX() + 0.5, bush.getY(), bush.getZ() + 0.5, 1.1);
            }
        } else if (distance > FOLLOWS_FROM) {
            mob.getNavigation().moveTo(prey, 1.15);
        } else {
            Encounter.around(mob, prey, turning, wanted, 1);
        }
    }
}
