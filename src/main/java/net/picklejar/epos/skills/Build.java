package net.picklejar.epos.skills;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;

public record Build(int strength, int vitality, int agility, int fighting) {
    private static final int MIDDLING = 8;
    public static final Build COMMON = new Build(MIDDLING, MIDDLING, MIDDLING, MIDDLING);
    public static final Codec<Build> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("strength").forGetter(Build::strength),
            Codec.INT.fieldOf("vitality").forGetter(Build::vitality),
            Codec.INT.fieldOf("agility").forGetter(Build::agility),
            Codec.INT.fieldOf("fighting").forGetter(Build::fighting)
    ).apply(instance, Build::new));

    private static final double SMALLEST = 0.94;
    private static final double LARGEST = 1.06;

    public int level(Skill skill) {
        return switch (skill) {
            case STRENGTH -> strength;
            case VITALITY -> vitality;
            case AGILITY -> agility;
            default -> skill.category == Skill.Category.COMBAT ? fighting : MIDDLING;
        };
    }

    public double size() {
        return size(strength, vitality);
    }

    public static double size(int strength, int vitality) {
        return SMALLEST + (LARGEST - SMALLEST) * (strength + vitality - 2) / (2.0 * (Skills.MAX_LEVEL - 1));
    }

    public record Ranges(int[] strength, int[] vitality, int[] agility, int[] fighting) {
        public static Ranges parse(JsonObject json) {
            return new Ranges(range(json, "strength"), range(json, "vitality"), range(json, "agility"), range(json, "fighting"));
        }

        private static int[] range(JsonObject json, String name) {
            if (json == null || !json.has(name)) {
                return new int[] {MIDDLING - 2, MIDDLING + 2};
            }
            JsonArray range = json.getAsJsonArray(name);
            int least = Math.clamp(range.get(0).getAsInt(), 1, Skills.MAX_LEVEL);
            return new int[] {least, Math.clamp(range.get(1).getAsInt(), least, Skills.MAX_LEVEL)};
        }

        public Build roll(RandomSource random) {
            return new Build(roll(strength, random), roll(vitality, random), roll(agility, random), roll(fighting, random));
        }

        private static int roll(int[] range, RandomSource random) {
            return range[0] + random.nextInt(range[1] - range[0] + 1);
        }
    }
}
