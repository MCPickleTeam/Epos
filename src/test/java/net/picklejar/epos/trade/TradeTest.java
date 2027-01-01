package net.picklejar.epos.trade;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TradeTest {
    @Test
    void coinsArePickedWithoutWaste() {
        assertArrayEquals(new int[] {3, 1}, Coin.pay(new int[] {20, 2}, new int[] {10, 120}, 150).length == 2
                && sum(Coin.pay(new int[] {20, 2}, new int[] {10, 120}, 150)) == 150 ? new int[] {3, 1} : new int[0]);
        assertArrayEquals(new int[] {0, 1}, Coin.pay(new int[] {2, 1}, new int[] {10, 120}, 50));
        assertArrayEquals(new int[] {0, 0}, Coin.pay(new int[] {5, 5}, new int[] {0, 10}, 0));
        assertNull(Coin.pay(new int[] {4}, new int[] {10}, 50));
        assertNull(Coin.pay(new int[] {64}, new int[] {0}, 10));
    }

    private static int sum(int[] taken) {
        return taken[0] * 10 + taken[1] * 120;
    }

    @Test
    void friendsPayLessAndNobodyTradesInCircles() {
        assertTrue(Shop.rate(1.4F, -60) > Shop.rate(1, 0) && Shop.rate(1, 0) > Shop.rate(0.8F, 60));
        assertEquals(0.75F, Shop.rate(0.8F, 100), 0.001F);
        for (float rate = 0.75F; rate < 1.7F; rate += 0.1F) {
            assertTrue(Shop.pays(5, 1, rate) <= Shop.asks(10, 1, rate), rate + "");
        }
        assertEquals(1, Shop.pays(1, 1, 1.9F));
        float most = Haggle.yields(100, 1, 20);
        assertTrue(Shop.pays(5, 1, 0.75F) * (1 + most) <= Shop.asks(10, 1, 0.75F) * (1 - most));
    }

    @Test
    void offersMeetInTheMiddleAndPatienceMelts() {
        float yields = Haggle.yields(0, 0, 1);
        assertTrue(Haggle.yields(0, 0, 10) > yields && Haggle.yields(-100, -1, 1) > 0);
        int limit = Haggle.limit(100, 100, yields);
        assertTrue(limit < 100 && limit > 100 - Haggle.reach(100));
        int stands = 100;
        for (int i = 0; i < 9; i++) {
            int next = Haggle.counter(stands, limit);
            assertTrue(next <= stands && next >= limit);
            stands = next;
        }
        assertEquals(limit, stands);
        assertTrue(Haggle.costs(limit, limit - 1, 100) * 3 < Haggle.CALM, "three fair offers");
        assertTrue(Haggle.costs(limit, 0, 100) * 2 >= Haggle.CALM, "two mocking ones");
        assertEquals(-53, Haggle.limit(-50, 50, yields));
    }
}
