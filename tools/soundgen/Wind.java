import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

public final class Wind {
    private static final int RATE = 44100;
    private static final int LASTS = 24 * RATE;
    private static final int SEAM = 3 * RATE;

    private Wind() {
    }

    private static DoubleUnaryOperator drift(long seed, int slowest, int fastest) {
        Random random = new Random(seed);
        double[] phases = random.doubles(fastest + 1, 0, Math.PI * 2).toArray();
        double[] sizes = random.doubles(fastest + 1, 0.4, 1).toArray();
        double whole = Arrays.stream(sizes, slowest, fastest + 1).sum();
        return at -> {
            double sum = 0;
            for (int k = slowest; k <= fastest; k++) {
                sum += sizes[k] * Math.sin(Math.PI * 2 * k * at + phases[k]);
            }
            return Math.clamp(sum / whole * 1.8, -1, 1);
        };
    }

    private static double[] band(long seed, double tone, double sway, double width, DoubleUnaryOperator moves, DoubleUnaryOperator loud) {
        Random random = new Random(seed);
        double[] out = new double[LASTS + SEAM];
        double low = 0;
        double mid = 0;
        for (int i = 0; i < out.length; i++) {
            double at = (double) (i % LASTS) / LASTS;
            double g = Math.tan(Math.PI * tone * Math.pow(2, sway * moves.applyAsDouble(at)) / RATE);
            double high = (random.nextGaussian() - (width + g) * mid - low) / (1 + width * g + g * g);
            double band = g * high + mid;
            mid = g * high + band;
            double under = g * band + low;
            low = g * band + under;
            out[i] = band * width * loud.applyAsDouble(at);
        }
        return loop(out);
    }

    private static double[] loop(double[] sound) {
        double[] out = Arrays.copyOf(sound, LASTS);
        for (int i = 0; i < SEAM; i++) {
            double share = (double) i / SEAM;
            out[i] = sound[i] * Math.sqrt(share) + sound[LASTS + i] * Math.sqrt(1 - share);
        }
        return out;
    }

    private static double[] mix(double[][] sounds, double... shares) {
        double[] out = new double[LASTS];
        for (int s = 0; s < sounds.length; s++) {
            double power = Math.sqrt(Arrays.stream(sounds[s]).map(v -> v * v).sum() / LASTS);
            for (int i = 0; i < LASTS; i++) {
                out[i] += sounds[s][i] / power * shares[s];
            }
        }
        return out;
    }

    private static void write(Path folder, String name, double[] sound, double power) throws IOException {
        double[] out = Arrays.stream(sound).map(v -> Math.tanh(v * power)).toArray();
        Files.write(folder.resolve(name + ".ogg"), Ogg.encode(out, RATE, 1));
        double heard = Math.sqrt(Arrays.stream(out).map(v -> v * v).sum() / LASTS);
        double seam = Math.abs(out[0] - out[LASTS - 1]);
        double step = 0;
        for (int i = 1; i < LASTS; i++) {
            step = Math.max(step, Math.abs(out[i] - out[i - 1]));
        }
        System.out.printf("%s power %.3f seam %.4f largest step %.4f%n", name, heard, seam, step);
    }

    public static void main(String[] args) throws IOException {
        Path folder = Path.of(args[0]);
        Files.createDirectories(folder);
        DoubleUnaryOperator swell = drift(11, 1, 5);
        write(folder, "breeze", mix(new double[][]{
                band(1, 170, 0.5, 1.2, swell, at -> 0.7 + 0.3 * swell.applyAsDouble(at)),
                band(2, 420, 0.6, 0.9, drift(12, 1, 7), at -> 0.55 + 0.45 * swell.applyAsDouble(at))}, 1, 0.45), 0.2);
        DoubleUnaryOperator rustle = drift(21, 1, 9);
        DoubleUnaryOperator flutter = drift(22, 30, 90);
        write(folder, "leaves", mix(new double[][]{
                band(3, 2600, 0.35, 1.3, rustle, at -> (0.55 + 0.45 * rustle.applyAsDouble(at)) * (0.85 + 0.15 * flutter.applyAsDouble(at))),
                band(4, 5200, 0.25, 1.4, rustle, at -> (0.45 + 0.45 * rustle.applyAsDouble(at)) * (0.8 + 0.2 * flutter.applyAsDouble(at))),
                band(5, 700, 0.4, 1.2, rustle, at -> 0.6 + 0.4 * rustle.applyAsDouble(at))}, 1, 0.5, 0.4), 0.13);
        DoubleUnaryOperator howl = drift(31, 1, 6);
        DoubleUnaryOperator second = drift(32, 1, 8);
        write(folder, "gale", mix(new double[][]{
                band(6, 330, 0.7, 0.12, howl, at -> 0.5 + 0.5 * howl.applyAsDouble(at)),
                band(7, 560, 0.6, 0.09, second, at -> 0.45 + 0.45 * second.applyAsDouble(at)),
                band(8, 220, 0.5, 1.1, howl, at -> 0.7 + 0.3 * howl.applyAsDouble(at))}, 0.8, 0.45, 1), 0.2);
    }
}
