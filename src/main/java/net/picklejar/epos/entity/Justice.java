package net.picklejar.epos.entity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.combat.AttackDirection;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.combat.Swing;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.trade.Coin;
import net.picklejar.epos.trade.Shop;
import net.picklejar.epos.faction.Villages;
import net.picklejar.epos.furniture.FettersBlock;
import net.picklejar.epos.network.SwingS2C;
import net.picklejar.epos.talk.Talks;
import org.jspecify.annotations.Nullable;

public final class Justice {
    private static final DeferredRegister<PoiType> PLACES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, Epos.MODID);
    private static final DeferredHolder<PoiType, PoiType> PLACE = PLACES.register("punishment", () -> new PoiType(
            Stream.of(FettersBlock.Kind.values()).flatMap(kind -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getValue(Identifier.fromNamespaceAndPath(Epos.MODID, kind.id())).getStateDefinition().getPossibleStates().stream())
                    .collect(Collectors.toSet()), 0, 1));
    private static final ResourceKey<DamageType> EXECUTED = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "executed"));

    private static final int NEAR = 128;
    private static final int SEIZED_AFTER = 50;
    private static final int STRIKES = 24;
    private static final int TIME_FLIES = 9;
    private static final double VILLAGE = 48;
    private static final float ATONED = 5;
    private static final float UNPAID = -5;

    private static final Identifier LED = Identifier.fromNamespaceAndPath(Epos.MODID, "led");
    private static final int GIVES_UP = 3600;
    private static final int ROPE_EVERY = 20;
    private static final int PAUSE = 30;
    private static final int SETTLES = 200;
    private static final int LINGERS = 100;
    private static final double SLIPS = 14;
    private static final double WAITS_FOR = 5;
    private static final double ROPE = 2.5;
    private static final double AT_HAND = 5;
    private static final double WALKS = 0.16;
    private static final double DRAGS = 0.26;

    private record Seizure(Person guard, long at) {
    }

    private static final Map<UUID, Seizure> SEIZED = ServerState.perServer(new HashMap<>());

    private static final Map<Person, Escort> ESCORTS = ServerState.perServer(new HashMap<>());

    private Justice() {
    }

    public static void places(IEventBus modEventBus) {
        PLACES.register(modEventBus);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> List.copyOf(ESCORTS.values()).forEach(Escort::tick));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && SEIZED.get(player.getUUID()) instanceof Seizure seizure
                    && player.level().getGameTime() >= seizure.at) {
                SEIZED.remove(player.getUUID());
                int fine = Villages.of(player.level()).fine(seizure.guard.village(), player);
                if (player.isAlive() && fine > 0) {
                    FettersBlock.Kind due = Sentence.due(fine);
                    for (FettersBlock.Kind kind : due == FettersBlock.Kind.PILLORY ? FettersBlock.Kind.values() : new FettersBlock.Kind[] {due, FettersBlock.Kind.SHACKLES, FettersBlock.Kind.PILLORY}) {
                        if ((kind != FettersBlock.Kind.HEADSMAN_BLOCK || due == kind) && sentence(player, seizure.guard, kind)) {
                            return;
                        }
                    }
                    seize(player, seizure.guard, fine);
                }
            }
        });
    }

    static final class Sentence {
        private static final int SMALL = 20;
        private static final int MURDER = 80;

        private Sentence() {
        }

        static FettersBlock.Kind due(int fine) {
            return fine <= SMALL ? FettersBlock.Kind.PILLORY : fine < MURDER ? FettersBlock.Kind.SHACKLES : FettersBlock.Kind.HEADSMAN_BLOCK;
        }

        static int lasts(FettersBlock.Kind kind) {
            return switch (kind) {
                case PILLORY -> 1200;
                case SHACKLES -> 2400;
                case HEADSMAN_BLOCK -> 600;
            };
        }
    }

    static void beaten(ServerPlayer player, Person guard) {
        if (guard.village() != null && Talks.lawful(guard) && Villages.of(player.level()).fine(guard.village(), player) > 0) {
            SEIZED.put(player.getUUID(), new Seizure(guard, player.level().getGameTime() + SEIZED_AFTER));
        }
    }

    private static void seize(ServerPlayer player, Person guard, int fine) {
        int money = Math.min(fine, Shop.money(player, guard));
        if (money > 0) {
            Coin.take(player, Coin.worth(Factions.of(player.registryAccess()), guard.faction()), money, guard.faction());
        }
        Theft.returned(player, guard.village());
        Villages.of(player.level()).fine(guard.village(), player, 0);
        if (money < fine) {
            guard.think(player, UNPAID);
        }
        guard.voice().bark("seizes");
    }

    private static @Nullable BlockPos place(ServerPlayer player, Person guard, FettersBlock.Kind kind) {
        ServerLevel level = player.level();
        return level.getPoiManager().findClosest(type -> type.is(PLACE.getId()), pos -> level.getBlockState(pos).getBlock() instanceof FettersBlock fetters && fetters.kind() == kind
                && !Captivity.taken(player, pos), guard.hasHome() ? guard.getHomePosition() : guard.blockPosition(), NEAR, PoiManager.Occupancy.ANY).orElse(null);
    }

    public static boolean possible(ServerPlayer player, Person guard) {
        int fine = Villages.of(player.level()).fine(guard.village(), player);
        return fine > 0 && place(player, guard, Sentence.due(fine)) != null;
    }

    public static boolean sentence(ServerPlayer player, Person guard) {
        return sentence(player, guard, Sentence.due(Villages.of(player.level()).fine(guard.village(), player)));
    }

    private static boolean sentence(ServerPlayer player, Person guard, FettersBlock.Kind kind) {
        BlockPos pos = place(player, guard, kind);
        if (pos == null || Captivity.bound(player) || ESCORTS.containsKey(guard)) {
            return false;
        }
        player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(VILLAGE), one -> one.getTarget() == player && guard.village().equals(one.village()))
                .forEach(Person::calmDown);
        Downed.rise(player);
        player.stopRiding();
        CombatMode.set(player, false);
        Captivity.led(player, true);
        tread(player, true);
        ESCORTS.put(guard, new Escort(guard, player, pos, kind));
        guard.voice().bark("follow");
        return true;
    }

    private static void tread(ServerPlayer player, boolean led) {
        AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        step.removeModifier(LED);
        speed.removeModifier(LED);
        if (led) {
            step.addTransientModifier(new AttributeModifier(LED, 0.5, AttributeModifier.Operation.ADD_VALUE));
            speed.addTransientModifier(new AttributeModifier(LED, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static @Nullable Escort escort(Person guard) {
        return ESCORTS.get(guard);
    }

    public static final class Escort {
        private final Person guard;
        private final ServerPlayer player;
        private final BlockPos pos;
        private final FettersBlock.Kind kind;
        private final Deque<Vec3> trail = new ArrayDeque<>();
        private int ticks;
        private int close;
        private int strikes = -1;
        private boolean held;

        private Escort(Person guard, ServerPlayer player, BlockPos pos, FettersBlock.Kind kind) {
            this.guard = guard;
            this.player = player;
            this.pos = pos;
            this.kind = kind;
        }

        public void tick() {
            ticks++;
            BlockState state = guard.level().getBlockState(pos);
            if (!guard.isAlive() || guard.isRemoved() || Downed.is(guard) || Captivity.helpless(guard) || !player.isAlive() || player.hasDisconnected()
                    || player.level() != guard.level() || ticks > GIVES_UP) {
                end();
            } else if (!(state.getBlock() instanceof FettersBlock fetters)) {
                boolean owes = !held;
                end();
                if (owes) {
                    seize(player, guard, Villages.of(player.level()).fine(guard.village(), player));
                }
            } else if (held) {
                beheads(state);
            } else if (player.distanceTo(guard) > SLIPS) {
                end();
                guard.voice().bark("resist");
                Surrender.defied(guard, player);
            } else {
                leads(state, fetters);
            }
        }

        private void leads(BlockState state, FettersBlock fetters) {
            if (ticks % ROPE_EVERY == 1) {
                rope(player);
            }
            Direction front = state.getValue(FettersBlock.FACING);
            Vec3 spot = fetters.spot(state, pos);
            if (guard.position().distanceTo(spot) < AT_HAND && player.position().distanceTo(spot) < AT_HAND && (inSight(spot) || guard.getNavigation().isDone() && ++close > LINGERS)) {
                locks(state);
                return;
            }
            Vec3 stand = spot.add(Vec3.atLowerCornerOf(front.getUnitVec3i()).scale(kind == FettersBlock.Kind.SHACKLES ? 1.3 : -1.0))
                    .add(Vec3.atLowerCornerOf(front.getClockWise().getUnitVec3i()).scale(1.1));
            if (trail.isEmpty() || trail.getLast().distanceTo(guard.position()) > 0.8) {
                trail.addLast(guard.position());
            }
            double apart = player.distanceTo(guard);
            if (apart > WAITS_FOR) {
                guard.getNavigation().stop();
            } else if (ticks % 10 == 0 || guard.getNavigation().isDone()) {
                guard.getNavigation().moveTo(stand.x, stand.y, stand.z, 0.9);
            }
            if (apart > ROPE) {
                pull(crumb(), apart > WAITS_FOR ? DRAGS : WALKS);
            } else {
                crumb();
            }
        }

        private boolean inSight(Vec3 spot) {
            return player.level().clip(new ClipContext(player.getEyePosition(), spot.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS
                    || player.level().clip(new ClipContext(guard.getEyePosition(), spot.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guard)).getType() == HitResult.Type.MISS;
        }

        private Vec3 crumb() {
            while (trail.size() > 1 && trail.getFirst().subtract(player.position()).horizontalDistance() < 0.9) {
                trail.removeFirst();
            }
            return trail.isEmpty() ? guard.position() : trail.getFirst();
        }

        private void pull(Vec3 to, double speed) {
            Vec3 way = to.subtract(player.position()).multiply(1, 0, 1);
            if (way.lengthSqr() < 0.01) {
                return;
            }
            Vec3 step = way.normalize().scale(Math.min(speed, way.length()));
            player.setDeltaMovement(step.x, player.onGround() ? 0 : -0.3, step.z);
            player.hurtMarked = true;
        }

        private void locks(BlockState state) {
            Theft.returned(player, guard.village());
            Villages.of(player.level()).fine(guard.village(), player, 0);
            unties();
            Captivity.hold(player, pos, state, Sentence.lasts(kind), true);
            held = true;
            ticks = 0;
            if (kind != FettersBlock.Kind.HEADSMAN_BLOCK) {
                end();
            }
        }

        private void beheads(BlockState state) {
            if (!Captivity.awaitsDeath(player)) {
                end();
                return;
            }
            Vec3 beside = Vec3.atBottomCenterOf(pos).add(Vec3.atLowerCornerOf(state.getValue(FettersBlock.FACING).getClockWise().getUnitVec3i()).scale(1.3));
            guard.getLookControl().setLookAt(Vec3.atCenterOf(pos));
            if (strikes < 0) {
                if (guard.position().subtract(beside).horizontalDistance() > 0.7 && ticks < SETTLES) {
                    if (ticks % 10 == 1) {
                        guard.getNavigation().moveTo(beside.x, beside.y, beside.z, 0.8);
                    }
                    return;
                }
                guard.getNavigation().stop();
                guard.draw();
                strikes = STRIKES + PAUSE;
            }
            if (--strikes == STRIKES) {
                Swing.broadcast(guard, SwingS2C.FINISH, AttackDirection.RIGHT, STRIKES + 10, 0);
            } else if (strikes <= 0) {
                end();
                Captivity.free(player);
                player.hurtServer(player.level(), new DamageSource(player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(EXECUTED), guard), Float.MAX_VALUE);
            }
        }

        private void rope(@Nullable ServerPlayer to) {
            player.level().getChunkSource().sendToTrackingPlayers(guard, new ClientboundSetEntityLinkPacket(guard, to));
        }

        private void unties() {
            rope(null);
            Captivity.led(player, false);
            tread(player, false);
        }

        private void end() {
            if (!held) {
                unties();
            }
            ESCORTS.remove(guard);
        }
    }

    static void serves(ServerPlayer player, Captivity.Bonds bonds) {
        ServerLevel level = player.level();
        if (bonds.kind() != FettersBlock.Kind.HEADSMAN_BLOCK && level.getServer().getPlayerCount() == 1) {
            level.dimensionType().defaultClock().ifPresent(clock -> level.getServer().clockManager().addTicks(clock, TIME_FLIES));
        }
    }

    static void served(ServerPlayer player) {
        player.level().getEntitiesOfClass(Person.class, player.getBoundingBox().inflate(VILLAGE), one -> one.isAlive() && !one.outlaw() && one.attitude(player) < -ATONED)
                .forEach(one -> one.think(player, ATONED));
    }
}
