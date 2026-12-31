package net.picklejar.ignemadferrum.common.worldgen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class ParamFieldTest {
    @Test
    void skippingFarRunsChangesNothing() {
        ParamField.ProfileSampler every = (x, z, seed) -> {
            Random random = new Random((x >> 6) * 31L + (z >> 6) * 7919L);
            return new ParamField.Sample(new double[]{random.nextDouble() * 90, random.nextDouble()}, random.nextInt(4) * 70, 1.0 + random.nextDouble());
        };
        ParamField.ProfileSampler skipping = new ParamField.ProfileSampler() {
            @Override
            public ParamField.Sample sample(int blockX, int blockZ, long seed) {
                return every.sample(blockX, blockZ, seed);
            }

            @Override
            public double widest(int blockX, int blockZ, long seed) {
                int width = ParamField.RUN * ParamField.BLOCK_SAMPLE_STEP;
                double widest = 0.0;
                for (int at = Math.floorDiv(blockX, width) * width + 8, last = at + width; at < last; at += ParamField.BLOCK_SAMPLE_STEP) {
                    widest = Math.max(widest, every.sample(at, blockZ, seed).transitionRadius());
                }
                return widest;
            }
        };
        Random random = new Random(5);
        for (int i = 0; i < 400; i++) {
            int x = random.nextInt(4000) - 2000;
            int z = random.nextInt(4000) - 2000;
            assertArrayEquals(ParamField.valuesInBlocks(x, z, 230, 1, every, every).values(),
                    ParamField.valuesInBlocks(x, z, 230, 1, skipping, every).values());
        }
    }
}
