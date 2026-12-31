package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.entity.Person;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.ThreatS2C;

public final class Threat {
    private static final double NOTICE_RANGE = 48;
    private static final double ATTACK_RANGE = 5;
    private static final int REMEMBERS = 300;
    private static final String ATTACKED_BY = "attacked_by/";
    private static final Map<Mob, Clash> CLASHES = ServerState.perServer(new WeakHashMap<>());
    private static final Map<UUID, String> LAST = ServerState.perServer(new HashMap<>());

    private record Clash(UUID player, long at) {}

    private Threat() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Threat::onTick);
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Post event) -> {
            if (event.getSource().getEntity() instanceof Mob mob) {
                attacks(mob, event.getEntity());
            } else if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() instanceof Mob mob) {
                clash(mob, player);
            }
        });
    }

    static void attacks(Mob mob, LivingEntity target) {
        if (target instanceof ServerPlayer player) {
            clash(mob, player);
            Identifier kind = mob instanceof Person person ? person.kind() : BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            Guide.action(player, kind.withPrefix(ATTACKED_BY));
        }
    }

    private static void clash(Mob mob, ServerPlayer player) {
        CLASHES.put(mob, new Clash(player.getUUID(), mob.level().getGameTime()));
    }

    private static boolean open(Mob mob, ServerPlayer player) {
        Clash clash = CLASHES.get(mob);
        return mob.typeHolder().is(CombatDamage.HUMANOID)
                || clash != null && clash.player().equals(player.getUUID()) && mob.level().getGameTime() - clash.at() < REMEMBERS;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) {
            return;
        }
        int foes = 0;
        Mob nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        boolean attacked = false;
        if (!player.isCreative() && !player.isSpectator()) {
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NOTICE_RANGE),
                    mob -> mob.isAlive() && mob.getTarget() == player && open(mob, player))) {
                foes++;
                double distance = mob.distanceTo(player);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = mob;
                }
                if (distance <= ATTACK_RANGE || MobSwing.attackingOther(player, null) || BeastLunge.attackingOther(player, null)) {
                    attacked = true;
                }
            }
        }
        int level = foes == 0 ? ThreatS2C.NONE : attacked ? ThreatS2C.ATTACKED : ThreatS2C.NOTICED;
        float bearing = 0;
        if (nearest != null) {
            Vec3 to = nearest.position().subtract(player.position());
            float yawTo = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            bearing = Mth.wrapDegrees(yawTo - player.getYRot());
        }
        String key = level + "/" + Math.min(foes, 9) + "/" + Math.round(bearing / 60);
        if (!key.equals(LAST.get(player.getUUID()))) {
            LAST.put(player.getUUID(), key);
            if (level != ThreatS2C.NONE) {
                Guide.did(player, "noticed");
            }
            PacketDistributor.sendToPlayer(player, new ThreatS2C(level, foes, bearing));
        }
    }
}
