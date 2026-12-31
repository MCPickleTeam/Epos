package net.picklejar.ignemadferrum.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

final class WindLoop extends AbstractTickableSoundInstance {
    private static final float CHANGE = 0.012F;
    private float wanted;

    WindLoop(SoundEvent sound) {
        super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        looping = true;
        delay = 0;
        volume = 0;
        relative = true;
        attenuation = Attenuation.NONE;
    }

    void blow(float strength) {
        wanted = Math.clamp(strength, 0, 1);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        volume += Math.clamp(wanted - volume, -CHANGE, CHANGE);
        if (wanted <= 0 && volume <= 0) {
            stop();
        }
    }
}
