package net.picklejar.epos.entity.creature;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.picklejar.epos.combat.MobSwing;
import net.picklejar.epos.entity.ModEntities;
import org.jspecify.annotations.Nullable;

public class Creature extends PathfinderMob {
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> VARIANT = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> MOVE = SynchedEntityData.defineId(Creature.class, EntityDataSerializers.STRING);

    private @Nullable CreatureKind kind;
    private boolean variantChosen;
    private int moved;
    private int rest;
    private boolean calm;
    private @Nullable LivingEntity struck;
    private int angry;
    private @Nullable LivingEntity threat;
    private int afraid;

    public double gait;
    public double gaitO;
    public float pace;
    public float paceO;
    public String shown = "";
    public String before = "";
    public int shownAt;
    public int beforeAt;

    public Creature(EntityType<? extends Creature> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ATTACK_KNOCKBACK)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, "");
        builder.define(VARIANT, "");
        builder.define(MOVE, "");
    }

    public Identifier kindId() {
        Identifier id = entityData.get(KIND).isEmpty() ? null : Identifier.tryParse(entityData.get(KIND));
        return id == null ? EntityType.getKey(getType()) : id;
    }

    public @Nullable CreatureKind kind() {
        return kind;
    }

    public Optional<CreatureVariant> variant() {
        Identifier id = entityData.get(VARIANT).isEmpty() ? null : Identifier.tryParse(entityData.get(VARIANT));
        return id == null ? Optional.empty() : registryAccess().lookupOrThrow(CreatureVariant.REGISTRY)
                .get(ResourceKey.create(CreatureVariant.REGISTRY, id)).map(Holder::value);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        settle();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (KIND.equals(accessor) && isAddedToLevel()) {
            settle();
        }
    }

    private record FlockData(Identifier creature) implements SpawnGroupData {
    }

    @Override
    @SuppressWarnings("deprecation")
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData group) {
        SpawnGroupData own = super.finalizeSpawn(level, difficulty, reason, group);
        boolean natural = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION;
        if (!natural || getType() != ModEntities.CREATURE.get() || !entityData.get(KIND).isEmpty()) {
            return own;
        }
        FlockData flock = group instanceof FlockData same ? same
                : CreatureSpawns.choose(level.registryAccess(), level.getBiome(blockPosition()), level.getRandom()).map(FlockData::new).orElse(null);
        if (flock != null) {
            entityData.set(KIND, flock.creature.toString());
        }
        return flock;
    }

    private void settle() {
        boolean named = getType() != ModEntities.CREATURE.get() || !entityData.get(KIND).isEmpty();
        kind = named ? CreatureKind.of(registryAccess(), kindId()).orElse(null) : null;
        refreshDimensions();
        if (kind == null || level().isClientSide()) {
            return;
        }
        applyAttributes();
        goalSelector.removeAllGoals(goal -> true);
        kind.acts().values().forEach(entry -> {
            Goal goal = entry.act().goal(this);
            if (goal != null) {
                goalSelector.addGoal(entry.priority(), goal);
            }
        });
    }

    private void applyAttributes() {
        boolean unhurt = getHealth() >= getMaxHealth();
        set(kind.attributes());
        variant().ifPresent(variant -> set(variant.attributes()));
        setHealth(unhurt ? getMaxHealth() : Math.min(getHealth(), getMaxHealth()));
    }

    private void set(Map<Holder<Attribute>, Double> values) {
        values.forEach((attribute, value) -> {
            AttributeInstance own = getAttribute(attribute);
            if (own != null) {
                own.setBaseValue(value);
            }
        });
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (kind == null || kind.size().isEmpty()) {
            return super.getDefaultDimensions(pose);
        }
        CreatureKind.Size size = kind.size().get();
        return EntityDimensions.scalable(size.width(), size.height()).withEyeHeight(size.eyes().orElse(size.height() * 0.85F)).scale(getAgeScale());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("creature", entityData.get(KIND));
        output.putString("variant", entityData.get(VARIANT));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("creature").ifPresent(id -> entityData.set(KIND, id));
        input.getString("variant").ifPresent(id -> entityData.set(VARIANT, id));
    }

    @Override
    protected Component getTypeName() {
        return getType() == ModEntities.CREATURE.get() ? nameOf(kindId()) : super.getTypeName();
    }

    public static Component nameOf(Identifier kind) {
        return Component.translatable(kind.toLanguageKey("entity"));
    }

    public CreatureKind.@Nullable Move move() {
        return kind == null ? null : kind.moves().get(entityData.get(MOVE));
    }

    public String moveName() {
        return entityData.get(MOVE);
    }

    public void start(String name) {
        start(name, false);
    }

    void start(String name, boolean calmly) {
        entityData.set(MOVE, name);
        moved = 0;
        calm = calmly;
        CreatureKind.Move move = move();
        if (move != null) {
            getNavigation().stop();
            move.sound().ifPresent(this::say);
        }
    }

    void say(Identifier sound) {
        playSound(sound(sound), 1, getVoicePitch());
    }

    public boolean moving() {
        return move() != null;
    }

    public boolean busy() {
        return moving() && !calm;
    }

    public boolean ready() {
        return rest <= 0 && !busy();
    }

    public boolean strike(LivingEntity target, String name) {
        CreatureKind.Move blow = kind == null ? null : kind.moves().get(name);
        if (blow == null) {
            return false;
        }
        struck = target;
        start(name);
        if (blow.hitsAt() > 0) {
            MobSwing.warn(this, target, blow.direction(), blow.hitsAt());
        }
        return true;
    }

    public boolean reaches(LivingEntity target, double reach) {
        return getBoundingBox().inflate(reach, 0.5, reach).intersects(target.getBoundingBox());
    }

    public void face(LivingEntity target) {
        setYRot(Mth.approachDegrees(getYRot(), towards(target), 14));
        yBodyRot = getYRot();
        getLookControl().setLookAt(target);
    }

    private float towards(LivingEntity target) {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
    }

    public void enrage(LivingEntity who, int ticks) {
        if (harmless(who)) {
            return;
        }
        setTarget(who);
        angry = ticks;
        calmMoveEnds();
    }

    public void fear(LivingEntity who, int ticks) {
        threat = who;
        afraid = ticks;
        calmMoveEnds();
    }

    private void calmMoveEnds() {
        if (moving() && calm) {
            start("");
        }
    }

    public @Nullable LivingEntity threat() {
        return afraid > 0 ? threat : null;
    }

    public List<Creature> herd(double within) {
        return within <= 0 ? List.of() : level().getEntitiesOfClass(Creature.class, getBoundingBox().inflate(within),
                other -> other != this && other.isAlive() && other.kindId().equals(kindId()));
    }

    public static boolean harmless(LivingEntity who) {
        return who instanceof Player player && (player.isCreative() || player.isSpectator());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (rest > 0) {
            rest--;
        }
        if (angry > 0 && --angry == 0) {
            setTarget(null);
        }
        if (afraid > 0 && (--afraid == 0 || threat == null || !threat.isAlive() || threat.level() != level)) {
            afraid = 0;
            threat = null;
        }
        CreatureKind.Move move = move();
        if (move == null) {
            return;
        }
        moved++;
        if (move.hitsAt() > 0) {
            blow(move);
        }
        if (moved >= move.ticks()) {
            if (move.hitsAt() > 0) {
                rest = move.rest();
                struck = null;
            }
            start("");
        }
    }

    private void blow(CreatureKind.Move move) {
        getNavigation().stop();
        boolean there = struck != null && struck.isAlive();
        if (there && moved < move.hitsAt() - 4) {
            face(struck);
        }
        if (moved == move.hitsAt()) {
            if (there && reaches(struck, move.reach()) && Math.abs(Mth.wrapDegrees(towards(struck) - getYRot())) < 60) {
                MobSwing.land(this, struck, move.direction());
            } else {
                playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.7F, 0.7F);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            calmMoveEnds();
            if (kind != null && source.getEntity() instanceof LivingEntity attacker && attacker != this && !harmless(attacker)) {
                kind.acts().values().forEach(entry -> entry.act().hurt(this, attacker));
            }
        }
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            animate();
        } else if (!variantChosen) {
            variantChosen = true;
            if (kind != null && variant().isEmpty()) {
                CreatureVariant.choose(registryAccess(), kindId(), level().getBiome(blockPosition()), getRandom()).ifPresent(chosen -> {
                    entityData.set(VARIANT, chosen.toString());
                    applyAttributes();
                });
            }
        }
    }

    private void animate() {
        String now = moveName();
        if (!now.equals(shown)) {
            before = shown;
            beforeAt = shownAt;
            shown = now;
            shownAt = tickCount;
        }
        double step = Math.min(position().subtract(xo, yo, zo).horizontalDistance(), 1);
        gaitO = gait;
        gait += step;
        paceO = pace;
        pace += (float) ((step - pace) * 0.35);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        Identifier loot = kind == null ? null : kind.loot().orElse(null);
        if (loot == null && getType() == ModEntities.CREATURE.get()) {
            loot = kindId().withPrefix("entities/");
        }
        if (loot == null) {
            super.dropFromLootTable(level, source, playerKilled);
        } else {
            dropFromLootTable(level, source, playerKilled, ResourceKey.create(Registries.LOOT_TABLE, loot));
        }
    }

    private static SoundEvent sound(Identifier id) {
        return BuiltInRegistries.SOUND_EVENT.getOptional(id).orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
    }

    private @Nullable SoundEvent voice(String name) {
        Identifier id = kind == null ? null : variant().map(variant -> variant.sounds().get(name)).orElse(kind.sounds().get(name));
        return id == null ? null : sound(id);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return voice("ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return voice("death");
    }

    @Override
    public int getAmbientSoundInterval() {
        return kind == null ? 500 : kind.callsEvery().orElse(500);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundEvent step = voice("step");
        playSound(step == null ? SoundEvents.CAMEL_STEP : step, 0.2F, 0.8F);
    }
}
