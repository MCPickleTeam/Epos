package net.picklejar.ignemadferrum.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.picklejar.ignemadferrum.fire.Hearths;

public final class CinderParticle extends SingleQuadParticle {
    private static final int LIVES = 90;
    private static final int LIVES_LONGER = 110;
    private static final double PUSH = 0.0035;
    private static final double RISE = 0.0005;
    private final double phase;
    private final double pulse;
    private double heading;

    private CinderParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        friction = 0.94F;
        gravity = 0.0F;
        lifetime = LIVES + random.nextInt(LIVES_LONGER);
        quadSize = 0.05F + random.nextFloat() * 0.05F;
        phase = random.nextDouble() * Math.PI * 2;
        heading = random.nextDouble() * Math.PI * 2;
        pulse = 0.12 + random.nextDouble() * 0.12;
        setSprite(sprites.get(random));
        setAlpha(0.0F);
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Hearths.CINDER.get(), sprites -> (options, level, x, y, z, xd, yd, zd, random) -> new CinderParticle(level, x, y, z, sprites));
    }

    @Override
    public void tick() {
        super.tick();
        heading += (random.nextDouble() - 0.5) * 0.7;
        xd += Math.cos(heading) * PUSH;
        zd += Math.sin(heading) * PUSH;
        yd += Math.sin(phase + age * 0.09) * PUSH * 0.6 + RISE;
        double life = Math.min(1.0, Math.sin(Math.PI * age / lifetime) * 1.8);
        setAlpha((float) (life * (0.6 + 0.4 * Math.sin(phase + age * pulse))));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }
}
