package net.picklejar.ignemadferrum.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class Scorch {
    private static final int FLAMES_EVERY = 10;
    private static final int GLOW_EVERY = 20;
    private static final double TOUCH = 0.05;
    private static final double FLAMES_LICK = 0.25;
    private static final float BURN = 1.0F;

    private Scorch() {
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity body && body.level() instanceof ServerLevel level && body.tickCount % FLAMES_EVERY == 0 && !body.fireImmune()) {
            touch(level, body);
        }
    }

    public static void beat(ServerLevel level, LivingEntity body) {
        body.hurtServer(level, level.damageSources().onFire(), BURN);
    }

    private static void touch(ServerLevel level, LivingEntity body) {
        AABB near = body.getBoundingBox().inflate(FLAMES_LICK);
        boolean glows = false;
        for (BlockPos pos : BlockPos.betweenClosed(near)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof EmberBlock) || !(level.getBlockEntity(pos) instanceof EmberBlockEntity ember)) {
                continue;
            }
            EmberBlock.Stage stage = state.getValue(EmberBlock.STAGE);
            boolean flames = stage == EmberBlock.Stage.HOT;
            if (!flames && stage != EmberBlock.Stage.SMOULDER && stage != EmberBlock.Stage.COOLING) {
                continue;
            }
            VoxelShape shape = state.getShape(level, pos);
            double reach = flames && !ember.firewood() ? FLAMES_LICK : TOUCH;
            if (shape.isEmpty() || !shape.bounds().move(pos).intersects(body.getBoundingBox().inflate(reach))) {
                continue;
            }
            if (flames) {
                body.hurtServer(level, level.damageSources().inFire(), BURN);
                return;
            }
            glows = true;
        }
        if (glows && body.tickCount % GLOW_EVERY == 0) {
            body.hurtServer(level, level.damageSources().onFire(), BURN);
        }
    }
}
