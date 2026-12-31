package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

final class Rummaging extends Goal {
    private static final int SELDOM = 260;

    private final Blindling mob;
    private int left;

    Rummaging(Blindling mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() == null && mob.onGround() && mob.getRandom().nextInt(reducedTickDelay(SELDOM)) == 0;
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
        Gesture gesture = mob.getRandom().nextInt(3) == 0 ? Gesture.DIG : Gesture.SNIFF;
        mob.perform(gesture);
        left = adjustedTickDelay(gesture.ticks);
    }

    @Override
    public boolean canContinueToUse() {
        return left > 0 && mob.getTarget() == null;
    }

    @Override
    public void tick() {
        left--;
    }

    @Override
    public void stop() {
        if (left > 0) {
            mob.perform(Gesture.NONE);
        }
    }
}
