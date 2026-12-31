package net.picklejar.ignemadferrum.worldgen.settlement;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

class WideRiverTest {
    private static final Router.Land RIVER = new Router.Land() {
        @Override
        public int top(int x, int z) {
            return wet(x, z) ? 50 : 70;
        }

        @Override
        public boolean wet(int x, int z) {
            return x > 400 && x < 912;
        }
    };

    private static Router.Land river(IntBinaryOperator half) {
        return new Router.Land() {
            @Override
            public int top(int x, int z) {
                return wet(x, z) ? 50 : 70;
            }

            @Override
            public boolean wet(int x, int z) {
                return Math.abs(x - 700) < half.applyAsInt(x, z);
            }
        };
    }

    private static int longest(Router.Land land, List<Router.Point> road) {
        int run = 0;
        int most = 0;
        for (Router.Point point : road) {
            run = land.wet(point.x(), point.z()) ? run + 1 : 0;
            most = Math.max(most, run);
        }
        return most;
    }

    @Test
    void goesAroundToTheNarrowPlace() {
        Router.Land land = river((x, z) -> z > 600 && z < 800 ? 60 : 200);
        List<Router.Point> road = Router.route(land, 1L, 0, 0, 1400, 100, 32, 1.0, 192, 63, new Router.Cost(1.0, 0.5, 192));
        assertNotNull(road);
        assertTrue(longest(land, road) <= 192);
    }

    @Test
    void landsOnTheIslet() {
        Router.Land land = river((x, z) -> Math.abs(x - 700) < 50 && Math.abs(z - 300) < 150 ? 0 : 200);
        List<Router.Point> road = Router.route(land, 1L, 0, 0, 1400, 100, 32, 1.0, 192, 63, new Router.Cost(1.0, 0.5, 192));
        assertNotNull(road);
        assertTrue(longest(land, road) <= 192);
    }

    @Test
    void bridgesOverWaterGrowWithTheWorld() {
        assertNull(Router.route(RIVER, 1L, 0, 0, 1400, 100, 32, 1.0, 288, 63, new Router.Cost(1.0, 0.5, 0)));
        assertNotNull(Router.route(RIVER, 1L, 0, 0, 1400, 100, 32, 1.0, 288, 63, new Router.Cost(1.0, 0.5, 768)));
    }
}
