package net.picklejar.ignemadferrum.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class Scaling extends GroundPathNavigation {
    private static final int PATIENCE = 240;
    private static final int LOOKS_AGAIN = 15;

    private @Nullable Vec3 beyond;
    private int patience;
    private int again;
    private boolean walking;

    Scaling(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    public boolean moveTo(double x, double y, double z, double speed) {
        return go(createPath(x, y, z, 1), new Vec3(x, y, z), speed);
    }

    @Override
    public boolean moveTo(double x, double y, double z, int reach, double speed) {
        return go(createPath(x, y, z, reach), new Vec3(x, y, z), speed);
    }

    @Override
    public boolean moveTo(Entity target, double speed) {
        return go(createPath(target, 1), target.position(), speed);
    }

    private boolean go(@Nullable Path way, Vec3 to, double speed) {
        boolean goes = moveTo(way, speed);
        if (way != null && way.canReach()) {
            beyond = null;
            return goes;
        }
        if (beyond == null || beyond.distanceToSqr(to) > 4) {
            patience = PATIENCE;
        }
        beyond = to;
        speedModifier = speed;
        return true;
    }

    @Override
    public boolean isDone() {
        return super.isDone() && (walking || beyond == null);
    }

    boolean straight() {
        return beyond != null && super.isDone();
    }

    @Override
    public void stop() {
        super.stop();
        beyond = null;
    }

    @Override
    public void tick() {
        walking = true;
        boolean arrived = super.isDone();
        super.tick();
        walking = false;
        if (!arrived || beyond == null) {
            return;
        }
        Vec3 off = beyond.subtract(mob.position());
        if (--patience <= 0 || off.horizontalDistance() < 1 && Math.abs(off.y) < 1.5) {
            beyond = null;
            return;
        }
        if (--again <= 0 && mob.onGround()) {
            again = LOOKS_AGAIN;
            Path way = createPath(beyond.x, beyond.y, beyond.z, 1);
            if (way != null && way.canReach() && moveTo(way, speedModifier)) {
                beyond = null;
                return;
            }
        }
        mob.getMoveControl().setWantedPosition(beyond.x, beyond.y, beyond.z, speedModifier);
    }
}
