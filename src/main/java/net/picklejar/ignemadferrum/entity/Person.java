package net.picklejar.ignemadferrum.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.Shields;
import net.picklejar.ignemadferrum.entity.behavior.Behavior;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.faction.Faction;
import net.picklejar.ignemadferrum.faction.Factions;
import net.picklejar.ignemadferrum.faction.Reputation;
import net.picklejar.ignemadferrum.faction.ReputationRank;
import org.jspecify.annotations.Nullable;

public class Person extends Monster {
    private static final EntityDataAccessor<String> FACE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final String DEFAULT_FACE = IgnemAdFerrum.MODID + ":textures/entity/npc/face_00.png";

    private final NonNullList<ItemStack> kept = NonNullList.withSize(EquipmentSlotKind.KEPT.length, ItemStack.EMPTY);
    private boolean rolled;
    private ItemStack stowed = ItemStack.EMPTY;
    private boolean called;
    private Behavior.Whole behavior = Behavior.Whole.NONE;

    public Person(EntityType<? extends Person> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
    }

    public Identifier kind() {
        String kind = entityData.get(KIND);
        return kind.isEmpty() ? null : Identifier.tryParse(kind);
    }

    private NpcRecipes.Recipe recipe() {
        Identifier kind = kind();
        return kind == null ? null : NpcRecipes.get(kind);
    }

