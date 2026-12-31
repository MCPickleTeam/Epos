package net.picklejar.ignemadferrum.fire;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public record HearthLay(List<Spot> spots, float[] tops, float heap) {
    public static final int SIDES = 4;
    public static final int CENTRE = SIDES;
    public static final int CELLS = SIDES + 1;
    public static final float PIXEL = 1F / 16F;
    public static final float LOG = 4F * PIXEL;
    public static final float LOG_STEP = 3.4F * PIXEL;
    public static final float LONG = 12F * PIXEL;
    public static final float STICK = 2F * PIXEL;
    public static final float OUT = 0.5F - LOG / 2;
    public static final float ASIDE = 0.5F - LONG / 2;
    public static final float TWIGS_STEP = 0.9F * PIXEL;
    public static final float LUMP_STEP = 1.4F * PIXEL;
    public static final int LUMPS = 4;
    public static final float EMBERS = 2F * PIXEL;
    public static final float FOOD_AWAY = 0.3125F;
    public static final float FOOD = 0.8F * PIXEL;
    private static final float FOOD_HALF = 3F * PIXEL;
    private static final float HEAP_HALF = 4F * PIXEL;
    private static final double REACH = 2;

    public record Piece(ItemStack stack, int cell) {
    }

    public record Spot(ItemStack stack, int cell, int level, int stick, float height) {
        public boolean mirrored() {
            return level % 2 == 1;
        }

        public float aside() {
            return mirrored() ? ASIDE : -ASIDE;
        }

        public float out() {
            return OUT + stick * LOG / 4;
        }
    }

    public record Aim(int cell, int side, int food, boolean onFood, boolean onFuel, boolean onTwigs) {
    }

    private static boolean loose(ItemStack stack) {
        Hearths.Fuel fuel = Hearths.fuel(stack);
        return fuel != null && fuel.loose();
    }

    private static boolean thin(ItemStack stack) {
        Hearths.Fuel fuel = Hearths.fuel(stack);
        return fuel == null || fuel.size() == 1;
    }

    static int cellFor(List<Piece> pieces, ItemStack stack, int aimed) {
        if (loose(stack)) {
            return CENTRE;
        }
        int[] courses = new int[SIDES];
        boolean[] half = new boolean[SIDES];
        count(pieces, courses, half);
        int best = aimed;
        for (int i = 0; i < SIDES; i++) {
            int side = (aimed + i) % SIDES;
            if (course(courses, half, side, thin(stack)) < course(courses, half, best, thin(stack))) {
                best = side;
            }
        }
        return best;
    }

    private static int course(int[] courses, boolean[] half, int side, boolean thin) {
        return courses[side] - (thin && half[side] ? 1 : 0);
    }

    private static void count(List<Piece> pieces, int[] courses, boolean[] half) {
        for (Piece piece : pieces) {
            if (piece.cell() < SIDES) {
                boolean second = thin(piece.stack()) && half[piece.cell()];
                courses[piece.cell()] += second ? 0 : 1;
                half[piece.cell()] = thin(piece.stack()) && !second;
            }
        }
    }

    public static HearthLay of(HearthBlockEntity hearth) {
        List<Spot> spots = new ArrayList<>();
        float[] tops = new float[SIDES];
        float heap = hearth.brushwood() * TWIGS_STEP;
        if (hearth.getBlockState().getValue(HearthBlock.EMBERS)) {
            java.util.Arrays.fill(tops, EMBERS);
            return new HearthLay(spots, tops, EMBERS);
        }
        List<Piece> left = new ArrayList<>(hearth.laid());
        float bed = heap * 0.6F;
        int lumps = 0;
        for (Piece piece : hearth.laid()) {
            if (piece.cell() == CENTRE) {
                float height = bed + lumps / LUMPS * LUMP_STEP;
                spots.add(new Spot(piece.stack(), CENTRE, lumps++, 0, height));
                heap = Math.max(heap, height + LUMP_STEP);
                left.remove(piece);
            }
        }
        float[] below = new float[SIDES];
        for (int level = 0; !left.isEmpty(); level++) {
            float[] now = new float[SIDES];
            for (int side = 0; side < SIDES; side++) {
                float height = Math.max(below[side], below[(side + (level % 2 == 1 ? SIDES - 1 : 1)) % SIDES]);
                int stick = -1;
                for (int i = 0; i < left.size(); i++) {
                    Piece piece = left.get(i);
                    if (piece.cell() != side) {
                        continue;
                    }
                    boolean thin = thin(piece.stack());
                    if (!thin && stick == 1) {
                        break;
                    }
                    left.remove(i--);
                    spots.add(new Spot(piece.stack(), side, level, thin ? stick : 0, height));
                    now[side] = height + (thin ? STICK : LOG_STEP);
                    tops[side] = height + (thin ? STICK : LOG);
                    if (!thin || stick == 1) {
                        break;
                    }
                    stick = 1;
                }
            }
            below = now;
        }
        return new HearthLay(spots, tops, heap);
    }

    public float under(int food) {
        return Math.max(tops[food], tops[(food + SIDES - 1) % SIDES]);
    }

    private static AABB box(Spot spot, BlockState state) {
        double turn = Math.toRadians(180 - state.getValue(CampfireBlock.FACING).toYRot() - 90 * spot.cell());
        int cos = (int) Math.round(Math.cos(turn));
        int sin = (int) Math.round(Math.sin(turn));
        double half = spot.stick() == 0 ? LOG / 2 : LOG / 4;
        double ax = spot.aside() - LONG / 2;
        double bx = spot.aside() + LONG / 2;
        double az = spot.out() - half;
        double bz = spot.out() + half;
        return new AABB(0.5 + ax * cos + az * sin, spot.height(), 0.5 - ax * sin + az * cos,
                0.5 + bx * cos + bz * sin, spot.height() + (spot.stick() == 0 ? LOG : STICK), 0.5 - bx * sin + bz * cos);
    }

    private static AABB around(double x, double z, double half, double from, double to) {
        return new AABB(x - half, from, z - half, x + half, to, z + half);
    }

    static Aim aim(HearthBlockEntity hearth, Vec3 eye, Vec3 hit) {
        BlockPos pos = hearth.getBlockPos();
        BlockState state = hearth.getBlockState();
        HearthLay lay = of(hearth);
        Vec3 from = eye.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 on = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 way = on.subtract(from).normalize();
        Vec3 to = on.add(way.scale(REACH));
        int turned = state.getValue(CampfireBlock.FACING).get2DDataValue();
        Vec3 point = floor(on, way);
        double nearest = Double.MAX_VALUE;
        int cell = -1;
        int food = -1;
        boolean twigs = false;
        for (int slot = 0; slot < hearth.getItems().size(); slot++) {
            if (!hearth.getItems().get(slot).isEmpty()) {
                int corner = (slot + turned) % SIDES;
                double x = 0.5 + (corner == 1 || corner == 2 ? FOOD_AWAY : -FOOD_AWAY);
                double z = 0.5 + (corner >= 2 ? FOOD_AWAY : -FOOD_AWAY);
                Optional<Vec3> met = around(x, z, FOOD_HALF, lay.under(slot), lay.under(slot) + FOOD).clip(from, to);
                if (met.isPresent() && met.get().distanceToSqr(from) < nearest) {
                    nearest = met.get().distanceToSqr(from);
                    point = met.get();
                    food = slot;
                }
            }
        }
        for (Spot spot : lay.spots()) {
            AABB box = spot.cell() == CENTRE ? around(0.5, 0.5, HEAP_HALF, 0, lay.heap()) : box(spot, state);
            Optional<Vec3> met = box.clip(from, to);
            if (met.isPresent() && met.get().distanceToSqr(from) < nearest) {
                nearest = met.get().distanceToSqr(from);
                point = met.get();
                cell = spot.cell();
                food = -1;
            }
        }
        if (hearth.brushwood() > 0 && !state.getValue(HearthBlock.EMBERS)) {
            Optional<Vec3> met = around(0.5, 0.5, HEAP_HALF, 0, hearth.brushwood() * TWIGS_STEP).clip(from, to);
            if (met.isPresent() && met.get().distanceToSqr(from) < nearest) {
                point = met.get();
                twigs = true;
                cell = -1;
                food = -1;
            }
        }
        double x = point.x - 0.5;
        double z = point.z - 0.5;
        int north = Math.abs(x) > Math.abs(z) ? x > 0 ? 1 : 3 : z > 0 ? 2 : 0;
        int corner = z < 0 ? x < 0 ? 0 : 1 : x < 0 ? 3 : 2;
        int side = cell >= 0 && cell < SIDES ? cell : Math.floorMod(north - turned, SIDES);
        return new Aim(cell, side, food >= 0 ? food : Math.floorMod(corner - turned, SIDES), food >= 0, cell >= 0, twigs);
    }

    private static Vec3 floor(Vec3 on, Vec3 way) {
        Vec3 end = on.add(way.scale(way.y < 0 ? Math.min(REACH, on.y / -way.y) : 0));
        return new Vec3(Mth.clamp(end.x, 0, 1), end.y, Mth.clamp(end.z, 0, 1));
    }

    static @Nullable Piece topOf(List<Piece> pieces, int cell) {
        for (int i = pieces.size() - 1; i >= 0; i--) {
            if (pieces.get(i).cell() == cell) {
                return pieces.get(i);
            }
        }
        return null;
    }
}
