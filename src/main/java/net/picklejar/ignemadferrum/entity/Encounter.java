package net.picklejar.ignemadferrum.entity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.entity.Temper.Reaction;
import org.jspecify.annotations.Nullable;

public final class Encounter extends Goal {
    private static final int LOOKS_EVERY = 10;
    private static final double TOO_CLOSE = 3.0;
    private static final double LOST = 1.6;
    private static final double SLOW = 0.7;
    private static final double QUICK = 1.0;
    private static final double RUN = 1.35;
    private static final int HUNT_PAUSE = 300;
    private static final int HUSH = 16;
    private static final int SCENE_ACT_MOST = 100;

    private final PathfinderMob mob;
    private final Temper temper;
    private final Deque<Gesture> scene = new ArrayDeque<>();
    private @Nullable LivingEntity who;
    private @Nullable Reaction doing;
    private int left;
    private int acting;
    private int delay;
    private int turning = 1;
    private long calmUntil;
    private long huntAgain;
    private long fightUntil;
    private long restsUntil;
    private @Nullable LivingEntity quarry;

    public Encounter(PathfinderMob mob, Temper temper) {
        this.mob = mob;
        this.temper = temper;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public static @Nullable Encounter of(PathfinderMob mob) {
        for (WrappedGoal goal : mob.goalSelector.getAvailableGoals()) {
            if (goal.getGoal() instanceof Encounter encounter) {
                return encounter;
            }
        }
        return null;
    }

    private long now() {
        return mob.level().getGameTime();
    }

    public boolean busy() {
        return who != null;
    }

    private boolean perched() {
        return mob instanceof Gesture.Performer performer && performer.perched();
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        if (target != null) {
            if (fightUntil > 0 && (now() > fightUntil || !mob.canAttack(target))) {
                mob.setTarget(null);
                calm();
                rest();
                return false;
            }
            if (temper.scavenges()) {
                return losing(target) || prey(target) && mob.onGround() && glances() && meets(disturber());
            }
            return hunting() && mob.onGround() && glances() && meets(seen(temper.notices()));
        }
        if (fightUntil > 0) {
            calm();
        }
        if (doing != null) {
            return who != null;
        }
        if (perched() || now() < calmUntil || !glances()) {
            return false;
        }
        if (temper.scavenges()) {
            return meets(disturber());
        }
        if (meets(seen(temper.notices()))) {
            return true;
        }
        hunt();
        return false;
    }

    private @Nullable LivingEntity disturber() {
        LivingEntity seen = seen(temper.disturbed());
        return seen == null || seen == quarry || Lure.tempts(seen) && Lure.wins(mob, seen) ? null : seen;
    }

    private boolean losing(LivingEntity target) {
        if (fightUntil == 0 || !glances() || !Lure.loses(mob, target)) {
            return false;
        }
        mob.setTarget(null);
        rest();
        fightUntil = 0;
        who = target;
        doing = Reaction.FLEE;
        delay = 0;
        acting = 0;
        left = 120 + mob.getRandom().nextInt(120);
        return true;
    }

    void rest() {
        int most = temper.forgets() * 20;
        restsUntil = now() + most / 2 + mob.getRandom().nextInt(most / 2 + 1);
    }

    boolean hungry() {
        return temper.scavenges() && who == null && now() >= restsUntil;
    }

    boolean eats(LivingEntity other) {
        return other instanceof Player || temper.others().contains(other.typeHolder()) || prey(other);
    }

    void stalk(@Nullable LivingEntity prey) {
        quarry = prey;
    }

    boolean stalks(LivingEntity prey) {
        return quarry == prey && who == null;
    }

    boolean stalking() {
        return quarry != null;
    }

    boolean scavenges() {
        return temper.scavenges();
    }

    boolean firstOnTrail(LivingEntity prey) {
        boolean[] alone = {true};
        mates(other -> alone[0] &= other.quarry != prey);
        return alone[0];
    }

    void pounce(LivingEntity prey) {
        fight(prey);
        mates(other -> {
            if (other.mob.getTarget() == null && other.who == null && (other.quarry == null || other.quarry == prey)) {
                other.fight(prey);
            }
        });
    }

    private void hunt() {
        if (temper.spared().isEmpty() || now() < huntAgain) {
            return;
        }
        LivingEntity prey = nearest(other -> prey(other) && other.onGround() && !other.isInWater() && mob.canAttack(other), temper.notices());
        if (prey == null) {
            return;
        }
        huntAgain = now() + HUNT_PAUSE + mob.getRandom().nextInt(HUNT_PAUSE);
        if (mob.getRandom().nextFloat() < temper.hunts()) {
            fight(prey);
            mates(other -> other.join(prey));
        }
    }

    private boolean prey(LivingEntity other) {
        return other instanceof Mob && other.getType() != mob.getType() && !temper.others().contains(other.typeHolder())
                && temper.spared().filter(spared -> !spared.contains(other.typeHolder())).isPresent();
    }

    private boolean glances() {
        return mob.getRandom().nextInt(reducedTickDelay(LOOKS_EVERY)) == 0;
    }

    private boolean meets(@Nullable LivingEntity seen) {
        if (seen == null) {
            return false;
        }
        mob.setTarget(null);
        fightUntil = 0;
        who = seen;
        return true;
    }

    private boolean hunting() {
        return mob.getTarget() != null && prey(mob.getTarget());
    }

    private void join(LivingEntity prey) {
        if (mob.getTarget() == null && who == null && !perched()) {
            fight(prey);
        }
    }

    public @Nullable LivingEntity seen(double within) {
        LivingEntity player = player(within);
        LivingEntity other = nearest(one -> temper.others().contains(one.typeHolder()), within);
        return player == null || other != null && mob.distanceToSqr(other) < mob.distanceToSqr(player) ? other : player;
    }

    private @Nullable LivingEntity nearest(Predicate<LivingEntity> which, double within) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(within),
                        other -> other != mob && other.isAlive() && which.test(other)
                                && mob.distanceTo(other) <= within * other.getVisibilityPercent(mob) && mob.getSensing().hasLineOfSight(other)).stream()
                .min((one, two) -> Double.compare(mob.distanceToSqr(one), mob.distanceToSqr(two))).orElse(null);
    }

    private @Nullable Player player(double within) {
        Player player = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), within, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        return player != null && player.isAlive() && mob.distanceTo(player) <= within * player.getVisibilityPercent(mob)
                && mob.getSensing().hasLineOfSight(player) ? player : null;
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
        turning = mob.getRandom().nextBoolean() ? 1 : -1;
        if (doing != null) {
            return;
        }
        scene.clear();
        acting = HUSH;
        if (mob instanceof Gesture.Performer performer) {
            performer.hush();
        }
        for (Temper.Act act : temper.scene()) {
            if (mob.getRandom().nextFloat() < act.chance()) {
                scene.add(act.gesture());
            }
        }
        mates(other -> other.calmUntil = Math.max(other.calmUntil, now() + (long) scene.size() * SCENE_ACT_MOST));
    }

    @Override
    public boolean canContinueToUse() {
        return who != null && who.isAlive() && mob.getTarget() == null && !perched()
                && !(who instanceof Player player && (player.isCreative() || player.isSpectator()))
                && (doing == Reaction.FLEE || mob.distanceTo(who) < temper.notices() * LOST);
    }

    @Override
    public void stop() {
        perform(Gesture.NONE);
        mob.getNavigation().stop();
        if (mob.getTarget() == null) {
            calm();
        }
        doing = null;
        who = null;
        delay = 0;
    }

    private void calm() {
        if (temper.scavenges()) {
            calmUntil = now() + 40;
            fightUntil = 0;
            return;
        }
        int most = temper.forgets() * 20;
        calmUntil = now() + most / 2 + mob.getRandom().nextInt(most / 2 + 1);
        fightUntil = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (who == null) {
            return;
        }
        if (doing == null) {
            playScene();
            return;
        }
        if (delay > 0) {
            delay--;
            face();
            return;
        }
        if (acting > 0) {
            acting--;
            face();
            if (acting == 0) {
                perform(Gesture.NONE);
            }
            return;
        }
        if (--left <= 0) {
            who = null;
            return;
        }
        switch (doing) {
            case ATTACK -> fight(who);
            case CIRCLE -> circle();
            case SNIFF -> comeCloser();
            case SNARL -> backOff();
            case FLEE -> runAway();
        }
    }

    private void playScene() {
        face();
        if (mob.distanceTo(who) < TOO_CLOSE) {
            decide();
            return;
        }
        if (acting > 0) {
            acting--;
            return;
        }
        if (scene.isEmpty()) {
            decide();
            return;
        }
        act(scene.poll());
    }

    private void decide() {
        perform(Gesture.NONE);
        acting = 0;
        Reaction chosen = Reaction.choose(temper.meets(), mob.getRandom()).orElse(Reaction.CIRCLE);
        LivingEntity seen = who;
        react(chosen, seen, 0);
        mates(other -> other.react(chosen, seen, other.mob.getRandom().nextInt(16)));
    }

    public Reaction decideFromAbove(LivingEntity seen) {
        Reaction chosen = Reaction.choose(temper.meets(), mob.getRandom()).orElse(Reaction.CIRCLE);
        if (chosen == Reaction.ATTACK) {
            react(chosen, seen, 0);
        }
        return chosen;
    }

    void hurtBy(LivingEntity attacker) {
        if (mob.getTarget() == attacker || doing == Reaction.FLEE) {
            return;
        }
        Reaction chosen = temper.scavenges() && Lure.loses(mob, attacker) ? Reaction.FLEE
                : Reaction.choose(temper.hurt(), mob.getRandom()).orElse(Reaction.FLEE);
        react(chosen, attacker, 0);
        mates(other -> other.react(chosen, attacker, other.mob.getRandom().nextInt(10)));
    }

    private void react(Reaction reaction, LivingEntity to, int after) {
        if (mob.getTarget() != null) {
            if (!hunting() || to == mob.getTarget()) {
                return;
            }
            mob.setTarget(null);
            fightUntil = 0;
        }
        scene.clear();
        if (acting > 0) {
            perform(Gesture.NONE);
        }
        acting = 0;
        who = to;
        delay = after;
        if (reaction == Reaction.ATTACK) {
            fight(to);
            return;
        }
        if (mob instanceof Gesture.Performer performer && performer.perched()) {
            performer.letGo();
        }
        doing = reaction;
        left = switch (reaction) {
            case CIRCLE -> 200 + mob.getRandom().nextInt(200);
            case FLEE -> 120 + mob.getRandom().nextInt(120);
            default -> 260;
        };
        if (reaction == Reaction.SNARL) {
            act(Gesture.SNARL);
        }
    }

    private void fight(LivingEntity target) {
        fightUntil = now() + temper.fights() * 20L + mob.getRandom().nextInt(200);
        doing = null;
        who = null;
        mob.setTarget(target);
    }

    private void circle() {
        if (!mob.getNavigation().isDone()) {
            return;
        }
        if (mob.getRandom().nextInt(4) == 0) {
            act(mob.getRandom().nextBoolean() ? Gesture.SNARL : Gesture.SNIFF);
            return;
        }
        around(mob, who, turning, 5.5 + mob.getRandom().nextDouble() * 3.5, QUICK);
    }

    static void around(PathfinderMob mob, LivingEntity centre, int turning, double radius, double speed) {
        double angle = Mth.atan2(mob.getZ() - centre.getZ(), mob.getX() - centre.getX())
                + turning * (0.7 + mob.getRandom().nextDouble() * 0.5);
        if (!mob.getNavigation().moveTo(centre.getX() + Math.cos(angle) * radius, centre.getY(),
                centre.getZ() + Math.sin(angle) * radius, speed)) {
            wander(mob, centre, speed);
        }
    }

    static void wander(PathfinderMob mob, LivingEntity from, double speed) {
        Vec3 away = DefaultRandomPos.getPosAway(mob, 12, 6, from.position());
        if (away != null) {
            mob.getNavigation().moveTo(away.x, away.y, away.z, speed);
        }
    }

    private void comeCloser() {
        if (mob.distanceTo(who) > 4.5 && left > 160) {
            if (mob.getNavigation().isDone()) {
                mob.getNavigation().moveTo(who, SLOW);
            }
            return;
        }
        mob.getNavigation().stop();
        if (left > 120) {
            left = 120;
            act(Gesture.SNIFF);
        } else if (left > 60) {
            left = 60;
            act(Gesture.DIG);
        } else {
            left = 0;
        }
    }

    private void backOff() {
        if (mob.distanceTo(who) < TOO_CLOSE) {
            react(Reaction.FLEE, who, 0);
            return;
        }
        if (!mob.getNavigation().isDone()) {
            return;
        }
        if (mob.getRandom().nextInt(3) == 0) {
            act(Gesture.SNARL);
            left -= 60;
        } else {
            wander(mob, who, SLOW);
        }
    }

    private void runAway() {
        if (mob.getNavigation().isDone()) {
            wander(mob, who, RUN);
        }
    }

    private void act(Gesture gesture) {
        mob.getNavigation().stop();
        perform(gesture);
        acting = gesture.ticks;
    }

    private void perform(Gesture gesture) {
        if (mob instanceof Gesture.Performer performer && performer.performing() != gesture) {
            performer.perform(gesture);
        }
    }

    private void face() {
        mob.getLookControl().setLookAt(who, 30, 30);
        double x = who.getX() - mob.getX();
        double z = who.getZ() - mob.getZ();
        mob.setYRot(Mth.approachDegrees(mob.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90, 8));
        mob.yBodyRot = mob.getYRot();
    }

    private void mates(Consumer<Encounter> what) {
        if (temper.pack() <= 0) {
            return;
        }
        for (PathfinderMob other : mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(temper.pack()),
                other -> other != mob && other.getType() == mob.getType() && other.isAlive())) {
            Encounter encounter = of(other);
            if (encounter != null) {
                what.accept(encounter);
            }
        }
    }
}
