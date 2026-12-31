package net.picklejar.ignemadferrum.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record Temper(HolderSet<EntityType<?>> entities, HolderSet<EntityType<?>> others, Optional<HolderSet<EntityType<?>>> spared, float hunts, Optional<Fire> fire, double notices, double pack, int fights, int forgets, boolean scavenges, double disturbed,
        List<Act> scene, Map<Reaction, Integer> meets, Map<Reaction, Integer> hurt) {
    public static final ResourceKey<Registry<Temper>> REGISTRY =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "temper"));

    private static final Codec<Map<Reaction, Integer>> CHOICES =
            Codec.unboundedMap(Reaction.CODEC, ExtraCodecs.NON_NEGATIVE_INT);

    private static final Codec<Temper> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).fieldOf("entities").forGetter(Temper::entities),
            RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).optionalFieldOf("also_meets", HolderSet.empty()).forGetter(Temper::others),
            RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).optionalFieldOf("hunts_all_but").forGetter(Temper::spared),
            Codec.floatRange(0, 1).optionalFieldOf("hunt_chance", 0.25F).forGetter(Temper::hunts),
            Fire.CODEC.optionalFieldOf("fears_fire").forGetter(Temper::fire),
            Codec.doubleRange(1, 64).optionalFieldOf("notices_within", 16.0).forGetter(Temper::notices),
            Codec.doubleRange(0, 64).optionalFieldOf("pack_within", 0.0).forGetter(Temper::pack),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("fights_for", 30).forGetter(Temper::fights),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("forgets_for", 90).forGetter(Temper::forgets),
            Codec.BOOL.optionalFieldOf("scavenges", false).forGetter(Temper::scavenges),
            Codec.doubleRange(0, 64).optionalFieldOf("disturbed_within", 7.0).forGetter(Temper::disturbed),
            Act.CODEC.listOf().optionalFieldOf("scene", List.of()).forGetter(Temper::scene),
            CHOICES.optionalFieldOf("when_met", Map.of()).forGetter(Temper::meets),
            CHOICES.optionalFieldOf("when_hurt", Map.of()).forGetter(Temper::hurt)
    ).apply(instance, Temper::new));

    public record Fire(HolderSet<Block> blocks, HolderSet<Item> held, double within) {
        private static final Codec<Fire> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("blocks", HolderSet.empty()).forGetter(Fire::blocks),
                RegistryCodecs.homogeneousList(Registries.ITEM).optionalFieldOf("held", HolderSet.empty()).forGetter(Fire::held),
                Codec.doubleRange(1, 12).optionalFieldOf("within", 6.0).forGetter(Fire::within)
        ).apply(instance, Fire::new));
    }

    public record Act(Gesture gesture, float chance) {
        private static final Codec<Act> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Gesture.CODEC.fieldOf("act").forGetter(Act::gesture),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 1.0F).forGetter(Act::chance)
        ).apply(instance, Act::new));
    }

    public enum Reaction implements StringRepresentable {
        ATTACK("attack"),
        CIRCLE("circle"),
        SNIFF("sniff"),
        SNARL("snarl"),
        FLEE("flee");

        private static final Codec<Reaction> CODEC = StringRepresentable.fromEnum(Reaction::values);

        private final String name;

        Reaction(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        static Optional<Reaction> choose(Map<Reaction, Integer> choices, RandomSource random) {
            int total = choices.values().stream().mapToInt(Integer::intValue).sum();
            if (total <= 0) {
                return Optional.empty();
            }
            int left = random.nextInt(total);
            for (Reaction reaction : values()) {
                left -= choices.getOrDefault(reaction, 0);
                if (left < 0) {
                    return Optional.of(reaction);
                }
            }
            return Optional.empty();
        }
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry(REGISTRY, CODEC));
        NeoForge.EVENT_BUS.addListener(Temper::onJoin);
        NeoForge.EVENT_BUS.addListener(Temper::onHurt);
        Lure.register();
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob mob) || Encounter.of(mob) != null) {
            return;
        }
        event.getLevel().registryAccess().lookupOrThrow(REGISTRY).stream()
                .filter(temper -> temper.entities.contains(mob.typeHolder())).findFirst()
                .ifPresent(temper -> {
                    mob.goalSelector.addGoal(1, new Encounter(mob, temper));
                    temper.fire.ifPresent(fire -> mob.goalSelector.addGoal(0, new FireFright(mob, fire)));
                });
    }

    private static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof PathfinderMob mob) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker == mob || attacker.getType() == mob.getType()
                || attacker instanceof Player player && player.getAbilities().invulnerable) {
            return;
        }
        Encounter encounter = Encounter.of(mob);
        if (encounter != null) {
            encounter.hurtBy(attacker);
        }
    }
}
