package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.entity.Temper.Reaction;
import org.jspecify.annotations.Nullable;

final class Perching extends Goal {
    private static final int SELDOM = 700;
    private static final int RADIUS = 12;
    private static final double WATCHES = 11;

    private final Blindling mob;
    private @Nullable Perch perch;
    private int approach;
    private int stays;
    private int watched;
    private boolean decided;

    Perching(Blindling mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    static boolean reach(Blindling mob, Perch perch, double speed) {
        if (mob.perched()) {
            return true;
        }
        Vec3 off = perch.centre().subtract(mob.position());
        if (off.horizontalDistance() < 1.1 && Math.abs(off.y) < 1.2) {
            return true;
        }
        if (mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(perch.centre().x, perch.centre().y, perch.centre().z, speed);
        }
        return false;
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || mob.getRandom().nextInt(reducedTickDelay(SELDOM)) != 0) {
            return false;
        }
        perch = Perch.find(mob, mob.blockPosition(), RADIUS);
        return perch != null;
    }

    @Override
    public void start() {
        approach = 200;
        stays = 400 + mob.getRandom().nextInt(800);
        watched = 0;
        decided = false;
    }

    @Override
    public boolean canContinueToUse() {
        return perch != null && mob.getTarget() == null && approach > 0 && (!mob.perched() || perch.stands(mob.level(), mob.getY()));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!reach(mob, perch, 0.8)) {
            approach--;
            return;
        }
        if (stays <= 0) {
            if (mob.climb(perch, false)) {
                approach = 0;
            }
            return;
        }
        if (mob.climb(perch, true)) {
            stays--;
            watch();
        }
    }

    private void watch() {
        Encounter encounter = decided ? null : Encounter.of(mob);
        LivingEntity seen = encounter == null || encounter.scavenges() ? null : encounter.seen(WATCHES + perch.height());
        if (seen == null) {
            return;
        }
        if (watched++ == 0) {
            mob.playSound(net.picklejar.ignemadferrum.registry.ModSounds.BLINDLING_MURMUR.get(), 1.0F, mob.getVoicePitch());
        } else if (watched > 60) {
            decided = true;
            Reaction reaction = encounter.decideFromAbove(seen);
            if (reaction == Reaction.FLEE) {
                stays = 0;
            }
        }
    }

    @Override
    public void stop() {
        Encounter encounter = Encounter.of(mob);
        if (mob.getTarget() == null && (encounter == null || !encounter.stalking())) {
            mob.letGo();
        }
        mob.getNavigation().stop();
        perch = null;
    }
}
