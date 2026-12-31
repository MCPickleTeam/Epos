package net.picklejar.ignemadferrum.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.picklejar.ignemadferrum.fire.Hearths;

public final class SparkParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final double phase;
    private final float flicker;

    private SparkParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        friction = 0.98F;
        gravity = -0.02F;
        lifetime = 30 + random.nextInt(40);
        quadSize = 0.06F + random.nextFloat() * 0.08F;
        phase = random.nextDouble() * Math.PI * 2;
        flicker = 0.15F + random.nextFloat() * 0.2F;
        setSpriteFromAge(sprites);
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Hearths.SPARK.get(), sprites -> (options, level, x, y, z, xd, yd, zd, random) ->
                new SparkParticle(level, x, y, z, xd, yd, zd, sprites));
    }

    @Override
    public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
        double sway = Math.sin(phase + age * 0.2) * 0.002;
        xd += sway;
        zd += Math.cos(phase + age * 0.17) * 0.002;
        double life = Math.pow(Math.sin(Math.PI * age / lifetime), 0.8);
        setAlpha((float) (life * (0.75 + 0.25 * Math.sin(phase + age * flicker * Math.PI * 2))));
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
