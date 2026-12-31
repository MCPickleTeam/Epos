package net.picklejar.ignemadferrum.combat;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.equipment.Soiling;
import net.picklejar.ignemadferrum.settings.Features;

public record Exposure(Felt felt, float strength) {
    public enum Felt {
        FINE(0, 0, 0),
        COLD(0.2, 0.05, 0.1),
        SEVERE_COLD(0.4, 0.1, 0.2),
        HEAT(0.3, 0.05, 0.1);

        private final double breath;
        private final double pace;
        private final double work;

        Felt(double breath, double pace, double work) {
            this.breath = breath;
            this.pace = pace;
            this.work = work;
        }
    }

    public record Fireside(double nearest, double rest) {
        public boolean dries() {
            return nearest >= 0.5;
        }
    }

    public static final TagKey<Block> WARMS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "warms"));
    private static final Exposure NONE = new Exposure(Felt.FINE, 0);
    private static final Identifier SLOWED = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "exposure");
    private static final int EVERY = 20;
    private static final int REACH = 6;
    private static final double BARE_REACH = 2.0;
    private static final double REACH_PER_LIGHT = 1.0 / 3.0;
    private static final double FADES_OVER = 2.0;
    private static final float COSY = 0.9F;
    private static final double BLAZE = 0.05;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Exposure>> STATE = ATTACHMENTS.register("exposure",
            () -> AttachmentType.builder(() -> NONE).sync((holder, to) -> holder == to, StreamCodec.composite(
                    ByteBufCodecs.idMapper(id -> Felt.values()[id], Felt::ordinal), Exposure::felt,
                    ByteBufCodecs.FLOAT, Exposure::strength, Exposure::new)).build());

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(Exposure::onTick);
    }

    public static Felt felt(Player player) {
        return player.getData(STATE.get()).felt();
    }

    public static double breath(Player player) {
        Exposure exposure = player.getData(STATE.get());
        return player.isCreative() ? 1 : Math.max(0, 1 - exposure.felt().breath * exposure.strength());
    }

    public static double work(Player player) {
        Exposure exposure = player.getData(STATE.get());
        return player.isCreative() ? 1 : 1 + exposure.felt().work * exposure.strength();
    }

    public static Fireside fireside(Level level, Player player) {
        Vec3 body = player.position().add(0, player.getBbHeight() / 2, 0);
        BlockPos pos = player.blockPosition();
        double nearest = 0;
        double sum = 0;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, -3, -REACH), pos.offset(REACH, 4, REACH))) {
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            int light = state.getLightEmission(level, at);
            if (light == 0 || !state.is(WARMS)) {
                continue;
            }
            double reach = BARE_REACH + light * REACH_PER_LIGHT;
            double warmth = Math.clamp((reach - Math.sqrt(at.distToCenterSqr(body))) / FADES_OVER, 0.0, 1.0);
            nearest = Math.max(nearest, warmth);
            sum += warmth;
        }
        return new Fireside(nearest, sum - nearest);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0) {
            return;
        }
        boolean feels = Features.on(Features.Feature.WOUNDS) && !player.isSpectator();
        Exposure now = feels ? new Exposure(feel(player), (float) ModConfigs.getGameplay().getExposureStrength()) : NONE;
        if (!now.equals(player.getData(STATE.get()))) {
            player.setData(STATE.get(), now);
        }
        Wounds.setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SLOWED,
                player.isCreative() ? 0 : -now.felt().pace * now.strength());
    }

    private static Felt feel(ServerPlayer player) {
        EquipmentItem.Stats worn = Wounds.wornStats(player);
        float temperature = player.level().getBiome(player.blockPosition()).value().getBaseTemperature();
        if (player.level().isDarkOutside()) {
            temperature -= 0.2F;
        }
        if (player.isInWaterOrRain() || Soiling.wetness(player) >= 0.5) {
            temperature -= 0.2F;
        }
        Fireside fire = fireside(player.level(), player);
        if (temperature < COSY) {
            temperature += (float) ((COSY - temperature) * fire.nearest());
        }
        temperature += (float) (fire.rest() * BLAZE);
        double needed = temperature < 0.0F ? 5 : temperature < 0.3F ? 3 : temperature < 0.6F ? 1 : 0;
        if (worn.warmth() < needed) {
            return worn.warmth() + 2 < needed ? Felt.SEVERE_COLD : Felt.COLD;
        }
        return temperature > 1.2F && (worn.warmth() > 3 || worn.weight() > 15) ? Felt.HEAT : Felt.FINE;
    }
}
