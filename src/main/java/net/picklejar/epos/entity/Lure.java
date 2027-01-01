package net.picklejar.epos.entity;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.picklejar.epos.combat.CombatDamage;
import net.picklejar.epos.combat.Stamina;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.faction.Faction;
import org.jspecify.annotations.Nullable;

final class Lure {
    private static final double PACK = 24;
    private static final double COMPANY = 10;
    private static final double BLEEDS_OUT = 0.2;

    private static final Map<LivingEntity, Long> FOUGHT = ServerState.perServer(new WeakHashMap<>());

    private Lure() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) {
                return;
            }
            FOUGHT.put(victim, victim.level().getGameTime());
            FOUGHT.put(attacker, victim.level().getGameTime());
        });
    }

    static boolean tempts(LivingEntity who) {
        return Wounds.bleeding(who) > 0 || who.getHealth() < who.getMaxHealth() * ModConfigs.getGameplay().getBlindlingLureHealth() || fought(who);
    }

    private static boolean fought(LivingEntity who) {
        Long at = FOUGHT.get(who);
        return at != null && who.level().getGameTime() - at < ModConfigs.getGameplay().getBlindlingFightSeconds() * 20L;
    }

    static @Nullable LivingEntity find(PathfinderMob mob, Predicate<LivingEntity> eats) {
        double within = ModConfigs.getGameplay().getBlindlingLureBlocks();
        if (within <= 0) {
            return null;
        }
        List<LivingEntity> found = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(within, within / 2, within),
                other -> other != mob && other.isAlive() && eats.test(other) && tempts(other) && !other.isInWater() && mob.canAttack(other));
        return found.stream().min(Comparator.comparingDouble(other -> strength(other) * (8 + mob.distanceTo(other)))).orElse(null);
    }

    static boolean wins(PathfinderMob mob, LivingEntity prey) {
        return odds(mob, prey) >= ModConfigs.getGameplay().getBlindlingCourage();
    }

    static boolean loses(PathfinderMob mob, LivingEntity prey) {
        return odds(mob, prey) < ModConfigs.getGameplay().getBlindlingCourage() / 2;
    }

    static double odds(PathfinderMob mob, LivingEntity prey) {
        double health = 0;
        double blows = 0;
        for (Mob mate : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(PACK),
                mate -> mate.isAlive() && together(mob, mate))) {
            health += mate.getHealth();
            blows += mate.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }
        double theirHealth = health(prey);
        double theirBlows = blows(prey);
        for (LivingEntity friend : prey.level().getEntitiesOfClass(LivingEntity.class, prey.getBoundingBox().inflate(COMPANY),
                friend -> friend != prey && friend.isAlive() && !together(mob, friend) && (friend instanceof Person || friend instanceof Player player && !player.isCreative() && !player.isSpectator()))) {
            theirHealth += health(friend);
            theirBlows += blows(friend);
        }
        return health * blows / Math.max(1, theirHealth * theirBlows);
    }

    private static boolean together(PathfinderMob mob, LivingEntity other) {
        return mob.getType() == other.getType() && (!(mob instanceof Person one) || !(other instanceof Person two)
                || one == two || one.outlaw() && two.outlaw() || one.relation(two) == Faction.Relation.ALLY);
    }

    private static double strength(LivingEntity who) {
        return Math.max(1, health(who) * blows(who));
    }

    private static double health(LivingEntity who) {
        return who.getHealth() * Math.max(0.2, 1 - BLEEDS_OUT * Wounds.bleeding(who)) / (1 - CombatDamage.plainProtection(who));
    }

    private static double blows(LivingEntity who) {
        double damage = who.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? who.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.5;
        return damage * Stamina.attackMultiplier(who) * Wounds.attackMultiplier(who);
    }
}
