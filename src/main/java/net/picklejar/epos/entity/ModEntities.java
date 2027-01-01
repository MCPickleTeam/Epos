package net.picklejar.epos.entity;

import java.util.List;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.furniture.Seat;
import net.picklejar.epos.entity.creature.Creature;
import net.picklejar.epos.entity.creature.CreatureActs;
import net.picklejar.epos.entity.creature.CreatureEggs;
import net.picklejar.epos.entity.creature.CreatureSpawns;
import net.picklejar.epos.item.Foods;
import net.picklejar.epos.registry.ModSounds;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Epos.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Person>> PERSON = ENTITIES.register("person",
            () -> EntityType.Builder.of(Person::new, MobCategory.MONSTER).sized(0.6F, 1.8F).vehicleAttachment(net.minecraft.world.entity.Avatar.DEFAULT_VEHICLE_ATTACHMENT).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "person"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Cancer>> CANCER = ENTITIES.register("cancer",
            () -> EntityType.Builder.of(Cancer::new, MobCategory.CREATURE).sized(0.7F, 0.5F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "cancer"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Bolotnyk>> BOLOTNYK = ENTITIES.register("bolotnyk",
            () -> EntityType.Builder.of(Bolotnyk::new, MobCategory.MONSTER).sized(1.3F, 0.9F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "bolotnyk"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Blindling>> BLINDLING = ENTITIES.register("blindling",
            () -> EntityType.Builder.of(Blindling::new, MobCategory.MONSTER).sized(0.9F, 1.15F).eyeHeight(1.0F).clientTrackingRange(8)
                    .notInPeaceful()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "blindling"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Creature>> CREATURE = creature("creature", 1, 1);
    public static final DeferredHolder<EntityType<?>, EntityType<Creature>> MOOSE = creature("moose", 1.4F, 2.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<Creature>> REARER = creature("rearer", 1.1F, 2.0F);
    public static final DeferredHolder<EntityType<?>, EntityType<Creature>> BISON = creature("bison", 1.5F, 2.1F);
    public static final DeferredHolder<EntityType<?>, EntityType<Creature>> DEER = creature("deer", 0.9F, 1.7F);
    public static final List<DeferredHolder<EntityType<?>, EntityType<Creature>>> CREATURES = List.of(CREATURE, MOOSE, REARER, BISON, DEER);

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownSpear>> THROWN_SPEAR = ENTITIES.register("thrown_spear",
            () -> EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F)
                    .clientTrackingRange(4).updateInterval(20)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "thrown_spear"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Seat>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC).noLootTable().noSummon().fireImmune().sized(0.0F, 0.0F)
                    .clientTrackingRange(8).build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "seat"))));

    public static final DeferredItem<SpawnEggItem> BANDIT_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(Epos.MODID, "bandit_spawn_egg"));
    public static final DeferredItem<SpawnEggItem> CANCER_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(Epos.MODID, "cancer_spawn_egg"));
    public static final DeferredItem<SpawnEggItem> BOLOTNYK_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(Epos.MODID, "bolotnyk_spawn_egg"));
    public static final DeferredItem<SpawnEggItem> BLINDLING_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(Epos.MODID, "blindling_spawn_egg"));
    private ModEntities() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<Creature>> creature(String name, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.<Creature>of(Creature::new, MobCategory.CREATURE).sized(width, height).clientTrackingRange(10)
                .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, name))));
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        BuiltInRegistries.ENTITY_TYPE.addAlias(Identifier.fromNamespaceAndPath(Epos.MODID, "bandit"), Identifier.fromNamespaceAndPath(Epos.MODID, "person"));
        ItemFactories.register("epos:npc_egg", (entry, properties) -> {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("epos_kind", (String) entry.extras().payload());
            return new SpawnEggItem(properties.spawnEgg(PERSON.get()).component(net.minecraft.core.component.DataComponents.ENTITY_DATA,
                    net.minecraft.world.item.component.TypedEntityData.of(PERSON.get(), tag)));
        });
        ItemFactories.register("epos:spawn_egg", (entry, properties) -> new SpawnEggItem(
                properties.spawnEgg(BuiltInRegistries.ENTITY_TYPE.getValue(
                        Identifier.parse((String) entry.extras().payload())))));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(PERSON.get(), Person.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(CANCER.get(), Cancer.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(BOLOTNYK.get(), Bolotnyk.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(BLINDLING.get(), Blindling.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) ->
                CREATURES.forEach(type -> event.put(type.get(), Creature.createAttributes().build())));
        CreatureActs.register(modEventBus);
        CreatureSpawns.register(modEventBus);
        Foods.register();
        CreatureEggs.register(modEventBus);
        modEventBus.addListener(BlindlingVariant::registries);
        Temper.register(modEventBus);
        ModSounds.register(modEventBus);
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(BOLOTNYK.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Bolotnyk::checkBolotnykSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(BLINDLING.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Blindling::checkBlindlingSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(CANCER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Cancer::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(NpcRecipes.Loader.ID, new NpcRecipes.Loader()));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(PERSON.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Person::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }
}
