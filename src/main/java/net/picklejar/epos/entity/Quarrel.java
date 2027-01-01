package net.picklejar.epos.entity;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.faction.Villages;

public final class Quarrel {
    private static final int LASTS = 300;
    private static final float TOUCHED = -2;
    private static final float BEATEN = -20;
    private static final float SAW_BEATEN = -6;
    private static final float CUT = -45;
    private static final float SAW_CUT = -15;
    private static final float SAW_KILLED = -40;
    private static final double SEEN_WITHIN = 20;
    private static final int BEATING_FINE = 10;
    private static final int WEAPON_FINE = 30;
    private static final int MURDER_FINE = 80;
    private static final float ROBBED = -30;
    private static final float SAW_ROBBED = -12;
    private static final int ROBBERY_FINE = 20;
    private static final float PUNCH = 1.5F;

    final UUID foe;
    private final boolean begun;
    private final boolean bold;
    private long last;
    private int blows;
    private boolean beaten;
    private boolean deadly;

    private Quarrel(Person person, ServerPlayer foe, boolean begun) {
        this.foe = foe.getUUID();
        this.begun = begun;
        this.bold = begun || person.fights() || person.getRandom().nextFloat() < person.character().brawls();
        this.last = person.level().getGameTime();
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Quarrel::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Quarrel::onDamage);
    }

    public static boolean gentle(LivingEntity fighter) {
        ItemStack held = fighter.getMainHandItem();
        return held.isEmpty() || held.is(Items.STICK) || CombatData.weapon(held).isTraining()
                || held.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(Attributes.ATTACK_DAMAGE, 0, EquipmentSlot.MAINHAND) <= 0;
    }

    private static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && (Downed.is(attacker) || Downed.is(event.getEntity()) && event.getSource().getDirectEntity() == attacker && (attacker instanceof Person || attacker instanceof Player) && gentle(attacker))) {
            event.setCanceled(true);
        }
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity hurt = event.getEntity();
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || event.getSource().getDirectEntity() != attacker || !gentle(attacker)) {
            return;
        }
        boolean brawl = hurt instanceof Person && attacker instanceof ServerPlayer
                || hurt instanceof ServerPlayer player && attacker instanceof Person person && person.brawls(player);
        if (!brawl) {
            return;
        }
        if (event.getNewDamage() > 0) {
            event.setNewDamage(Math.max(PUNCH, event.getNewDamage()));
        }
        if (attacker instanceof Person person && person.quarrel() != null) {
            person.quarrel().last = person.level().getGameTime();
        }
        if (hurt.getHealth() - event.getNewDamage() > hurt.getMaxHealth() * Downed.point(hurt, true)) {
            return;
        }
        event.setNewDamage(Math.clamp(hurt.getHealth() - 1, 0, event.getNewDamage()));
        Person person = hurt instanceof Person one ? one : (Person) attacker;
        ServerPlayer player = hurt instanceof ServerPlayer one ? one : (ServerPlayer) attacker;
        if (hurt == person) {
            hurt(person, player);
        }
        person.calmDown();
        Downed.knock(hurt);
        if (hurt instanceof ServerPlayer beaten && event.getSource().getEntity() instanceof Person guard) {
            Justice.beaten(beaten, guard);
        }
        if (hurt == player && person.voice() != null) {
            person.voice().bark("won");
        }
    }

    static Quarrel pick(Person person, ServerPlayer player) {
        return new Quarrel(person, player, true);
    }

    boolean bold() {
        return bold;
    }

    boolean deadly() {
        return deadly;
    }

    boolean serious() {
        return begun || beaten;
    }

    boolean over(ServerLevel level) {
        return level.getGameTime() - last > LASTS || !(level.getPlayerByUUID(foe) instanceof ServerPlayer player) || !player.isAlive() || Downed.is(player);
    }

    public static void hurt(Person person, ServerPlayer player) {
        Quarrel quarrel = person.quarrel();
        if (quarrel == null || !quarrel.foe.equals(player.getUUID())) {
            quarrel = new Quarrel(person, player, false);
            person.quarrel(quarrel);
        }
        quarrel.last = person.level().getGameTime();
        quarrel.blows++;
        boolean weapon = !gentle(player);
        if (!weapon && quarrel.blows == 1 && !quarrel.begun) {
            person.think(player, TOUCHED);
            person.getLookControl().setLookAt(player);
            return;
        }
        if (!quarrel.beaten) {
            quarrel.beaten = true;
            if (!quarrel.begun) {
                person.think(player, BEATEN);
                seen(person, player, SAW_BEATEN, BEATING_FINE);
            }
        }
        if (weapon && !quarrel.deadly) {
            quarrel.deadly = true;
            person.think(player, CUT - BEATEN);
            seen(person, player, SAW_CUT - SAW_BEATEN, WEAPON_FINE);
        }
        if (person.brawls(player) || person.fights()) {
            person.setTarget(player);
        } else {
            person.setTarget(null);
        }
    }

    public static void killed(Person person, ServerPlayer player) {
        seen(person, player, SAW_KILLED, MURDER_FINE);
    }

    static void robbed(Person person, ServerPlayer player) {
        person.think(player, ROBBED);
        seen(person, player, SAW_ROBBED, ROBBERY_FINE);
    }

    private static void seen(Person person, ServerPlayer player, float opinion, int fine) {
        ServerLevel level = player.level();
        var witnesses = level.getEntitiesOfClass(Person.class, person.getBoundingBox().inflate(SEEN_WITHIN), other -> other != person && other.isAlive()
                && person.faction() != null && person.faction().equals(other.faction()) && other.hasLineOfSight(player));
        witnesses.forEach(other -> other.think(player, opinion));
        if (!witnesses.isEmpty() || person.isAlive()) {
            Villages villages = Villages.of(level);
            villages.fine(person.village(), player, Math.max(fine, villages.fine(person.village(), player)));
        }
        witnesses.stream().filter(other -> other.voice() != null && other.getTarget() == null).findFirst().ifPresent(other -> {
            other.getLookControl().setLookAt(player);
            other.voice().bark("witness");
        });
    }
}
