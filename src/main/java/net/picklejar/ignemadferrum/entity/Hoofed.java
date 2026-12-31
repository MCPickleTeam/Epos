package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.MobSwing;
import org.jspecify.annotations.Nullable;

public abstract class Hoofed extends PathfinderMob {
    public enum Move {
        NONE("", 0, 0, 0), GRAZE("graze", 100, 0, 0), BUTT("attack", 20, 10, 1.1), REAR("rear", 64, 0, 0), KICK("kick", 38, 19, 2.1);

        public final String animation;
        final int ticks;
        final int hitsAt;
        final double reach;

        Move(String animation, int ticks, int hitsAt, double reach) {
            this.animation = animation;
            this.ticks = ticks;
            this.hitsAt = hitsAt;
            this.reach = reach;
        }
    }

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Hoofed.class, EntityDataSerializers.INT);
    private static final int REST = 25;

    private int moved;
    private int rest;
    private @Nullable LivingEntity struck;

    public double gait;
    public double gaitO;
    public float pace;
    public float paceO;
    public Move shown = Move.NONE;
    public Move before = Move.NONE;
    public int shownAt;
    public int beforeAt;

    protected Hoofed(EntityType<? extends Hoofed> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, 0);
    }

    public Move move() {
        return Move.values()[Mth.clamp(entityData.get(MOVE), 0, Move.values().length - 1)];
    }

    protected void start(Move move) {
        entityData.set(MOVE, move.ordinal());
        moved = 0;
        if (move != Move.NONE) {
            getNavigation().stop();
        }
    }

    protected boolean busy() {
        return move() != Move.NONE && move() != Move.GRAZE;
    }

    protected boolean ready() {
        return rest <= 0 && !busy();
    }

    protected void strike(LivingEntity target, Move blow) {
        struck = target;
        start(blow);
        MobSwing.warn(this, target, AttackDirection.THRUST, blow.hitsAt);
    }

    protected boolean reaches(LivingEntity target, double reach) {
        return getBoundingBox().inflate(reach, 0.5, reach).intersects(target.getBoundingBox());
    }

    protected void face(LivingEntity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, 14));
        yBodyRot = getYRot();
        getLookControl().setLookAt(target);
    }

    private boolean before(LivingEntity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        return Math.abs(Mth.wrapDegrees(yaw - getYRot())) < 60;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (rest > 0) {
            rest--;
        }
        Move move = move();
        if (move == Move.NONE) {
            return;
        }
        moved++;
        if (move.hitsAt > 0) {
            getNavigation().stop();
            if (struck != null && struck.isAlive() && moved < move.hitsAt - 4) {
                face(struck);
            }
            if (moved == move.hitsAt) {
                if (struck != null && struck.isAlive() && reaches(struck, move.reach) && before(struck)) {
                    MobSwing.land(this, struck, AttackDirection.THRUST);
                } else {
                    playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.7F, 0.7F);
                }
            }
        }
        if (moved >= move.ticks) {
            if (move.hitsAt > 0) {
                rest = REST;
                struck = null;
            }
            start(Move.NONE);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && move() == Move.GRAZE) {
            start(Move.NONE);
        }
        return hurt;
    }

    protected static boolean harmless(LivingEntity who) {
        return who instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            animate();
        }
    }

    private void animate() {
        Move now = move();
        if (now != shown) {
            before = shown;
            beforeAt = shownAt;
            shown = now;
            shownAt = tickCount;
        }
        double step = Math.min(position().subtract(xo, yo, zo).horizontalDistance(), 1);
        gaitO = gait;
        gait += step;
        paceO = pace;
        pace += (float) ((step - pace) * 0.35);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.CAMEL_STEP, 0.2F, 0.8F);
    }

    static final class Graze extends Goal {
        private final Hoofed beast;
        private final float chance;

        Graze(Hoofed beast, float chance) {
            this.beast = beast;
            this.chance = chance;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return beast.move() == Move.NONE && beast.getTarget() == null && beast.onGround()
                    && beast.getRandom().nextFloat() < chance
                    && beast.level().getBlockState(beast.blockPosition().below()).is(BlockTags.GRASS_BLOCKS);
        }

        @Override
        public boolean canContinueToUse() {
            return beast.move() == Move.GRAZE && beast.getTarget() == null;
        }

        @Override
        public void start() {
            beast.start(Move.GRAZE);
        }

        @Override
        public void stop() {
            if (beast.move() == Move.GRAZE) {
                beast.start(Move.NONE);
            }
        }
    }

    protected <T extends Hoofed> List<T> herd(Class<T> kind, double within) {
        return level().getEntitiesOfClass(kind, getBoundingBox().inflate(within), other -> other != this && other.isAlive());
    }
}
