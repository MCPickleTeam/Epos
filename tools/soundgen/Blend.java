import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Blend {
    private static final int RATE = 44100;
    private static final int GRAIN = 2048;
    private static final String FOX = "634005";
    private static final String HUSKY = "115357";
    private static final String COYOTES = "855576";
    private static final String SIREN = "835850";
    private static final String MUMBLE = "692002";
    private static final String YELL = "852535";
    private static final String GHOUL = "174915";
    private static final String SCARECROW = "162139";
    private static final String BEAST = "664886";
    private static final String HOWL = "855999";

    private final Path recordings;
    private final Path folder;
    private final Map<String, double[]> read = new HashMap<>();

    private Blend(Path recordings, Path folder) {
        this.recordings = recordings;
        this.folder = folder;
    }

    private double[] cut(String name, double from, double to) throws IOException {
        double[] whole = read.get(name);
        if (whole == null) {
            whole = wav(Files.readAllBytes(recordings.resolve(name + ".wav")));
            if (name.equals(COYOTES)) {
                whole = clean(high(high(whole, 260), 260), 1.4, 3.0);
            } else if (name.equals(SIREN)) {
                whole = clean(high(whole, 200), 1.8, 2.5);
            } else {
                whole = high(whole, name.equals(BEAST) ? 45 : 80);
            }
            read.put(name, whole);
        }
        double[] piece = Arrays.copyOfRange(whole, (int) (from * RATE), Math.min(whole.length, (int) (to * RATE)));
        return level(fade(piece, 0.012, 0.09));
    }

    private static double[] wav(byte[] data) {
        int at = 12;
        while (data[at] != 'd' || data[at + 1] != 'a' || data[at + 2] != 't' || data[at + 3] != 'a') {
            at += 8 + whole(data, at + 4);
        }
        double[] out = new double[Math.min(whole(data, at + 4), data.length - at - 8) / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) (data[at + 8 + 2 * i] & 255 | data[at + 9 + 2 * i] << 8) / 32768.0;
        }
        return out;
    }

    static int whole(byte[] data, int at) {
        return data[at] & 255 | (data[at + 1] & 255) << 8 | (data[at + 2] & 255) << 16 | data[at + 3] << 24;
    }

    static double[] fade(double[] sound, double in, double out) {
        for (int i = 0; i < sound.length; i++) {
            double edge = Math.min(1, Math.min(i / (in * RATE), (sound.length - 1.0 - i) / (out * RATE)));
            sound[i] *= Math.sin(edge * Math.PI / 2);
        }
        return sound;
    }

    static double[] level(double[] sound) {
        double most = 1.0E-9;
        for (int from = 0; from + GRAIN <= sound.length; from += GRAIN / 2) {
            double sum = 0;
            for (int i = 0; i < GRAIN; i++) {
                sum += sound[from + i] * sound[from + i];
            }
            most = Math.max(most, Math.sqrt(sum / GRAIN));
        }
        double[] out = sound.clone();
        for (int i = 0; i < out.length; i++) {
            out[i] *= 0.3 / most;
        }
        return out;
    }

    static double[] pass(double[] sound, double hertz, boolean high) {
        double w = 2 * Math.PI * hertz / RATE;
        double alpha = Math.sin(w) / 1.414;
        double cos = Math.cos(w);
        double b0 = high ? (1 + cos) / 2 : (1 - cos) / 2;
        double b1 = high ? -(1 + cos) : 1 - cos;
        double a0 = 1 + alpha;
        double x1 = 0;
        double x2 = 0;
        double y1 = 0;
        double y2 = 0;
        double[] out = new double[sound.length];
        for (int i = 0; i < sound.length; i++) {
            double y = (b0 * sound[i] + b1 * x1 + b0 * x2 + 2 * cos * y1 - (1 - alpha) * y2) / a0;
            x2 = x1;
            x1 = sound[i];
            y2 = y1;
            y1 = y;
            out[i] = y;
        }
        return out;
    }

    static double[] high(double[] sound, double hertz) {
        return pass(sound, hertz, true);
    }

    static double[] low(double[] sound, double hertz) {
        return pass(sound, hertz, false);
    }

    static void turn(double[] a, double[] b, boolean back) {
        int n = a.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) {
                j ^= bit;
            }
            j ^= bit;
            if (i < j) {
                double t = a[i];
                a[i] = a[j];
                a[j] = t;
                t = b[i];
                b[i] = b[j];
                b[j] = t;
            }
        }
        for (int size = 2; size <= n; size <<= 1) {
            double angle = (back ? 2 : -2) * Math.PI / size;
            for (int k = 0; k < size / 2; k++) {
                double c = Math.cos(angle * k);
                double s = Math.sin(angle * k);
                for (int x = k; x < n; x += size) {
                    int y = x + size / 2;
                    double r = a[y] * c - b[y] * s;
                    double m = a[y] * s + b[y] * c;
                    a[y] = a[x] - r;
                    b[y] = b[x] - m;
                    a[x] += r;
                    b[x] += m;
                }
            }
        }
    }

    static double[] clean(double[] sound, double silence, double strictly) {
        double[] window = new double[GRAIN];
        for (int i = 0; i < GRAIN; i++) {
            window[i] = Math.sin(Math.PI * (i + 0.5) / GRAIN);
        }
        double[] hum = new double[GRAIN / 2 + 1];
        int count = 0;
        int quiet = quietest(sound, (int) (silence * RATE));
        for (int at = quiet; at + GRAIN < quiet + silence * RATE; at += GRAIN / 2) {
            double[] a = new double[GRAIN];
            double[] b = new double[GRAIN];
            for (int i = 0; i < GRAIN; i++) {
                a[i] = sound[at + i] * window[i];
            }
            turn(a, b, false);
            for (int k = 0; k < hum.length; k++) {
                hum[k] += Math.hypot(a[k], b[k]);
            }
            count++;
        }
        double[] out = new double[sound.length];
        double[] gain = new double[hum.length];
        for (int at = -GRAIN; at < sound.length; at += GRAIN / 4) {
            double[] a = new double[GRAIN];
            double[] b = new double[GRAIN];
            for (int i = 0; i < GRAIN; i++) {
                a[i] = at + i >= 0 && at + i < sound.length ? sound[at + i] * window[i] : 0;
            }
            turn(a, b, false);
            double[] wanted = new double[hum.length];
            for (int k = 0; k < hum.length; k++) {
                double noise = hum[k] / Math.max(1, count) * strictly;
                double size = Math.hypot(a[k], b[k]);
                wanted[k] = Math.max(0.03, 1 - noise * noise / (size * size + 1.0E-15));
            }
            for (int k = 0; k < hum.length; k++) {
                double near = (wanted[Math.max(0, k - 1)] + wanted[k] + wanted[Math.min(hum.length - 1, k + 1)]) / 3;
                gain[k] = near > gain[k] ? near : gain[k] * 0.6 + near * 0.4;
                a[k] *= gain[k];
                b[k] *= gain[k];
                if (k > 0 && k < GRAIN / 2) {
                    a[GRAIN - k] *= gain[k];
                    b[GRAIN - k] *= gain[k];
                }
            }
            turn(a, b, true);
            for (int i = 0; i < GRAIN; i++) {
                if (at + i >= 0 && at + i < sound.length) {
                    out[at + i] += a[i] / GRAIN * window[i] / 2;
                }
            }
        }
        return out;
    }

    private static double[] dry(double[] sound, double tail) {
        double[] window = new double[GRAIN];
        for (int i = 0; i < GRAIN; i++) {
            window[i] = Math.sin(Math.PI * (i + 0.5) / GRAIN);
        }
        int hop = GRAIN / 4;
        int late = 4;
        double fall = Math.pow(10, -6.0 * hop / RATE / tail);
        double[][] rung = new double[late][GRAIN / 2 + 1];
        double[] rings = new double[GRAIN / 2 + 1];
        double[] out = new double[sound.length];
        for (int at = -GRAIN, turn = 0; at < sound.length; at += hop, turn++) {
            double[] a = new double[GRAIN];
            double[] b = new double[GRAIN];
            for (int i = 0; i < GRAIN; i++) {
                a[i] = at + i >= 0 && at + i < sound.length ? sound[at + i] * window[i] : 0;
            }
            turn(a, b, false);
            double[] before = rung[turn % late];
            for (int k = 0; k < rings.length; k++) {
                double power = a[k] * a[k] + b[k] * b[k];
                rings[k] = Math.max(rings[k] * fall, before[k] * Math.pow(fall, late));
                before[k] = power;
                double gain = Math.max(0.06, 1 - Math.sqrt(rings[k] * 0.8 / (power + 1.0E-15)));
                a[k] *= gain;
                b[k] *= gain;
                if (k > 0 && k < GRAIN / 2) {
                    a[GRAIN - k] *= gain;
                    b[GRAIN - k] *= gain;
                }
            }
            turn(a, b, true);
            for (int i = 0; i < GRAIN; i++) {
                if (at + i >= 0 && at + i < sound.length) {
                    out[at + i] += a[i] / GRAIN * window[i] / 2;
                }
            }
        }
        return out;
    }

    static int quietest(double[] sound, int length) {
        double least = Double.MAX_VALUE;
        int best = 0;
        for (int from = 0; from + length < sound.length; from += GRAIN) {
            double sum = 0;
            int still = 0;
            for (int i = 0; i < length; i++) {
                double value = Math.abs(sound[from + i]);
                sum += value;
                still += value < 1.0E-5 ? 1 : 0;
            }
            if (still < length / 5 && sum < least) {
                least = sum;
                best = from;
            }
        }
        return best;
    }

    static double[] bend(double[] sound, double... track) {
        List<Double> out = new ArrayList<>();
        double at = 0;
        while (at < sound.length - 3) {
            int i = (int) at;
            double u = at - i;
            double before = i > 0 ? sound[i - 1] : 0;
            double a = sound[i];
            double b = sound[i + 1];
            double after = sound[i + 2];
            out.add(a + 0.5 * u * (b - before + u * (2 * before - 5 * a + 4 * b - after + u * (3 * (a - b) + after - before))));
            double place = at / sound.length * (track.length - 1);
            int step = Math.min((int) place, track.length - 2);
            at += track.length == 1 ? track[0] : track[step] + (track[step + 1] - track[step]) * (place - step);
        }
        return out.stream().mapToDouble(Double::doubleValue).toArray();
    }

    static double[] stretch(double[] sound, double times) {
        int hop = GRAIN / 2;
        double[] out = new double[(int) (sound.length * times) + GRAIN];
        int took = 0;
        for (int put = 0; put + GRAIN < out.length; put += hop) {
            int wanted = (int) (put / times);
            int best = Math.min(wanted, sound.length - GRAIN - 1);
            if (best < 0) {
                break;
            }
            if (put > 0) {
                double most = -Double.MAX_VALUE;
                int middle = best;
                for (int shift = -700; shift <= 700; shift += 4) {
                    int from = middle + shift;
                    if (from < 0 || from + GRAIN >= sound.length || took + hop + hop >= sound.length) {
                        continue;
                    }
                    double same = 0;
                    double size = 1.0E-9;
                    for (int i = 0; i < hop; i += 4) {
                        same += sound[took + hop + i] * sound[from + i];
                        size += sound[from + i] * sound[from + i];
                    }
                    same /= Math.sqrt(size);
                    if (same > most) {
                        most = same;
                        best = from;
                    }
                }
            }
            for (int i = 0; i < GRAIN; i++) {
                out[put + i] += sound[best + i] * (0.5 - 0.5 * Math.cos(2 * Math.PI * (i + 0.5) / GRAIN));
            }
            took = best;
        }
        return Arrays.copyOf(out, (int) (sound.length * times));
    }

    private static double pitch(double[] sound) {
        double[] found = new double[sound.length / GRAIN + 1];
        int count = 0;
        for (int from = 0; from + GRAIN * 2 < sound.length; from += GRAIN) {
            double size = 0;
            for (int i = 0; i < GRAIN; i++) {
                size += sound[from + i] * sound[from + i];
            }
            if (size / GRAIN < 0.002) {
                continue;
            }
            double most = 0;
            int best = 0;
            for (int lag = RATE / 1100; lag < RATE / 180; lag++) {
                double same = 0;
                double other = 0;
                for (int i = 0; i < GRAIN; i += 2) {
                    same += sound[from + i] * sound[from + i + lag];
                    other += sound[from + i + lag] * sound[from + i + lag];
                }
                same = same * 2 / Math.sqrt(size * other * 2 + 1.0E-12);
                if (same > most * 1.06) {
                    most = same;
                    best = lag;
                }
            }
            if (most > 0.6) {
                found[count++] = (double) RATE / best;
            }
        }
        if (count == 0) {
            return 0;
        }
        double[] sorted = Arrays.copyOf(found, count);
        Arrays.sort(sorted);
        return sorted[count / 2];
    }

    private static double[] tuned(double[] sound, double[] to) {
        double here = pitch(sound);
        double there = pitch(to);
        if (here == 0 || there == 0) {
            return sound;
        }
        double ratio = there / here;
        while (ratio > 1.45) {
            ratio /= 2;
        }
        while (ratio < 0.7) {
            ratio *= 2;
        }
        return bend(sound, ratio);
    }

    static double[] mix(double[] into, double[] what, double seconds, double loud) {
        int from = (int) (seconds * RATE);
        double[] out = Arrays.copyOf(into, Math.max(into.length, from + what.length));
        for (int i = 0; i < what.length; i++) {
            out[from + i] += what[i] * loud;
        }
        return out;
    }

    static double[] far(double[] dry, double share, double tail) {
        double[] wet = new double[dry.length + (int) (tail * RATE)];
        for (int comb : new int[]{1557, 1617, 1491, 1422, 1277, 1356, 1188, 1116}) {
            double[] line = new double[comb];
            double dull = 0;
            double back = Math.pow(10, -3.0 * comb / RATE / tail);
            for (int i = 0; i < wet.length; i++) {
                double held = line[i % comb];
                dull += (held - dull) * 0.5;
                line[i % comb] = (i < dry.length ? dry[i] : 0) + dull * back;
                wet[i] += held / 8;
            }
        }
        for (int hold : new int[]{225, 556, 441, 341}) {
            double[] line = new double[hold];
            for (int i = 0; i < wet.length; i++) {
                double held = line[i % hold];
                double x = wet[i];
                line[i % hold] = x + held * 0.5;
                wet[i] = held - x * 0.5;
            }
        }
        for (int i = 0; i < wet.length; i++) {
            wet[i] = wet[i] * share * 2 + (i < dry.length ? dry[i] : 0);
        }
        return wet;
    }

    static double[] trim(double[] sound) {
        double heard = Arrays.stream(sound).map(Math::abs).max().orElse(1) * 0.012;
        int from = 0;
        int to = sound.length;
        while (from < to - 1 && Math.abs(sound[from]) < heard) {
            from++;
        }
        while (to > from + 1 && Math.abs(sound[to - 1]) < heard) {
            to--;
        }
        return Arrays.copyOfRange(sound, Math.max(0, from - RATE / 200), Math.min(sound.length, to + RATE / 20));
    }

    private void write(String name, double[] sound, double loudest) throws IOException {
        double[] out = fade(trim(sound), 0.004, 0.06);
        double most = Arrays.stream(out).map(Math::abs).max().orElse(1);
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.tanh(out[i] / most * 1.3) / Math.tanh(1.3) * loudest;
        }
        Path file = folder.resolve(name + ".ogg");
        Files.createDirectories(file.getParent());
        Files.write(file, Ogg.encode(out, RATE, 1));
    }

    private void murmurs() throws IOException {
        double[] whole = wav(Files.readAllBytes(recordings.resolve(MUMBLE + ".wav")));
        int step = RATE / 100;
        List<double[]> phrases = new ArrayList<>();
        int quiet = 0;
        int from = -1;
        for (int i = 0; i + step < 17.2 * RATE; i += step) {
            double most = 0;
            for (int k = 0; k < step; k++) {
                most = Math.max(most, Math.abs(whole[i + k]));
            }
            quiet = most < 0.02 ? quiet + 1 : 0;
            if (from < 0 && quiet == 0) {
                from = i;
            }
            double lasts = from < 0 ? 0 : (i - from) / (double) RATE;
            if (from >= 0 && quiet >= 4 && lasts > 1.1 || lasts > 2.6) {
                phrases.add(new double[]{Math.max(0, from / (double) RATE - 0.02), i / (double) RATE});
                from = -1;
            }
        }
        double[] tones = {0.86, 0.94, 0.8, 1.02, 0.9};
        for (int i = 0; i < phrases.size(); i++) {
            double tone = tones[i % tones.length];
            double[] phrase = bend(cut(MUMBLE, phrases.get(i)[0], phrases.get(i)[1]), tone, tone * 1.04, tone * 0.95);
            write("murmur" + (i + 1), low(phrase, 6500), 0.55);
        }
        System.out.println("murmurs " + phrases.size());
    }

    private double[] fox(double from, double to, double... tone) throws IOException {
        double[] scream = cut(FOX, from, to);
        return mix(level(bend(scream, tone)), level(bend(stretch(scream, 0.55), Arrays.stream(tone).map(t -> t * 0.52).toArray())), 0.01, 0.4);
    }

    private void screams() throws IOException {
        write("scream1", far(fox(5.4, 7.2, 0.82, 0.9, 0.78), 0.34, 1.3), 0.92);
        write("scream2", far(mix(fox(11.2, 13.1, 0.88, 0.8), level(tuned(cut(COYOTES, 18.0, 21.8), fox(11.2, 13.1, 0.88, 0.8))), 0.9, 0.35), 0.34, 1.3), 0.92);
        write("scream3", far(mix(fox(17.2, 18.0, 0.78, 0.86, 0.7), bend(cut(YELL, 0, 1.2), 0.72, 0.6), 0.35, 0.6), 0.32, 1.2), 0.92);
        write("scream4", far(fox(14.2, 15.9, 0.92, 0.84, 0.76), 0.34, 1.3), 0.92);
        write("scream5", far(mix(bend(cut(SIREN, 5.5, 9.0), 1.25, 1.1), fox(29.2, 30.0, 0.8, 0.88), 1.2, 0.8), 0.3, 1.2), 0.92);
    }

    private void notices() throws IOException {
        double[][] screams = {{5.4, 6.3}, {11.2, 11.95}, {17.2, 18.0}, {29.2, 30.0}};
        for (int i = 0; i < screams.length; i++) {
            double[] scream = fox(screams[i][0], screams[i][1], 0.72, 0.95, 0.88, 0.74);
            double[] howl = level(tuned(cut(HUSKY, 18.7, 20.75), scream));
            double[] whole = mix(scream, fade(howl, 0.3, 0.5), scream.length / (double) RATE - 0.3, 0.5);
            write("notice" + (i + 1), far(whole, 0.16, 0.8), 0.95);
        }
    }

    private void throats() throws IOException {
        write("snarl1", bend(cut(GHOUL, 0.12, 1.65), 0.9, 1.0, 0.85), 0.9);
        write("snarl2", bend(cut(SCARECROW, 0.1, 1.15), 0.8, 0.88, 0.72), 0.9);
        write("attack1", bend(cut(GHOUL, 0.15, 1.0), 1.1, 1.25, 1.0), 0.95);
        write("attack2", mix(bend(cut(SCARECROW, 0.12, 1.1), 1.05, 1.15, 0.95), fox(23.3, 23.9, 0.8, 0.7), 0.05, 0.6), 0.95);
        write("hurt1", bend(cut(FOX, 7.75, 8.35), 0.78, 0.9, 0.7), 0.9);
        write("hurt2", bend(cut(FOX, 25.0, 25.6), 0.86, 0.72), 0.9);
        write("hurt3", bend(cut(FOX, 23.3, 23.9), 0.82, 0.68), 0.9);
        write("death1", far(mix(fox(21.2, 21.9, 0.86, 0.6), bend(cut(GHOUL, 0.12, 2.3), 0.8, 0.55), 0.4, 0.8), 0.12, 0.5), 0.9);
        write("death2", far(mix(fox(19.3, 19.9, 0.8, 0.62), bend(cut(SCARECROW, 0.1, 1.25), 0.7, 0.45), 0.35, 0.8), 0.12, 0.5), 0.9);
        write("noncommercial/growl1", stretch(cut(BEAST, 0.7, 1.75), 1.35), 0.9);
        write("noncommercial/growl2", bend(cut(BEAST, 0.7, 1.75), 0.82, 0.9, 0.78), 0.9);
        write("noncommercial/growl3", stretch(bend(cut(BEAST, 0.72, 1.75), 1.12, 1.2, 1.05), 1.3), 0.9);
        write("noncommercial/howl1", bend(cut(HOWL, 1.45, 5.95), 1.12, 1.02, 1.0), 0.88);
        write("noncommercial/howl2", bend(cut(HOWL, 6.18, 8.85), 1.2, 1.1, 1.0), 0.88);
    }

    public static void main(String[] args) throws IOException {
        Blend blend = new Blend(Path.of(args[0]), Path.of(args[1]));
        blend.murmurs();
        blend.screams();
        blend.notices();
        blend.throats();
    }
}
