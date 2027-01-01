package net.picklejar.epos.api;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.picklejar.epos.talk.Speech;

public final class EposSpeech {
    private EposSpeech() {
    }

    public static void say(LivingEntity speaker, Component words) {
        Speech.say(speaker, words);
    }
}
