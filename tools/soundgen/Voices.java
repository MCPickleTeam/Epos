import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

public final class Voices {
    private static final int RATE = 44100;
    private static final int PCM = 1;
    private static final int EXTENSIBLE = -2;

    private final Path recordings;
    private final Path sounds;

    private Voices(Path recordings, Path sounds) {
        this.recordings = recordings;
        this.sounds = sounds;
    }

    private double[] recording(String folder, String number) throws IOException {
        try (Stream<Path> files = Files.list(recordings.resolve(folder))) {
            Path file = files.filter(f -> f.getFileName().toString().matches(number + "(__.*)?\\.wav")).findFirst()
                    .orElseThrow(() -> new IOException("No wav of " + number + " in " + folder));
            return read(ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN));
        }
    }

    private static double[] read(ByteBuffer data) throws IOException {
        int kind = 0;
        int channels = 0;
        int rate = 0;
        int width = 0;
        for (int at = 12; at + 8 <= data.capacity(); ) {
            int name = data.getInt(at);
            int size = data.getInt(at + 4);
            if (name == 0x20746D66) {
                kind = data.getShort(at + 8) == EXTENSIBLE ? data.getShort(at + 32) : data.getShort(at + 8);
                channels = data.getShort(at + 10);
                rate = data.getInt(at + 12);
                width = data.getShort(at + 22) / 8;
            } else if (name == 0x61746164) {
                if (kind != PCM || width != 2 && width != 3) {
                    throw new IOException("Only 16 and 24 bit wav is read");
                }
                double[] whole = new double[Math.min(size, data.capacity() - at - 8) / (width * channels)];
                for (int i = 0; i < whole.length * channels; i++) {
                    int from = at + 8 + i * width;
                    double value = width == 2 ? data.getShort(from) / 32768.0
                            : (data.get(from) & 255 | (data.get(from + 1) & 255) << 8 | data.get(from + 2) << 16) / 8388608.0;
                    whole[i / channels] += value / channels;
                }
                return paced(whole, rate);
            }
            at += 8 + size + (size & 1);
        }
        throw new IOException("No sound in the wav");
    }

    private static double[] paced(double[] sound, int rate) {
        double[] smooth = rate > RATE * 1.5 ? new double[sound.length] : sound;
        if (smooth != sound) {
            for (int i = 1; i < sound.length - 1; i++) {
                smooth[i] = (sound[i - 1] + 2 * sound[i] + sound[i + 1]) / 4;
            }
        }
        double[] out = new double[(int) ((long) sound.length * RATE / rate)];
        for (int i = 0; i < out.length; i++) {
            double at = (double) i * rate / RATE;
            int k = (int) at;
            out[i] = smooth[k] + (smooth[Math.min(k + 1, smooth.length - 1)] - smooth[k]) * (at - k);
        }
        return out;
    }

    private static double[] cut(double[] whole, double from, double to) {
        return Blend.level(Blend.fade(Arrays.copyOfRange(whole, (int) (from * RATE), Math.min(whole.length, (int) (to * RATE))), 0.03, 0.12));
    }

    private static double[] above(double[] sound, double hertz) {
        return Blend.high(Blend.high(Blend.high(sound, hertz), hertz), hertz);
    }

    private void write(String name, double[] sound, double loudest) throws IOException {
        double[] out = Blend.fade(Blend.trim(sound), 0.01, 0.08);
        double most = Arrays.stream(out).map(Math::abs).max().orElse(1);
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.tanh(out[i] / most * 1.2) / Math.tanh(1.2) * loudest;
        }
        Path file = sounds.resolve(name + ".ogg");
        Files.createDirectories(file.getParent());
        Files.write(file, Ogg.encode(out, RATE, 1));
    }

    private void moose() throws IOException {
        double[] call = Blend.high(recording("hoofed_recordings", "486554"), 90);
        double[] roar = recording("hoofed_recordings", "407631");
        double[] woods = Blend.low(Blend.clean(above(recording("hoofed_recordings", "816601"), 500), 1, 2), 5500);
        write("entity/moose/call1", Blend.low(Blend.bend(cut(call, 0.8, 2.15), 0.7, 0.74, 0.66), 3000), 0.6);
        write("entity/moose/call2", Blend.low(Blend.bend(cut(call, 2.65, 3.65), 0.66, 0.7, 0.62), 3000), 0.6);
        write("entity/moose/call3", Blend.low(Blend.bend(cut(call, 4.15, 5.55), 0.72, 0.68), 3000), 0.6);
        write("entity/moose/call4", Blend.low(Blend.bend(cut(call, 13.3, 14.25), 0.74, 0.64), 3000), 0.6);
        write("entity/moose/snort1", Blend.bend(cut(woods, 40.68, 41.35), 0.62, 0.55), 0.85);
        write("entity/moose/snort2", Blend.bend(cut(woods, 44.14, 44.8), 0.6, 0.54), 0.85);
        write("entity/moose/snort3", Blend.bend(cut(woods, 52.68, 53.2), 0.56, 0.5), 0.8);
        write("entity/moose/hurt1", Blend.bend(cut(roar, 10.65, 11.25), 0.82, 0.9, 0.74), 0.9);
        write("entity/moose/hurt2", Blend.bend(cut(roar, 11.42, 12.12), 0.8, 0.86, 0.72), 0.9);
        write("entity/moose/hurt3", Blend.bend(cut(roar, 13.15, 13.8), 0.84, 0.74), 0.9);
        write("entity/moose/death1", Blend.stretch(Blend.bend(cut(roar, 12.2, 13.08), 0.8, 0.7, 0.5), 1.4), 0.9);
        write("entity/moose/death2", Blend.stretch(Blend.bend(cut(roar, 1.4, 2.35), 0.76, 0.66, 0.48), 1.3), 0.9);
    }

    private void rearer() throws IOException {
        double[] mew = Blend.high(recording("hoofed_recordings", "351113"), 220);
        double[] bark = Blend.clean(Blend.low(Arrays.copyOfRange(above(recording("hoofed_recordings", "203593"), 650), 2 * RATE, 25 * RATE), 7000), 1, 2);
        double[] bugle = above(recording("hoofed_recordings", "486554"), 420);
        double[] far = Blend.clean(above(recording("hoofed_recordings", "263489"), 750), 1.5, 2.2);
        double[][] mews = {{4.42, 5.0}, {6.42, 7.05}, {7.5, 8.15}, {8.68, 9.25}, {11.75, 12.35}};
        for (int i = 0; i < mews.length; i++) {
            write("entity/rearer/bleat" + (i + 1), Blend.bend(cut(mew, mews[i][0], mews[i][1]), 0.78, 0.84, 0.72), 0.6);
        }
        double[] whistle = cut(bugle, 14.6, 17.35);
        write("entity/rearer/warn1", Blend.mix(Blend.bend(whistle, 1.05, 0.8, 0.72), Blend.bend(cut(bark, 6.0, 6.75), 0.62, 0.55), 0, 0.7), 0.9);
        write("entity/rearer/warn2", Blend.mix(Blend.bend(cut(far, 2.4, 4.8), 0.85, 0.74, 0.7), Blend.bend(cut(bark, 1.1, 1.85), 0.6, 0.52), 0, 0.8), 0.9);
        double[][] barks = {{1.1, 1.7}, {6.0, 6.6}, {9.52, 10.1}, {15.32, 15.95}, {17.6, 18.2}};
        for (int i = 0; i < barks.length; i++) {
            write("entity/rearer/hurt" + (i + 1), Blend.bend(cut(bark, barks[i][0], barks[i][1]), 0.74, 0.84, 0.66), 0.9);
        }
        write("entity/rearer/death1", Blend.stretch(Blend.bend(cut(mew, 14.52, 15.35), 0.8, 0.7, 0.45), 1.5), 0.85);
        write("entity/rearer/death2", Blend.mix(Blend.bend(cut(bark, 15.32, 16.1), 0.7, 0.5), Blend.bend(cut(mew, 6.42, 7.05), 0.7, 0.4), 0.3, 0.8), 0.85);
    }

    private void songs(String name, double[] whole, double[][] parts, double loudest) throws IOException {
        for (int i = 0; i < parts.length; i++) {
            write("ambient/birds/" + name + (i + 1), cut(whole, parts[i][0], parts[i][1]), loudest);
        }
    }

    private void birds() throws IOException {
        songs("blackbird", Blend.clean(above(Arrays.copyOf(recording("ambience_recordings", "725332"), 49 * RATE), 1100), 1, 2),
                new double[][]{{0.95, 3.95}, {6.7, 9.75}, {11.9, 15.15}, {17.7, 19.95}, {22.3, 25.4}, {29.6, 33.15}, {36.4, 39.35}, {42.7, 46.3}}, 0.6);
        songs("robin", Blend.clean(above(Arrays.copyOf(recording("ambience_recordings", "725331"), 70 * RATE), 1700), 1, 2),
                new double[][]{{3.1, 6.1}, {9.1, 12.0}, {14.9, 17.7}, {20.9, 24.4}, {27.6, 31.5}, {33.9, 36.9}, {58.6, 64.2}}, 0.5);
        songs("chaffinch", Blend.clean(above(recording("ambience_recordings", "515291"), 1700), 0.6, 2),
                new double[][]{{0.2, 2.95}, {7.05, 10.0}}, 0.55);
        songs("skylark", above(recording("ambience_recordings", "387426"), 1500),
                new double[][]{{0.5, 7.4}, {15.8, 23.4}, {30.0, 36.5}, {41.4, 49.0}, {59.4, 65.9}}, 0.45);
        songs("owl", Blend.clean(above(recording("ambience_recordings", "465697"), 450), 0.3, 1.8),
                new double[][]{{0.15, 1.6}, {2.0, 4.35}, {0.15, 4.35}}, 0.6);
    }

    public static void main(String[] args) throws IOException {
        Voices voices = new Voices(Path.of(args[0]), Path.of(args[1]));
        voices.moose();
        voices.rearer();
        voices.birds();
    }
}
