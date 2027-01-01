package net.picklejar.epos.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.furniture.FettersBlock;
import org.jspecify.annotations.Nullable;

public final class Captivity {
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(Epos.MODID, "captive");
    private static final double REACH = 2.5;
    private static final int KEEPS_PERSON = 12000;
    private static final int KEEPS_PLAYER = 1200;
    private static final int JEERS_EVERY = 160;
    private static final double JEERS_WITHIN = 12;
    private static final float PITIES = 10;

    public record Bonds(FettersBlock.Kind kind, BlockPos at, long since, long until, boolean law) {
        private static final Codec<FettersBlock.Kind> KIND = Codec.STRING.xmap(name -> FettersBlock.Kind.valueOf(name.toUpperCase(java.util.Locale.ROOT)), FettersBlock.Kind::id);
        private static final Codec<Bonds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                KIND.fieldOf("kind").forGetter(Bonds::kind),
                BlockPos.CODEC.fieldOf("at").forGetter(Bonds::at),
                Codec.LONG.fieldOf("since").forGetter(Bonds::since),
                Codec.LONG.fieldOf("until").forGetter(Bonds::until),
                Codec.BOOL.fieldOf("law").forGetter(Bonds::law)
        ).apply(instance, Bonds::new));
        private static final StreamCodec<ByteBuf, Bonds> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> FettersBlock.Kind.values()[index], FettersBlock.Kind::ordinal), Bonds::kind,
                BlockPos.STREAM_CODEC, Bonds::at,
                ByteBufCodecs.VAR_LONG, Bonds::since,
                ByteBufCodecs.VAR_LONG, Bonds::until,
                ByteBufCodecs.BOOL, Bonds::law,
                Bonds::new);
    }

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Epos.MODID);
    private static final Supplier<AttachmentType<Optional<Bonds>>> BONDS = ATTACHMENTS.register("captive",
            () -> AttachmentType.<Optional<Bonds>>builder(() -> Optional.empty())
                    .serialize(Bonds.CODEC.optionalFieldOf("bonds"))
                    .sync(ByteBufCodecs.optional(Bonds.STREAM_CODEC)).build());

    private static final Supplier<AttachmentType<Boolean>> LED = ATTACHMENTS.register("led",
            () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());

    private Captivity() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                tick(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Captivity::onRope);
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent event) -> {
            if (bound(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock event) -> {
            if (bound(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (bound(event.getEntity())) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (bound(event.getEntity()) && !event.getItemStack().has(net.minecraft.core.component.DataComponents.FOOD)) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        Justice.register();
        Reports.register();
    }

    public static @Nullable Bonds of(LivingEntity one) {
        return one.hasData(BONDS.get()) ? one.getData(BONDS.get()).orElse(null) : null;
    }

    public static boolean is(LivingEntity one) {
        return of(one) != null;
    }

    public static boolean bound(LivingEntity one) {
        return is(one) || one.hasData(LED.get()) && one.getData(LED.get());
    }

    static void led(ServerPlayer player, boolean led) {
        player.setData(LED.get(), led);
        net.picklejar.epos.timing.breaking.BlockBreaking.forget(player);
    }

    public static boolean awaitsDeath(LivingEntity one) {
        return of(one) instanceof Bonds bonds && bonds.kind == FettersBlock.Kind.HEADSMAN_BLOCK;
    }

    public static boolean helpless(Person person) {
        return person.isLeashed() || is(person);
    }

    private static void onRope(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (bound(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (!(event.getTarget() instanceof Person person) || !person.isAlive()) {
            return;
        }
        boolean unties = person.getLeashHolder() == player;
        if (!unties && !(Downed.is(person) && !person.isLeashed() && player.getItemInHand(event.getHand()).is(Items.LEAD))) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(player instanceof ServerPlayer keeper) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (unties) {
            person.dropLeash();
        } else {
            person.calmDown();
            person.setLeashedTo(player, true);
            player.getMainHandItem().consume(1, player);
            player.level().playSound(null, person.blockPosition(), SoundEvents.LEAD_TIED, SoundSource.NEUTRAL, 1.0F, 1.0F);
            Reports.strange(keeper, person);
        }
    }

    public static void use(ServerPlayer keeper, BlockPos pos, BlockState state) {
        LivingEntity held = at(keeper, pos);
        if (held != null) {
            Bonds bonds = of(held);
            free(held);
            if (bonds != null && bonds.law && held != keeper) {
                Reports.broken(keeper);
            }
            return;
        }
        LivingEntity victim = keeper.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(REACH), one -> one != keeper && one.isAlive() && !is(one)
                        && (one instanceof Person person && person.getLeashHolder() == keeper || (one instanceof Person || one instanceof Player) && Downed.is(one)))
                .stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(Vec3.atCenterOf(pos)))).orElse(null);
        if (victim == null) {
            keeper.sendOverlayMessage(Component.translatable("captivity.epos.nobody"));
            return;
        }
        if (victim instanceof Person person) {
            person.dropLeash();
            Reports.strange(keeper, person);
        }
        hold(victim, pos, state, victim instanceof Player ? KEEPS_PLAYER : KEEPS_PERSON, false);
    }

    private static @Nullable LivingEntity at(ServerPlayer keeper, BlockPos pos) {
        return keeper.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(2), one -> of(one) instanceof Bonds bonds && bonds.at.equals(pos))
                .stream().findFirst().orElse(null);
    }

    static boolean taken(ServerPlayer player, BlockPos pos) {
        return at(player, pos) != null;
    }

    static void hold(LivingEntity one, BlockPos pos, BlockState state, int ticks, boolean law) {
        if (!(state.getBlock() instanceof FettersBlock fetters)) {
            return;
        }
        Downed.rise(one);
        one.stopRiding();
        one.stopUsingItem();
        long now = one.level().getGameTime();
        one.setData(BONDS.get(), Optional.of(new Bonds(fetters.kind(), pos.immutable(), now, now + ticks, law)));
        if (one instanceof ServerPlayer player) {
            CombatMode.set(player, false);
            net.picklejar.epos.timing.breaking.BlockBreaking.forget(player);
            Downed.root(player, HELD, true);
        } else if (one instanceof Person person) {
            person.calmDown();
        }
        place(one, fetters.spot(state, pos), state.getValue(FettersBlock.FACING).toYRot());
        one.level().playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.8F);
    }

    private static void place(LivingEntity one, Vec3 spot, float yaw) {
        one.setDeltaMovement(Vec3.ZERO);
        if (one instanceof ServerPlayer player) {
            player.connection.teleport(spot.x, spot.y, spot.z, yaw, 0);
        } else {
            one.snapTo(spot.x, spot.y, spot.z, yaw, 0);
        }
    }

    public static void free(LivingEntity one) {
        if (of(one) == null) {
            return;
        }
        one.setData(BONDS.get(), Optional.empty());
        if (one instanceof ServerPlayer player) {
            Downed.root(player, HELD, false);
        }
        one.level().playSound(null, one.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.9F);
    }

    public static @Nullable ServerPlayer shown(Person person, double within) {
        ServerPlayer one = person.level() instanceof ServerLevel level ? level.players().stream()
                .filter(player -> of(player) instanceof Bonds bonds && bonds.kind != FettersBlock.Kind.SHACKLES && player.closerThan(person, within))
                .min(Comparator.comparingDouble(person::distanceToSqr)).orElse(null) : null;
        return one;
    }

    static void tick(LivingEntity one) {
        Bonds bonds = of(one);
        if (bonds == null) {
            return;
        }
        BlockState state = one.level().getBlockState(bonds.at);
        long now = one.level().getGameTime();
        if (!one.isAlive() || !(state.getBlock() instanceof FettersBlock fetters) || one.isSpectator()) {
            free(one);
            return;
        }
        if (now >= bonds.until) {
            free(one);
            if (bonds.law && one instanceof ServerPlayer player) {
                Justice.served(player);
            }
            return;
        }
        Vec3 spot = fetters.spot(state, bonds.at);
        float yaw = state.getValue(FettersBlock.FACING).toYRot();
        if (one instanceof ServerPlayer player) {
            if (one.position().distanceToSqr(spot) > 0.04) {
                place(player, spot, player.getYRot());
            }
        } else {
            one.setDeltaMovement(Vec3.ZERO);
            one.setPos(spot);
            one.setYRot(yaw);
            one.setYBodyRot(yaw);
            one.setYHeadRot(yaw);
        }
        if (bonds.law && one instanceof ServerPlayer player) {
            Justice.serves(player, bonds);
        }
        if (bonds.kind == FettersBlock.Kind.PILLORY && (now - bonds.since) % JEERS_EVERY == JEERS_EVERY / 2) {
            jeer(one);
        }
    }

    private static void jeer(LivingEntity one) {
        one.level().getEntitiesOfClass(Person.class, one.getBoundingBox().inflate(JEERS_WITHIN), other -> other != one && other.isAlive() && !other.isSleeping()
                        && !helpless(other) && !Downed.is(other) && other.faction() != null && other.getTarget() == null && other.voice() != null && other.hasLineOfSight(one))
                .stream().min(Comparator.comparingDouble(one::distanceToSqr)).ifPresent(other -> {
                    other.getLookControl().setLookAt(one);
                    other.voice().bark(one instanceof Player player && other.attitude(player) >= PITIES ? "pity" : "jeer");
                });
    }
}
