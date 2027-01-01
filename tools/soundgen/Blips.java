import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Blips {
    private static final int RATE = 44100;

    private Blips() {
    }

    private static void write(Path folder, String name, double hertz, double seconds, double decay, double[] tones) throws IOException {
        double[] sound = new double[(int) (seconds * RATE)];
        double most = 0;
        for (int i = 0; i < sound.length; i++) {
            double at = (double) i / RATE;
            for (int k = 0; k < tones.length; k++) {
                sound[i] += tones[k] * Math.sin(2 * Math.PI * hertz * (k + 1) * at) * Math.exp(-at * decay * (1 + k * 0.35));
            }
            sound[i] *= Math.min(1, at / 0.003) * Math.min(1, (seconds - at) / 0.012);
            most = Math.max(most, Math.abs(sound[i]));
        }
        for (int i = 0; i < sound.length; i++) {
            sound[i] *= 0.7 / most;
        }
        Files.createDirectories(folder);
        Files.write(folder.resolve(name + ".ogg"), Ogg.encode(sound, RATE, 1));
    }

    public static void main(String[] args) throws IOException {
        Path folder = Path.of(args[0]).resolve("entity/person");
        write(folder, "blip_plain", 220, 0.07, 22, new double[] {1, 0.45, 0.3, 0.12, 0.08});
        write(folder, "blip_deep", 125, 0.085, 18, new double[] {1, 0.7, 0.45, 0.3, 0.15, 0.1});
        write(folder, "blip_reedy", 245, 0.065, 16, new double[] {0.7, 0.2, 0.8, 0.1, 0.5, 0.05, 0.25});
        write(folder, "blip_soft", 300, 0.075, 30, new double[] {1, 0.18, 0.04});
        write(folder, "blip_wooden", 270, 0.06, 55, new double[] {1, 0.1, 0.1, 0.9});
    }
}
