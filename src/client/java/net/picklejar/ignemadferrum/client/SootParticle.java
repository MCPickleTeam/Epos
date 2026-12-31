package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.picklejar.ignemadferrum.fire.EmberBlock;
import net.picklejar.ignemadferrum.fire.Hearths;

public final class SootParticle {
    private static final float DARKEST = 0.14F;
    private static final float VARIES = 0.16F;
    private static final float WIDER = 1.3F;
    private static final int RISES_LONGER = 140;

    private SootParticle() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        EmberBlock.thinSmoke(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 2;
            case MINIMAL -> 5;
        });
        event.registerSpriteSet(Hearths.SOOT.get(), sprites -> {
            var smoke = new CampfireSmokeParticle.CosyProvider(sprites);
            return (options, level, x, y, z, xd, yd, zd, random) -> {
                var soot = smoke.createParticle(options, level, x, y, z, xd, yd, zd, random);
                float tone = DARKEST + random.nextFloat() * VARIES;
                ((SingleQuadParticle) soot).setColor(tone, tone, tone);
                soot.scale(WIDER + random.nextFloat());
                soot.setLifetime(soot.getLifetime() + random.nextInt(RISES_LONGER));
                return soot;
            };
        });
    }
}
