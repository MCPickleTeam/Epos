package net.picklejar.ignemadferrum.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.registry.ModSounds;
import org.jspecify.annotations.Nullable;

public class Blindling extends Monster implements Gesture.Performer {
    private static final EntityDataAccessor<String> TEXTURE = SynchedEntityData.defineId(Blindling.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> GESTURE = SynchedEntityData.defineId(Blindling.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PERCH = SynchedEntityData.defineId(Blindling.class, EntityDataSerializers.INT);
    private static final String USUAL = IgnemAdFerrum.MODID + ":entity/blindling/forest";
    private static final EntityDimensions UPRIGHT = EntityDimensions.scalable(0.9F, 2.1F).withEyeHeight(1.8F);
    private static final Identifier STRENGTH = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "variant_strength");
    private static final double CLIMB = 0.09;
    private static final double FAR = 20;
    private static final double ANSWERS_WITHIN = 10;
    private static final int GETS_OVER = 30;
    private static final int QUIET_AFTER = 60;
    private static final int SHOWS_AFTER = 3;
    private static final int LETS_GO_AFTER = 3;
    private static final int KINDS = 16;
    private static final int LONGEST_FLIGHT = 40;
    private static final double LONGEST_VAULT = 6;
    private static final int TUMBLES_EVERY = 30;

    private static final TagKey<Biome> HAUNT = TagKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "blindlings_haunt"));
    private static final TagKey<Biome> ROAM = TagKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "blindlings_roam"));
    private static final double HAUNT_CHANCE = 1 / 60.0;
    private static final double ROAM_CHANCE = 1 / 400.0;
    private static final double STRAY_CHANCE = 1 / 1200.0;
    private static final int TERRITORY = 96;
    private static final int PACK = 4;

    public enum Hold { NONE, CLIMBING, CLINGING, SCALING }

    private int gestureLeft;
    private int heldAt;
    private int heardAt;
    private boolean scales;
    private int scaled;
    private int ledge;
    private Direction ledgeFrom = Direction.NORTH;
    private int answerIn;
    private @Nullable Vec3 flight;
    private @Nullable Perch landing;
    private @Nullable Vec3 corner;
    private int flown;
    private int tumbleIn;
    private @Nullable Perch perch;
    private int seenGesture;
    private boolean wasUpright;

    public Gesture shown = Gesture.NONE;
    public Gesture before = Gesture.NONE;
    public int shownAt;
    public int beforeAt;
    public double gait;
    public double gaitO;
    public double climbed;
    public double climbedO;
    public float pace;
    public float paceO;

    public Blindling(EntityType<? extends Blindling> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.LEAVES, 0.5F);
    }

    public static boolean checkBlindlingSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) {
            return true;
        }
        double share = ModConfigs.getGameplay().getBlindlingShare();
        if (share <= 0 || pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ())) {
            return false;
        }
        List<Blindling> around = level.getEntitiesOfClass(Blindling.class, new AABB(pos).inflate(TERRITORY));
        if (!around.isEmpty()) {
            return around.size() < PACK && around.stream().anyMatch(other -> other.tickCount < 20 && other.blockPosition().closerThan(pos, 16));
        }
        Holder<Biome> biome = level.getBiome(pos);
        return random.nextDouble() < share * (biome.is(HAUNT) ? HAUNT_CHANCE : biome.is(ROAM) ? ROAM_CHANCE : STRAY_CHANCE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.SAFE_FALL_DISTANCE, 20.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HitAndRun(this));
        goalSelector.addGoal(3, new Stalking(this));
        goalSelector.addGoal(4, new Perching(this));
        goalSelector.addGoal(5, new Rummaging(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TEXTURE, USUAL);
        builder.define(GESTURE, 0);
        builder.define(PERCH, 0);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData group) {
        BlindlingVariant.choose(level.registryAccess().lookupOrThrow(BlindlingVariant.REGISTRY), level.getBiome(blockPosition()), getRandom())
                .ifPresent(variant -> become(variant.value()));
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    private void become(BlindlingVariant variant) {
        entityData.set(TEXTURE, variant.texture().toString());
        AttributeModifier stronger = new AttributeModifier(STRENGTH, variant.strength() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(stronger);
        getAttribute(Attributes.ATTACK_DAMAGE).addOrReplacePermanentModifier(stronger);
        setHealth(getMaxHealth());
    }

    public Identifier texture() {
        Identifier texture = Identifier.tryParse(entityData.get(TEXTURE));
        return (texture == null ? Identifier.parse(USUAL) : texture).withPath(path -> "textures/" + path + ".png");
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("iaf_texture", entityData.get(TEXTURE));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("iaf_texture").ifPresent(texture -> entityData.set(TEXTURE, texture));
    }

    @Override
    public void perform(Gesture gesture) {
        pose(gesture);
        switch (gesture) {
            case HOWL -> playSound(ModSounds.BLINDLING_NOTICE.get(), 1.0F, getVoicePitch());
            case SNIFF, DIG -> playSound(ModSounds.BLINDLING_SNIFF.get(), 1.0F, getVoicePitch());
            case RISE -> playSound(ModSounds.BLINDLING_GROWL.get(), 0.8F, getVoicePitch() * 0.8F);
            case SNARL, CROUCH -> playSound(ModSounds.BLINDLING_SNARL.get(), 1.0F, getVoicePitch());
            case LEAP -> playSound((known() ? ModSounds.BLINDLING_ATTACK : ModSounds.BLINDLING_STRANGE_ATTACK).get(), 1.0F, getVoicePitch());
            default -> {
            }
        }
    }

    private void pose(Gesture gesture) {
        gestureLeft = gesture.ticks;
        entityData.set(GESTURE, gesture.ordinal() + (entityData.get(GESTURE) / KINDS + 1) % 1024 * KINDS);
    }

    private boolean known() {
        return getTarget() instanceof Player || getLastHurtByMob() instanceof Player;
    }

    @Override
    public Gesture performing() {
        return Gesture.byIndex(entityData.get(GESTURE) % KINDS);
    }

    public Hold hold() {
        return Hold.values()[Math.clamp(entityData.get(PERCH), 0, 3)];
    }

    @Override
    public boolean perched() {
        return hold() == Hold.CLIMBING || hold() == Hold.CLINGING;
    }

    @Override
    public void letGo() {
        entityData.set(PERCH, 0);
        perch = null;
        corner = null;
        if (flight != null) {
            land();
        }
    }

    @Nullable Perch perch() {
        return perch;
    }

    boolean climb(Perch on, boolean up) {
        perch = on;
        heldAt = tickCount;
        getNavigation().stop();
        setYRot(on.wall().toYRot());
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        double wanted = up ? on.top() : on.foot().getY();
        double rise = Mth.clamp(wanted - getY(), -CLIMB, CLIMB);
        boolean there = Math.abs(wanted - getY()) < 0.05;
        entityData.set(PERCH, there && up ? Hold.CLINGING.ordinal() : Hold.CLIMBING.ordinal());
        if (corner != null && corner.subtract(position()).horizontalDistance() < 0.2) {
            corner = null;
        }
        Vec3 centre = corner == null ? on.centre() : corner;
        setDeltaMovement(Mth.clamp(centre.x - getX(), -0.15, 0.15), there ? 0 : rise, Mth.clamp(centre.z - getZ(), -0.15, 0.15));
        resetFallDistance();
        if (!there && tickCount % 11 == 0) {
            scrape(on.wall());
        }
        return there;
    }

    @Override
    public boolean lurking() {
        return (hold() == Hold.CLINGING || crouchesInLeaves()) && tickCount - heardAt > QUIET_AFTER;
    }

    private boolean crouchesInLeaves() {
        return level().getBlockState(blockPosition()).is(BlockTags.LEAVES) && getDeltaMovement().horizontalDistanceSqr() < 0.001;
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        heardAt = tickCount;
        super.playSound(sound, volume, pitch);
    }

    private void scrape(Direction wall) {
        BlockPos at = BlockPos.containing(getX(), getY() + 1, getZ()).relative(wall);
        SoundType sound = level().getBlockState(at).getSoundType(level(), at, this);
        playSound(sound.getHitSound(), 0.6F, sound.getPitch() * 0.8F);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new Scaling(this, level);
    }

    @Override
    public boolean onClimbable() {
        return scales || super.onClimbable();
    }

    private void scale() {
        scales = horizontalCollision && getNavigation() instanceof Scaling way && way.straight() && !perched() && !isInWater() && performing() != Gesture.CROUCH && performing() != Gesture.LEAP;
        scaled = scales && !onGround() ? Math.min(scaled + 1, SHOWS_AFTER + LETS_GO_AFTER) : Math.max(0, scaled - 1);
        if (perched()) {
            return;
        }
        overhang();
        boolean shows = hold() == Hold.SCALING ? scaled > SHOWS_AFTER && !onGround() : scaled >= SHOWS_AFTER + LETS_GO_AFTER;
        entityData.set(PERCH, shows ? Hold.SCALING.ordinal() : 0);
        if (shows && tickCount % 11 == 0) {
            scrape(wall());
        }
    }

    private void overhang() {
        if (scales && verticalCollision && !verticalCollisionBelow && ledge == 0) {
            ledge = GETS_OVER;
            ledgeFrom = wall().getOpposite();
        }
        if (ledge <= 0) {
            return;
        }
        ledge--;
        scales = true;
        boolean under = !level().noCollision(this, getBoundingBox().move(0, 0.2, 0));
        setDeltaMovement(under ? ledgeFrom.getStepX() * 0.15 : 0, under ? 0.02 : 0.2, under ? ledgeFrom.getStepZ() * 0.15 : 0);
        if (!under && horizontalCollision) {
            ledge = 0;
        }
    }

    private Direction wall() {
        Direction best = Direction.fromYRot(getYRot());
        float least = 360;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            float turn = Math.abs(Mth.wrapDegrees(side.toYRot() - getYRot()));
            if (turn < least && !level().noCollision(this, getBoundingBox().move(side.getStepX() * 0.15, 0, side.getStepZ() * 0.15))) {
                least = turn;
                best = side;
            }
        }
        return best;
    }

    void leapAt(LivingEntity target) {
        letGo();
        launch(target.position().add(target.getKnownMovement().multiply(5, 0, 5)).add(0, target.getBbHeight() * 0.35, 0), flight(target));
    }

    boolean flying() {
        return flight != null;
    }

    boolean hop(Perch to) {
        Vec3 at = new Vec3(to.centre().x, to.top(), to.centre().z);
        return fly(at, to);
    }

    boolean turn(Perch to) {
        if (perch == null) {
            return false;
        }
        Vec3 out = perch.centre().add(to.centre()).subtract(Vec3.atBottomCenterOf(perch.foot().relative(perch.wall()))).with(Direction.Axis.Y, getY());
        if (!level().noCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(out).deflate(0.1))) {
            return false;
        }
        corner = out;
        perch = to;
        return true;
    }

    boolean across(LivingEntity prey, double wanted, int radius) {
        Perch next = Perch.across(this, prey, wanted, radius);
        if (next != null) {
            return hop(next);
        }
        Perch side = perch == null ? null : perch.turned(this, prey);
        return side != null && turn(side);
    }

    boolean vault(Vec3 to) {
        double far = to.subtract(position()).horizontalDistance();
        return onGround() && far > 2 && far <= LONGEST_VAULT && Math.abs(to.y - getY()) < 1.5 && clears(to) && fly(to, null);
    }

    private boolean fly(Vec3 to, @Nullable Perch on) {
        letGo();
        getNavigation().stop();
        flight = to;
        landing = on;
        flown = 0;
        tumbleIn = TUMBLES_EVERY;
        pose(Gesture.LEAP);
        rustle();
        launch(to, ticks(to));
        return true;
    }

    private void land() {
        flight = null;
        landing = null;
        pose(Gesture.NONE);
    }

    private void rustle() {
        BlockState at = level().getBlockState(blockPosition());
        SoundType sound = at.is(BlockTags.LEAVES) ? at.getSoundType(level(), blockPosition(), this) : SoundType.GRASS;
        playSound(sound.getStepSound(), 0.5F, sound.getPitch());
    }

    private int ticks(Vec3 to) {
        return (int) Math.clamp(Math.round(8 + to.subtract(position()).horizontalDistance() * 0.8), 8, 18);
    }

    boolean clears(Vec3 to) {
        Vec3 from = position();
        int ticks = ticks(to);
        double arc = getGravity() * ticks * ticks / 8;
        for (int i = 1; i < 8; i++) {
            double share = i / 8.0;
            Vec3 at = from.lerp(to, share).add(0, 4 * arc * share * (1 - share), 0);
            if (!level().noCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(0.1))) {
                return false;
            }
        }
        return true;
    }

    private void glide() {
        if (flight == null) {
            return;
        }
        flown++;
        if (landing != null && flown > 3 && flight.subtract(position()).horizontalDistance() < 0.9 && Math.abs(flight.y - getY()) < 1.6) {
            Perch on = landing;
            land();
            rustle();
            climb(on, true);
        } else if (flown > 3 && onGround() || isInWater() || flown > LONGEST_FLIGHT) {
            land();
            rustle();
        }
    }

    private void tumble() {
        if (tumbleIn > 0) {
            tumbleIn--;
            return;
        }
        if (tickCount % 4 != 0 || !onGround() || isInWater() || performing() != Gesture.NONE || getNavigation().isDone() || calm()) {
            return;
        }
        Vec3 way = getDeltaMovement().multiply(1, 0, 1);
        if (way.lengthSqr() < 0.002) {
            return;
        }
        Vec3 ahead = way.normalize();
        if (level().getBlockState(blockPosition()).is(BlockTags.LEAVES)
                || !level().getBlockState(BlockPos.containing(position().add(ahead.scale(1.6)))).is(BlockTags.LEAVES)) {
            return;
        }
        Vec3 to = position().add(ahead.scale(4));
        BlockPos ground = BlockPos.containing(to).below();
        if (level().getBlockState(ground).isSolid() && level().getFluidState(ground.above()).isEmpty()) {
            vault(to);
        }
    }

    private void launch(Vec3 to, int ticks) {
        double x = to.x - getX();
        double z = to.z - getZ();
        double y = to.y - getY();
        double drag = 0;
        double share = 1;
        double lift = 0;
        double liftShare = 1;
        double fall = 0;
        double falling = 0;
        for (int i = 0; i < ticks; i++) {
            drag += share;
            share *= 0.91;
            lift += liftShare;
            liftShare *= 0.98;
            fall += falling;
            falling = (falling + getGravity()) * 0.98;
        }
        setOnGround(false);
        setDeltaMovement(x / drag, Mth.clamp((y + fall) / lift, -0.4, 0.9), z / drag);
        needsSync = true;
        float yaw = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    int flight(LivingEntity target) {
        double distance = position().subtract(target.position()).horizontalDistance();
        double drop = Math.max(0, getY() - target.getY());
        long falls = (long) Math.ceil((Math.sqrt(0.16 + 0.16 * drop) - 0.4) / 0.08);
        return (int) Math.clamp(Math.max(Math.round(7 + distance * 0.8), falls), 8, 20);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (gestureLeft > 0 && --gestureLeft == 0) {
            perform(Gesture.NONE);
        }
        if (performing() == Gesture.DIG && gestureLeft > 30 && gestureLeft < 72 && gestureLeft % 9 == 0) {
            BlockPos below = getOnPos();
            SoundType sound = level.getBlockState(below).getSoundType(level, below, this);
            playSound(sound.getHitSound(), 0.8F, sound.getPitch() * 0.8F);
        }
        if (answerIn > 0 && --answerIn == 0 && calm()) {
            playSound(ModSounds.BLINDLING_MURMUR.get(), 1.0F, getVoicePitch());
        }
        glide();
        tumble();
        if (perched() && tickCount - heldAt > 5) {
            letGo();
        }
    }

    @Override
    public boolean isNoGravity() {
        return perched() || super.isNoGravity();
    }

    @Override
    public boolean isPushable() {
        return !perched() && super.isPushable();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return upright() ? UPRIGHT : super.getDefaultDimensions(pose);
    }

    private boolean upright() {
        return entityData != null && (performing() == Gesture.RISE || hold() != Hold.NONE);
    }

    @Override
    public void tick() {
        double y = getY();
        super.tick();
        if (upright() != wasUpright) {
            wasUpright = upright();
            refreshDimensions();
        }
        if (!level().isClientSide()) {
            scale();
        }
        if (hold() != Hold.NONE) {
            float yaw = hold() == Hold.SCALING ? wall().toYRot() : Math.round(getYRot() / 90) * 90F;
            yBodyRot = yaw;
            yBodyRotO = yaw;
        }
        if (level().isClientSide()) {
            animate(getY() - y);
        }
    }

    private void animate(double up) {
        int now = entityData.get(GESTURE);
        if (now != seenGesture) {
            seenGesture = now;
            before = shown;
            beforeAt = shownAt;
            shown = performing();
            shownAt = tickCount;
        }
        double step = position().subtract(xo, yo, zo).horizontalDistance();
        gaitO = gait;
        gait += Math.min(step, 1);
        climbedO = climbed;
        climbed += up;
        paceO = pace;
        pace += (float) ((Math.min(step, 1) - pace) * 0.35);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && perched()) {
            letGo();
        }
        return hurt;
    }

    private boolean calm() {
        Encounter encounter = Encounter.of(this);
        return getTarget() == null && (encounter == null || !encounter.busy() && !encounter.stalking());
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (!calm()) {
            return getTarget() == null ? ModSounds.BLINDLING_MURMUR.get() : ModSounds.BLINDLING_GROWL.get();
        }
        if (level().getNearestPlayer(getX(), getY(), getZ(), FAR, false) != null) {
            return ModSounds.BLINDLING_MURMUR.get();
        }
        return random.nextInt(6) == 0 ? ModSounds.BLINDLING_SCREAM.get() : ModSounds.BLINDLING_MURMUR.get();
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        if (calm() && random.nextInt(3) == 0) {
            level().getEntitiesOfClass(Blindling.class, getBoundingBox().inflate(ANSWERS_WITHIN),
                    other -> other != this && other.isAlive() && other.answerIn == 0 && other.calm()).stream().findAny()
                    .ifPresent(other -> other.answerIn = 25 + random.nextInt(35));
        }
    }

    @Override
    public void hush() {
        answerIn = 0;
        if (level() instanceof ServerLevel level) {
            level.getChunkSource().sendToTrackingPlayers(this,
                    new ClientboundStopSoundPacket(ModSounds.BLINDLING_MURMUR.getId(), getSoundSource()));
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return calm() ? 900 : 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return (known() ? ModSounds.BLINDLING_HURT : ModSounds.BLINDLING_STRANGE_HURT).get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return (known() ? ModSounds.BLINDLING_DEATH : ModSounds.BLINDLING_STRANGE_DEATH).get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.POLAR_BEAR_STEP, 0.15F, 1.3F);
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return getTarget() == player;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }
}
