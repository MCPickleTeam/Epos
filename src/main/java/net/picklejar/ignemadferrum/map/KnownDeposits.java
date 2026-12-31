package net.picklejar.ignemadferrum.map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.common.worldgen.DepositShape;
import net.picklejar.ignemadferrum.network.DepositsS2C;
import net.picklejar.ignemadferrum.worldgen.ore.DepositFeature;
import net.picklejar.ignemadferrum.worldgen.ore.OreVariants;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

public final class KnownDeposits {
    private static final TagKey<PlacedFeature> DEPOSITS = TagKey.create(Registries.PLACED_FEATURE, id("deposits"));
    private static final TagKey<PlacedFeature> VANILLA_DEPOSITS = TagKey.create(Registries.PLACED_FEATURE, id("vanilla_deposits"));
    private static final Identifier SIGN = id("deposit");
    private static final int BATCH = 256;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<KnownSettlements.Known>> KNOWN = ATTACHMENT_TYPES.register("known_deposits",
            () -> AttachmentType.builder(KnownSettlements.Known::new).serialize(KnownSettlements.Known.CODEC).copyOnDeath().build());

    public record Deposit(Identifier id, DepositFeature.Site site) {
        public Component title() {
            return Component.translatable(site.great() ? "map.epos.deposit.great" : "map.epos.deposit.small", Component.translatable(
                    "deposit." + id.getNamespace() + "." + id.getPath().substring(id.getPath().lastIndexOf('/') + 1)));
        }

        private KnownSettlements.Place place() {
            return new KnownSettlements.Place(id, site.shape().x(), site.shape().z(), Optional.of(title()), SIGN,
                    site.great() ? KnownSettlements.Place.GREAT : KnownSettlements.Place.SMALL);
        }

        private KnownSettlements.Road edge() {
            return new KnownSettlements.Road(site.shape().outline(), false, false);
        }
    }

    private KnownDeposits() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                KnownSettlements.Known known = player.getData(KNOWN.get());
                PacketDistributor.sendToPlayer(player, new DepositsS2C(false, true, List.copyOf(known.places), List.copyOf(known.roads)));
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BreakBlockEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayer player && IgnemAdFerrum.isTerrumbra(player.level().dimension())
                    && ModConfigs.getOres().deposits()) {
                mined(player, event.getPos(), event.getState().getBlock());
            }
        });
    }

    public static Map<Identifier, DepositFeature.Config> kinds(ServerLevel level) {
        Registry<PlacedFeature> features = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        List<TagKey<PlacedFeature>> tags = IgnemAdFerrum.isTerrumbra(level.dimension()) ? List.of(DEPOSITS) : List.of(DEPOSITS, VANILLA_DEPOSITS);
        return tags.stream().flatMap(tag -> StreamSupport.stream(features.getTagOrEmpty(tag).spliterator(), false))
                .filter(deposit -> deposit.value().feature().value().config() instanceof DepositFeature.Config)
                .collect(Collectors.toMap(KnownDeposits::id,
                        deposit -> (DepositFeature.Config) deposit.value().feature().value().config(), (one, same) -> one));
    }

    public static List<Deposit> near(ServerLevel level, Map<Identifier, DepositFeature.Config> kinds, int x, int z, int reach) {
        return kinds.entrySet().stream().flatMap(kind -> DepositFeature.near(level, kind.getValue(), x, z, reach).stream()
                .map(site -> new Deposit(kind.getKey(), site))).toList();
    }

    private static void mined(ServerPlayer player, BlockPos pos, Block block) {
        kinds(player.level()).forEach((id, config) -> {
            if (!OreVariants.is(block, config.ore())) {
                return;
            }
            for (DepositFeature.Site site : DepositFeature.near(player.level(), config, pos.getX(), pos.getZ(), config.farthest())) {
                DepositShape.Grain grain = site.shape().grain(config.density(), config.richShare(), pos.getX(), pos.getY(), pos.getZ());
                if (grain == DepositShape.Grain.POOR || grain == DepositShape.Grain.RICH && !OreVariants.poor(block)) {
                    learn(player, new Deposit(id, site));
                }
            }
        });
    }

    private static void learn(ServerPlayer player, Deposit deposit) {
        KnownSettlements.Known known = player.getData(KNOWN.get());
        KnownSettlements.Place place = deposit.place();
        known.places.removeIf(old -> old.same(place) && !old.equals(place));
        if (known.places.add(place)) {
            known.roads.add(deposit.edge());
            player.setData(KNOWN.get(), known);
            PacketDistributor.sendToPlayer(player, new DepositsS2C(false, false, List.of(place), List.of(deposit.edge())));
        }
    }

    public static void reveal(ServerPlayer player, List<Deposit> deposits) {
        for (int from = 0; from < deposits.size(); from += BATCH) {
            List<Deposit> part = deposits.subList(from, Math.min(deposits.size(), from + BATCH));
            PacketDistributor.sendToPlayer(player, new DepositsS2C(true, false, part.stream().map(Deposit::place).toList(),
                    part.stream().map(Deposit::edge).toList()));
        }
    }

    public static void conceal(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DepositsS2C(true, true, List.of(), List.of()));
    }

    private static Identifier id(Holder<PlacedFeature> deposit) {
        return deposit.unwrapKey().map(ResourceKey::identifier).orElseThrow();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, path);
    }
}
