package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.util.RandomSource;

import java.util.List;

record Customs(List<Custom> all) {
    record Custom(SettlementType type, SettlementType.Size size, double weight) {
    }

    static Customs own(SettlementType type, SettlementType.Size size) {
        return new Customs(List.of(new Custom(type, size, 1.0)));
    }

    Custom pick(RandomSource random) {
        if (all.size() == 1) {
            return all.getFirst();
        }
        double left = random.nextDouble() * all.stream().mapToDouble(Custom::weight).sum();
        for (Custom custom : all) {
            left -= custom.weight();
            if (left < 0.0) {
                return custom;
            }
        }
        return all.getFirst();
    }

    Customs settled(RandomSource random) {
        return all.size() == 1 ? this : new Customs(List.of(pick(random)));
    }
}
