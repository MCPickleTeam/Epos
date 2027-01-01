package net.picklejar.epos.entity.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.furniture.Seat;
import net.picklejar.epos.furniture.Sittable;
import net.picklejar.epos.furniture.TableBlock;
import org.jspecify.annotations.Nullable;

public record Eat(HolderSet<Item> foods, List<Integer> hours, double speed, int within) implements Act {
    static final MapCodec<Eat> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("foods").forGetter(Eat::foods),
            Codec.intRange(0, 23999).listOf().optionalFieldOf("hours", List.of(500, 6000, 11000)).forGetter(Eat::hours),
            Acts.SPEED.optionalFieldOf("speed", 0.9).forGetter(Eat::speed),
            Codec.intRange(1, 32).optionalFieldOf("within", 12).forGetter(Eat::within)
    ).apply(instance, Eat::new));

    @Override
    public MapCodec<? extends Act> codec() {
        return CODEC;
    }

    @Override
    public Goal goal(Person person) {
        return new Eating(person, this);
    }

    private static final class Eating extends Errand {
        private static final int LASTS = 1200;
        private static final int APART = 600;
        private static final int HELPINGS = 2;
        private static final int BREATH = 40;
        private static final int SITS_ON = 300;
        private static final float HEALS = 2;

        private final Eat way;
        private int last = -1;
        private int meal = -1;
        private int helpings;
        private int pause;
        private boolean hides;
        private boolean bites;

        private Eating(Person person, Eat way) {
            super(person, way.speed(), way.within());
            this.way = way;
        }

        @Override
        protected boolean suits(BlockState state) {
            return state.getBlock() instanceof Sittable;
        }

        private int meal() {
            long hour = hour(person, APART);
            for (int i = 0; i < way.hours().size(); i++) {
                int from = way.hours().get(i);
                if (between(hour, from, (from + LASTS) % 24000)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        protected boolean due() {
            if (there) {
                return true;
            }
            int now = meal();
            if (now < 0) {
                last = -1;
            }
            return now >= 0 && now != last && way.foods().size() > 0;
        }

        @Override
        protected @Nullable BlockPos choose(List<BlockPos> places) {
            List<BlockPos> free = places.stream().filter(pos -> level().getEntitiesOfClass(Seat.class, new AABB(pos)).isEmpty()).toList();
            return free.stream().filter(pos -> table(pos) != null).findFirst().orElse(free.isEmpty() ? null : free.getFirst());
        }

        private @Nullable Direction table(BlockPos pos) {
            return Direction.Plane.HORIZONTAL.stream().filter(side -> level().getBlockState(pos.relative(side)).getBlock() instanceof TableBlock).findFirst().orElse(null);
        }

        @Override
        public void start() {
            meal = meal();
            super.start();
        }

        @Override
        protected void arrive() {
            last = meal;
            helpings = HELPINGS;
            pause = BREATH;
            bites = false;
            hides = !person.getMainHandItem().isEmpty();
            person.putAway();
            Direction table = table(place);
            Seat.rest(person, place, table == null ? person.getYRot() : table.toYRot());
        }

        @Override
        protected boolean busy() {
            if (!(person.getVehicle() instanceof Seat seat)) {
                return false;
            }
            if (table(place) != null) {
                BlockPos plate = place.relative(table(place));
                person.getLookControl().setLookAt(plate.getX() + 0.5, plate.getY() + 1, plate.getZ() + 0.5);
            } else {
                person.setYBodyRot(seat.getYRot());
            }
            if (person.isUsingItem()) {
                return true;
            }
            if (bites) {
                bites = false;
                clear();
                person.heal(HEALS);
                pause = --helpings > 0 ? BREATH : SITS_ON;
            }
            if (--pause > 0) {
                return true;
            }
            if (helpings <= 0 || !person.getMainHandItem().isEmpty()) {
                return false;
            }
            person.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(way.foods().getRandomElement(person.getRandom()).orElseThrow()));
            person.startUsingItem(InteractionHand.MAIN_HAND);
            bites = true;
            return true;
        }

        private void clear() {
            person.stopUsingItem();
            person.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }

        @Override
        protected int rests() {
            return 0;
        }

        @Override
        public void stop() {
            if (there) {
                if (bites) {
                    bites = false;
                    clear();
                }
                if (hides) {
                    person.draw();
                }
                if (person.getVehicle() instanceof Seat) {
                    person.stopRiding();
                }
            }
            super.stop();
        }
    }
}
