package net.picklejar.ignemadferrum.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, IgnemAdFerrum.MODID);
    private static final float FAR = 64;

    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SCREAM = far("entity.blindling.scream");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_NOTICE = far("entity.blindling.notice");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_MURMUR = near("entity.blindling.murmur");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_GROWL = near("entity.blindling.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SNARL = near("entity.blindling.snarl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SNIFF = near("entity.blindling.sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_ATTACK = near("entity.blindling.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_HURT = near("entity.blindling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_DEATH = near("entity.blindling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_ATTACK = near("entity.blindling.strange_attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_HURT = near("entity.blindling.strange_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_DEATH = near("entity.blindling.strange_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOOSE_AMBIENT = near("entity.moose.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOOSE_WARN = near("entity.moose.warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOOSE_HURT = near("entity.moose.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOOSE_DEATH = near("entity.moose.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> REARER_AMBIENT = near("entity.rearer.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> REARER_WARN = near("entity.rearer.warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> REARER_HURT = near("entity.rearer.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> REARER_DEATH = near("entity.rearer.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_BREEZE = near("ambient.wind.breeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_LEAVES = near("ambient.wind.leaves");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_GALE = near("ambient.wind.gale");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRDS_WOODS = far("ambient.birds.woods");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRDS_FIELD = far("ambient.birds.field");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRDS_SHORE = far("ambient.birds.shore");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRDS_NIGHT = far("ambient.birds.night");
    public static final DeferredHolder<SoundEvent, SoundEvent> PICKAXE_RING = near("block.pickaxe_ring");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> near(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> far(String name) {
        return SOUNDS.register(name, id -> SoundEvent.createFixedRangeEvent(id, FAR));
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