    NpcRecipes.@Nullable Fear fear() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? null : recipe.fear();
    }

    public @Nullable Identifier faction() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? null : recipe.faction();
    }

    public float worth() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? 0 : recipe.worth();
    }

    public boolean outlaw() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe != null && recipe.outlaw();
    }

    public Faction.Relation relation(LivingEntity other) {
        if (other instanceof Person person && outlaw() != person.outlaw()) {
            return Faction.Relation.ENEMY;
        }
        return faction() == null || !(other instanceof Person person) || person.faction() == null ? Faction.Relation.NEUTRAL
                : faction().equals(person.faction()) ? Faction.Relation.ALLY
                : Factions.of(level().registryAccess()).relation(faction(), person.faction());
    }

    @Override
    public boolean canAttack(LivingEntity other) {
        return super.canAttack(other) && (!hasHome() || getHomePosition().closerToCenterThan(other.position(), behavior.chases()));
    }

    public void draw() {
        if (!stowed.isEmpty() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, stowed);
            stowed = ItemStack.EMPTY;
        }
    }

    public void putAway() {
        if (stowed.isEmpty()) {
            stowed = getMainHandItem();
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    public static void settle(ServerLevelAccessor level, Identifier kind, BlockPos home) {
        Person person = ModEntities.PERSON.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (person == null || NpcRecipes.get(kind) == null) {
            IgnemAdFerrum.LOGGER.warn("Nobody to settle: " + kind);
            return;
        }
        person.entityData.set(KIND, kind.toString());
        person.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
        person.setHomeTo(home, Behavior.Whole.NONE.roams());
        person.setPersistenceRequired();
        person.finalizeSpawn(level, level.getCurrentDifficultyAt(home), EntitySpawnReason.STRUCTURE, null);
        level.addFreshEntityWithPassengers(person);
    }

    public static @Nullable Person arrive(ServerLevel level, Identifier kind, BlockPos pos, EntitySpawnReason reason) {
        Person person = ModEntities.PERSON.get().create(level, reason);
        if (person == null || NpcRecipes.get(kind) == null) {
            IgnemAdFerrum.LOGGER.warn("Nobody to come: " + kind);
            return null;
        }
        person.entityData.set(KIND, kind.toString());
        person.snapTo(pos.getX() + 0.2 + level.getRandom().nextDouble() * 0.6, pos.getY(), pos.getZ() + 0.2 + level.getRandom().nextDouble() * 0.6,
                level.getRandom().nextFloat() * 360.0F, 0.0F);
        person.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        level.addFreshEntityWithPassengers(person);
        return person;
    }

    public boolean called() {
        return called;
    }

    public void call() {
        called = true;
    }

    public boolean novice() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe != null && recipe.novice();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, DEFAULT_FACE);
        builder.define(KIND, "");
    }

    public Identifier face() {
        Identifier face = Identifier.tryParse(entityData.get(FACE));
        return face != null ? face : Identifier.parse(DEFAULT_FACE);
    }

    @Override
    protected Component getTypeName() {
        Identifier kind = kind();
        return kind == null ? super.getTypeName() : Component.translatable("entity." + kind.getNamespace() + "." + kind.getPath());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || faction() == null || level().isClientSide() || !behavior.talks() || getTarget() != null) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer speaker) {
            List<Component> words = Reputation.rank(player, faction()).map(ReputationRank::greetings).orElse(List.of());
            if (!words.isEmpty()) {
                getLookControl().setLookAt(player);
                speaker.sendOverlayMessage(Component.translatable("reputation.epos.says", getDisplayName(), words.get(getRandom().nextInt(words.size()))));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return behavior.acts().stream().anyMatch(entry -> entry.act().threatens(this, player));
    }

    private void behave() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            return;
        }
        recipe.attributes().forEach((id, value) -> BuiltInRegistries.ATTRIBUTE.get(id).map(this::getAttribute).ifPresent(own -> own.setBaseValue(value)));
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != recipe.health()) {
            health.setBaseValue(recipe.health());
            setHealth(getMaxHealth());
        }
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(recipe.speed());
        }
        if (!level().isClientSide()) {
            act(recipe.behavior());
        }
    }

    private void act(Identifier id) {
        behavior = Behavior.of(level().registryAccess(), id);
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
        getNavigation().setCanOpenDoors(false);
        if (hasHome()) {
            setHomeTo(getHomePosition(), behavior.roams());
        }
        for (Behavior.Entry entry : behavior.acts()) {
            Goal goal = entry.act().goal(this);
            if (goal != null) {
                (entry.act().targeting() ? targetSelector : goalSelector).addGoal(entry.priority(), goal);
            }
        }
    }

    private static boolean fits(NpcRecipes.Spawn spawn, LevelAccessor level, BlockPos pos, Identifier kind) {
        if (!level.getBiome(pos).is(spawn.biomes())) {
            return false;
        }
        if (spawn.sky() && !level.canSeeSky(pos)) {
            return false;
        }
        String id = kind.toString();
        return level.getEntitiesOfClass(Person.class, new AABB(pos).inflate(spawn.radius()), p -> id.equals(p.entityData.get(KIND))).size()
                < spawn.maxNearby();
    }

    private static Identifier spawnKind(LevelAccessor level, BlockPos pos, RandomSource random) {
        List<Map.Entry<Identifier, NpcRecipes.Recipe>> fitting = new ArrayList<>();
        int total = 0;
        for (Map.Entry<Identifier, NpcRecipes.Recipe> entry : NpcRecipes.all().entrySet()) {
            NpcRecipes.Spawn spawn = entry.getValue().spawn();
            if (spawn != null && fits(spawn, level, pos, entry.getKey())) {
                fitting.add(entry);
                total += spawn.weight();
            }
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Map.Entry<Identifier, NpcRecipes.Recipe> entry : fitting) {
            roll -= entry.getValue().spawn().weight();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static boolean checkSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) {
            return true;
        }
        return spawnKind(level, pos, random) != null;
    }

    public ItemStack worn(EquipmentSlotKind kind) {
        return kind.vanilla != null ? getItemBySlot(kind.vanilla) : kept.get(kind.keptIndex());
    }

    private void wear(EquipmentSlotKind kind, ItemStack stack) {
        if (kind.vanilla != null) {
            setItemSlot(kind.vanilla, stack);
        } else {
            kept.set(kind.keptIndex(), stack);
        }
    }

    private void dress() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            IgnemAdFerrum.LOGGER.warn("No npc recipe " + entityData.get(KIND));
            return;
        }
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            wear(kind, ItemStack.EMPTY);
        }
        NpcRecipes.Person person = recipe.roll(getRandom());
        if (person.face() != null) {
            entityData.set(FACE, person.face().toString());
        }
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(person.height());
        }
        person.worn().forEach(this::wear);
        stowed = ItemStack.EMPTY;
        setItemSlot(EquipmentSlot.MAINHAND, person.weapon());
        setItemSlot(EquipmentSlot.OFFHAND, !person.offhand().isEmpty() && !Shields.twoHanded(person.weapon()) ? person.offhand() : ItemStack.EMPTY);
        behave();
    }

    @Override
    @SuppressWarnings("deprecation")
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        rolled = true;
        if (kind() == null) {
            Identifier kind = spawnKind(level, blockPosition(), getRandom());
            if (kind == null) {
                kind = NpcRecipes.all().entrySet().stream().filter(entry -> entry.getValue().spawn() != null).map(Map.Entry::getKey).findFirst().orElse(null);
            }
            if (kind == null) {
                setSpawnCancelled(true);
                return result;
            }
            entityData.set(KIND, kind.toString());
        }
        dress();
        return result;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        NpcRecipes.Recipe recipe = recipe();
        float[] layers = recipe != null ? recipe.layerDrops() : new float[] {0, 0, 0, 0};
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            ItemStack stack = worn(kind);
            if (!stack.isEmpty() && getRandom().nextFloat() < layers[Math.clamp(kind.layer, 0, 3)]) {
                spawnAtLocation(level, stack.copy());
            }
        }
        float held = recipe != null ? recipe.weaponDrop() : 0;
        for (ItemStack stack : List.of(getMainHandItem(), getOffhandItem(), stowed)) {
            if (!stack.isEmpty() && getRandom().nextFloat() < held) {
                spawnAtLocation(level, stack.copy());
            }
        }
    }

    public List<ItemStack> wornList() {
        List<ItemStack> list = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            list.add(worn(kind));
        }
        return list;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("iaf_worn", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(kept));
        output.store("iaf_stowed", ItemStack.OPTIONAL_CODEC, stowed);
        output.putBoolean("iaf_called", called);
        output.putString("iaf_face", entityData.get(FACE));
        output.putString("iaf_kind", entityData.get(KIND));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String before = entityData.get(KIND);
        Optional<List<ItemStack>> dressed = input.read("iaf_worn", ItemStack.OPTIONAL_CODEC.listOf());
        dressed.ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), kept.size()); i++) {
                kept.set(i, list.get(i));
            }
        });
        stowed = input.read("iaf_stowed", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        called = input.getBooleanOr("iaf_called", false);
        input.getString("iaf_face").ifPresent(face -> entityData.set(FACE, face));
        String kind = input.getStringOr("iaf_kind", "epos:bandit");
        entityData.set(KIND, kind);
        if ((dressed.isEmpty() || rolled && !kind.equals(before)) && !level().isClientSide()) {
            dress();
        } else {
            behave();
        }
    }
}
