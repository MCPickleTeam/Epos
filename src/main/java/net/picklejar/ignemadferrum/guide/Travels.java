package net.picklejar.ignemadferrum.guide;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.entity.Gesture;
import net.picklejar.ignemadferrum.entity.Person;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapData;
import net.picklejar.ignemadferrum.worldgen.TerrumbraMapRuntime;
import net.picklejar.ignemadferrum.worldgen.settlement.Settlements;

final class Travels {
    private static final TagKey<Biome> IGNORED = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide_ignored"));
    private static final Identifier FACTION_LAND = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "faction_land");
    private static final String SEEN = "seen/";
    private static final int SIGHT = 28;
    private static final double AHEAD = 0.5;
    private static Supplier<AttachmentType<List<String>>> visited;

    private Travels() {
    }

    static void register(DeferredRegister<AttachmentType<?>> types) {
        visited = types.register("visited_places", () -> AttachmentType.<List<String>>builder(() -> List.of())
                .serialize(Codec.STRING.listOf().fieldOf("places")).copyOnDeath().build());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0 && !player.isSpectator()) {
                check(player);
                land(player);
                look(player);
            }
        });
    }

    private static String place(ServerPlayer player) {
        if (IgnemAdFerrum.isTerrumbra(player.level().dimension())) {
            TerrumbraMapData.MapLocation location = TerrumbraMapRuntime.under(player);
            return location != null && location.hasBiomePack() && location.inBounds() ? "region:" + location.name() : null;
        }
        Holder<Biome> biome = player.level().getBiome(player.blockPosition());
        return biome.is(IGNORED) ? null : biome.unwrapKey().map(key -> "biome:" + key.identifier()).orElse(null);
    }

    private static void check(ServerPlayer player) {
        List<String> seen = player.getData(visited.get());
        if (seen.size() >= 2) {
            return;
        }
        String here = place(player);
        if (here == null || seen.contains(here)) {
            return;
        }
        List<String> now = new ArrayList<>(seen);
        now.add(here);
        player.setData(visited.get(), List.copyOf(now));
        if (now.size() >= 2) {
            Guide.did(player, "other_region");
        }
    }

    private static void land(ServerPlayer player) {
        if (IgnemAdFerrum.isTerrumbra(player.level().dimension()) && Hints.awaits(player, FACTION_LAND::equals)
                && Settlements.of(player.level()).holder(player.getBlockX(), player.getBlockZ()).isPresent()) {
            Guide.action(player, FACTION_LAND);
        }
    }

    private static void look(ServerPlayer player) {
        if (!Hints.awaits(player, action -> action.getPath().startsWith(SEEN))) {
            return;
        }
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SIGHT), LivingEntity::isAlive)) {
            Identifier kind = mob instanceof Person person ? person.kind() : BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            Identifier action = kind.withPrefix(SEEN);
            if (Hints.awaits(player, action::equals) && noticed(player, mob)) {
                Guide.action(player, action);
            }
        }
    }

    private static boolean noticed(ServerPlayer player, Mob mob) {
        return !mob.isInvisible() && !(mob instanceof Gesture.Performer performer && performer.lurking())
                && mob.getEyePosition().subtract(player.getEyePosition()).normalize().dot(player.getLookAngle()) > AHEAD
                && player.hasLineOfSight(mob);
    }
}
