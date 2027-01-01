package net.picklejar.epos.entity;

import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.epos.Epos;
import net.picklejar.epos.skills.Skills;

public final class Downed {
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(Epos.MODID, "downed");
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Epos.MODID);
    private static final Supplier<AttachmentType<Long>> UNTIL = ATTACHMENTS.register("downed_until",
            () -> AttachmentType.builder(() -> 0L).sync(ByteBufCodecs.VAR_LONG).build());

    private static final int LIES = 400;
    private static final int STEADY = 1200;
    private static final double LET_GO = 32;
    private static final EntityDimensions LYING = EntityDimensions.scalable(1.2F, 0.5F).withEyeHeight(0.25F);

    private Downed() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Pre event) -> tick(event.getEntity()));
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent event) -> {
            if (is(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityEvent.Size event) -> {
            if (event.getPose() == Pose.SLEEPING && event.getEntity() instanceof Person person
                    && (person.level().isClientSide() ? !person.isSleeping() : is(person))) {
                event.setNewSize(LYING);
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingChangeTargetEvent event) -> {
            if (event.getNewAboutToBeSetTarget() != null && is(event.getNewAboutToBeSetTarget())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Downed::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Downed::onDamage);
    }

    private static void onIncoming(LivingIncomingDamageEvent event) {
        if (is(event.getEntity()) && (event.getSource().getEntity() instanceof Mob mob && !(mob instanceof Blindling) || event.getSource().is(DamageTypes.IN_WALL))) {
            event.setCanceled(true);
        }
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity hurt = event.getEntity();
        DamageSource source = event.getSource();
        if (hurt.level().isClientSide() || event.getNewDamage() <= 0 || is(hurt) || Captivity.is(hurt) || !people(hurt) || hurt.isInWater() || hurt.isInLava()
                || source.getEntity() == null && !source.is(DamageTypeTags.IS_FALL)) {
            return;
        }
        boolean gentle = source.getEntity() instanceof LivingEntity attacker && people(attacker)
                && source.getDirectEntity() == attacker && Quarrel.gentle(attacker);
        float left = hurt.getHealth() - event.getNewDamage();
        if (left > hurt.getMaxHealth() * point(hurt, gentle) || !gentle && (left <= 0 || steady(hurt))) {
            return;
        }
        if (gentle) {
            event.setNewDamage(Math.clamp(hurt.getHealth() - 1, 0, event.getNewDamage()));
        }
        knock(hurt);
        if (hurt instanceof ServerPlayer player && source.getEntity() instanceof Person guard) {
            Justice.beaten(player, guard);
        }
    }

    static double point(LivingEntity one, boolean gentle) {
        return Skills.knockPoint(one) * (gentle ? 2 : 1);
    }

    private static boolean people(LivingEntity one) {
        return one instanceof Person || one instanceof Player;
    }

    private static boolean steady(LivingEntity one) {
        return one.hasData(UNTIL.get()) && one.level().getGameTime() < until(one) + STEADY;
    }

    private static void letGo(LivingEntity one) {
        for (Mob mob : one.level().getEntitiesOfClass(Mob.class, one.getBoundingBox().inflate(LET_GO), mob -> mob.getTarget() == one)) {
            mob.setTarget(null);
            if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    public static boolean is(LivingEntity one) {
        return one.hasData(UNTIL.get()) && one.level().getGameTime() < one.getData(UNTIL.get());
    }

    static long until(LivingEntity one) {
        return one.getData(UNTIL.get());
    }

    static void knock(LivingEntity one) {
        knock(one, LIES);
        letGo(one);
    }

    static void knock(LivingEntity one, int ticks) {
        one.setData(UNTIL.get(), one.level().getGameTime() + ticks);
        one.stopUsingItem();
        if (one instanceof Player) {
            root(one, HELD, true);
        }
    }

    static void root(LivingEntity one, Identifier why, boolean held) {
        hold(one, why, Attributes.MOVEMENT_SPEED, held);
        hold(one, why, Attributes.JUMP_STRENGTH, held);
    }

    static void rise(LivingEntity one) {
        if (is(one)) {
            one.setData(UNTIL.get(), one.level().getGameTime());
        }
    }

    public static void keepDown(LivingEntity one, int ticks) {
        one.setData(UNTIL.get(), Math.max(until(one), one.level().getGameTime() + ticks));
    }

    private static void hold(LivingEntity one, Identifier why, Holder<Attribute> what, boolean held) {
        AttributeInstance own = one.getAttribute(what);
        if (own != null) {
            own.removeModifier(why);
            if (held) {
                own.addTransientModifier(new AttributeModifier(why, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static void tick(Player player) {
        if (!player.hasData(UNTIL.get())) {
            return;
        }
        if (is(player)) {
            player.setForcedPose(Pose.SWIMMING);
        } else if (player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
            if (player instanceof ServerPlayer) {
                root(player, HELD, false);
            }
        }
    }
}
