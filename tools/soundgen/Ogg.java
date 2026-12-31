import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

final class Ogg {
    private static final int BLOCK = 1024;
    private static final int HALF = BLOCK / 2;
    private static final int LOG = 10;
    private static final int PART = 16;
    private static final int[] POSTS = {4, 8, 12, 16, 20, 24, 28, 33, 38, 44, 50, 57, 65, 74, 84, 95, 107, 120, 135, 152, 171, 192, 215, 240, 268,
            298, 330, 364, 398, 432, 466, 490};
    private static final int[] REACH = {0, 1, 2, 4, 8, 16};
    private static final int[] WIDTH = {0, 4, 4, 2, 2, 2};
    private static final int WIDE = 33;
    private static final int FLOOR_BOOK = 0;
    private static final int CLASS_BOOK = 1;
    private static final double[] TABLE = new double[256];
    private static final double[] WINDOW = new double[BLOCK];
    private static final double[] COS = new double[BLOCK * 4];

    static {
        for (int i = 0; i < 256; i++) {
            TABLE[i] = 1.0649863e-07 * Math.exp(i * Math.log(1 / 1.0649863e-07) / 255);
        }
        for (int i = 0; i < BLOCK; i++) {
            double s = Math.sin((i + 0.5) / BLOCK * Math.PI);
            WINDOW[i] = Math.sin(Math.PI / 2 * s * s);
        }
        for (int i = 0; i < COS.length; i++) {
            COS[i] = Math.cos(i * Math.PI / (2 * BLOCK));
        }
    }

    private static final class Bits {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int now;
        private int at;

        void put(long value, int count) {
            for (int i = 0; i < count; i++) {
                now |= (int) (value >>> i & 1) << at;
                if (++at == 8) {
                    out.write(now);
                    now = 0;
                    at = 0;
                }
            }
        }

        void name(int kind) {
            put(kind, 8);
            for (char c : "vorbis".toCharArray()) {
                put(c, 8);
            }
        }

        byte[] done() {
            if (at > 0) {
                out.write(now);
                now = 0;
                at = 0;
            }
            return out.toByteArray();
        }
    }

    private static final class Book {
        final int dimensions;
        final int entries;
        final int reach;
        final int step;
        final long[] seen;
        int[] lengths;
        int[] words;

        Book(int dimensions, int entries, int reach, int step) {
            this.dimensions = dimensions;
            this.entries = entries;
            this.reach = reach;
            this.step = step;
            this.seen = new long[entries];
        }

        void settle() {
            record Node(long weight, int leaf, Node a, Node b) {
            }
            PriorityQueue<Node> queue = new PriorityQueue<>((x, y) -> Long.compare(x.weight, y.weight));
            for (int i = 0; i < entries; i++) {
                queue.add(new Node(seen[i] * 64 + 1, i, null, null));
            }
            while (queue.size() > 1) {
                Node a = queue.poll();
                Node b = queue.poll();
                queue.add(new Node(a.weight + b.weight, -1, a, b));
            }
            lengths = new int[entries];
            record Step(Node node, int depth) {
            }
            List<Step> stack = new ArrayList<>(List.of(new Step(queue.poll(), 0)));
            while (!stack.isEmpty()) {
                Step step = stack.removeLast();
                if (step.node.leaf >= 0) {
                    lengths[step.node.leaf] = Math.max(1, step.depth);
                } else {
                    stack.add(new Step(step.node.a, step.depth + 1));
                    stack.add(new Step(step.node.b, step.depth + 1));
                }
            }
            words = new int[entries];
            long[] marker = new long[34];
            for (int i = 0; i < entries; i++) {
                int length = lengths[i];
                long entry = marker[length];
                words[i] = (int) entry;
                for (int j = length; j > 0; j--) {
                    if ((marker[j] & 1) != 0) {
                        marker[j] = j == 1 ? marker[1] + 1 : marker[j - 1] << 1;
                        break;
                    }
                    marker[j]++;
                }
                for (int j = length + 1; j < 33; j++) {
                    if (marker[j] >>> 1 != entry) {
                        break;
                    }
                    entry = marker[j];
                    marker[j] = marker[j - 1] << 1;
                }
            }
        }

        void code(Bits bits, int entry) {
            if (bits == null) {
                seen[entry]++;
                return;
            }
            for (int i = lengths[entry] - 1; i >= 0; i--) {
                bits.put(words[entry] >>> i & 1, 1);
            }
        }

        void describe(Bits bits) {
            bits.put(0x564342, 24);
            bits.put(dimensions, 16);
            bits.put(entries, 24);
            bits.put(0, 2);
            for (int length : lengths) {
                bits.put(length - 1, 5);
            }
            if (reach == 0) {
                bits.put(0, 4);
                return;
            }
            bits.put(1, 4);
            bits.put(pack(-reach * step), 32);
            bits.put(pack(step), 32);
            bits.put(5, 4);
            bits.put(0, 1);
            for (int i = 0; i <= 2 * reach; i++) {
                bits.put(i, 6);
            }
        }

        private static long pack(int value) {
            return (value < 0 ? 0x80000000L : 0) | 788L << 21 | Math.abs(value);
        }
    }

    private final Book[] books = new Book[2 + REACH.length];
    private final int[] posts = new int[POSTS.length + 2];
    private final int[] order;

    private Ogg() {
        posts[1] = HALF;
        System.arraycopy(POSTS, 0, posts, 2, POSTS.length);
        order = java.util.stream.IntStream.range(0, posts.length).boxed().sorted((a, b) -> posts[a] - posts[b]).mapToInt(Integer::intValue).toArray();
        books[FLOOR_BOOK] = new Book(1, 256, 0, 0);
        books[CLASS_BOOK] = new Book(1, REACH.length + 1, 0, 0);
        for (int i = 1; i < REACH.length; i++) {
            books[1 + i] = new Book(WIDTH[i], (int) Math.pow(2 * REACH[i] + 1, WIDTH[i]), REACH[i], 1);
        }
        books[1 + REACH.length] = new Book(1, 2 * 31 + 1, 31, WIDE);
    }

    static byte[] encode(double[] sound, int rate, double quality) {
        Ogg ogg = new Ogg();
        int frames = (sound.length + HALF - 1) / HALF + 1;
        int[][] heights = new int[frames][];
        int[][] values = new int[frames][];
        for (int i = 0; i < frames; i++) {
            double[] spectrum = transform(sound, (i - 1) * HALF);
            heights[i] = ogg.floor(spectrum, quality);
            double[] curve = heights[i] == null ? null : ogg.curve(heights[i]);
            values[i] = new int[HALF];
            for (int k = 0; k < HALF && curve != null; k++) {
                double ratio = spectrum[k] / curve[k];
                values[i][k] = Math.clamp(Math.round(Math.signum(ratio) * Math.max(0, Math.abs(ratio) - 0.08)), -900, 900);
            }
            ogg.frame(null, heights[i], values[i]);
        }
        for (Book book : ogg.books) {
            book.settle();
        }
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        int[] page = {0};
        page(file, page, List.of(ident(rate)), 0, 2);
        page(file, page, List.of(comment(), ogg.setup()), 0, 0);
        List<byte[]> packets = new ArrayList<>();
        int size = 0;
        for (int i = 0; i < frames; i++) {
            Bits bits = new Bits();
            ogg.frame(bits, heights[i], values[i]);
            byte[] packet = bits.done();
            packets.add(packet);
            size += packet.length / 255 + 1;
            boolean last = i == frames - 1;
            if (size > 120 || last) {
                page(file, page, packets, last ? sound.length : (long) i * HALF, last ? 4 : 0);
                packets.clear();
                size = 0;
            }
        }
        return file.toByteArray();
    }

    private static double[] transform(double[] sound, int from) {
        double[] windowed = new double[BLOCK];
        for (int i = 0; i < BLOCK; i++) {
            int at = from + i;
            windowed[i] = at < 0 || at >= sound.length ? 0 : sound[at] * WINDOW[i];
        }
        double[] spectrum = new double[HALF];
        int wrap = COS.length;
        for (int k = 0; k < HALF; k++) {
            double sum = 0;
            int step = 2 * (2 * k + 1);
            int phase = (1 + HALF) * (2 * k + 1) % wrap;
            for (int i = 0; i < BLOCK; i++) {
                sum += windowed[i] * COS[phase];
                phase += step;
                if (phase >= wrap) {
                    phase %= wrap;
                }
            }
            spectrum[k] = sum * 4 / BLOCK;
        }
        return spectrum;
    }

    private int[] floor(double[] spectrum, double quality) {
        double most = 0;
        for (double value : spectrum) {
            most = Math.max(most, Math.abs(value));
        }
        if (most < 1.0E-5) {
            return null;
        }
        int[] height = new int[posts.length];
        for (int p = 0; p < posts.length; p++) {
            int at = posts[p];
            int reach = Math.max(3, at / 10);
            double energy = 0;
            double peak = 0;
            int count = 0;
            for (int k = Math.max(0, at - reach); k < Math.min(HALF, at + reach + 1); k++) {
                energy += spectrum[k] * spectrum[k];
                peak = Math.max(peak, Math.abs(spectrum[k]));
                count++;
            }
            double level = Math.sqrt(energy / Math.max(1, count)) * 0.7 + peak * 0.15;
            double fine = quality * (at < 60 ? 5 : at < 180 ? 3.2 : 1.9);
            double wanted = Math.max(level / fine, Math.max(most / 4000, 2.0E-6));
            height[p] = Math.clamp(Math.round(Math.log(wanted / TABLE[0]) / Math.log(1 / TABLE[0]) * 255), 0, 255);
        }
        return height;
    }

    private int[] neighbours(int p) {
        int low = 0;
        int high = 1;
        for (int i = 0; i < p; i++) {
            if (posts[i] < posts[p] && posts[i] > posts[low]) {
                low = i;
            }
            if (posts[i] > posts[p] && posts[i] < posts[high]) {
                high = i;
            }
        }
        return new int[]{low, high};
    }

    private static int point(int x0, int y0, int x1, int y1, int x) {
        int rise = y1 - y0;
        int off = Math.abs(rise) * (x - x0) / (x1 - x0);
        return rise < 0 ? y0 - off : y0 + off;
    }

    private double[] curve(int[] height) {
        double[] curve = new double[HALF];
        boolean[] used = new boolean[posts.length];
        used[0] = true;
        used[1] = true;
        for (int p = 2; p < posts.length; p++) {
            int[] by = neighbours(p);
            if (height[p] != point(posts[by[0]], height[by[0]], posts[by[1]], height[by[1]], posts[p])) {
                used[by[0]] = true;
                used[by[1]] = true;
                used[p] = true;
            }
        }
        int before = 0;
        for (int i = 1; i < order.length; i++) {
            int next = order[i];
            if (!used[next]) {
                continue;
            }
            line(curve, posts[before], height[before], posts[next], height[next]);
            before = next;
        }
        return curve;
    }

    private static void line(double[] curve, int x0, int y0, int x1, int y1) {
        int rise = y1 - y0;
        int run = x1 - x0;
        int base = rise / run;
        int step = rise < 0 ? base - 1 : base + 1;
        int left = Math.abs(rise) - Math.abs(base) * run;
        int y = y0;
        int error = 0;
        for (int x = x0; x < x1; x++) {
            if (x > x0) {
                error += left;
                if (error >= run) {
                    error -= run;
                    y += step;
                } else {
                    y += base;
                }
            }
            if (x < curve.length) {
                curve[x] = TABLE[y];
            }
        }
    }

    private void frame(Bits bits, int[] height, int[] values) {
        if (bits != null) {
            bits.put(0, 1);
            bits.put(height == null ? 0 : 1, 1);
        }
        if (height == null) {
            return;
        }
        if (bits != null) {
            bits.put(height[0], 8);
            bits.put(height[1], 8);
        }
        for (int p = 2; p < posts.length; p++) {
            int[] by = neighbours(p);
            int guess = point(posts[by[0]], height[by[0]], posts[by[1]], height[by[1]], posts[p]);
            int above = 256 - guess;
            int room = Math.min(above, guess) * 2;
            int off = height[p] - guess;
            int coded = off > 0 ? 2 * off : -2 * off - 1;
            if (off == 0) {
                coded = 0;
            } else if (coded >= room) {
                coded = above > guess ? off + guess : -off + above - 1;
            }
            books[FLOOR_BOOK].code(bits, coded);
        }
        int parts = HALF / PART;
        int[] kinds = new int[parts];
        for (int part = 0; part < parts; part++) {
            int most = 0;
            for (int i = 0; i < PART; i++) {
                most = Math.max(most, Math.abs(values[part * PART + i]));
            }
            int kind = 0;
            while (kind < REACH.length && REACH[kind] < most) {
                kind++;
            }
            kinds[part] = kind;
            books[CLASS_BOOK].code(bits, kind);
            if (kind == REACH.length) {
                for (int i = 0; i < PART; i++) {
                    books[1 + REACH.length].code(bits, coarse(values[part * PART + i]) + 31);
                }
            } else if (kind > 0) {
                vectors(bits, kind, values, part, false);
            }
        }
        for (int part = 0; part < parts; part++) {
            if (kinds[part] == REACH.length) {
                vectors(bits, REACH.length - 1, values, part, true);
            }
        }
    }

    private static int coarse(int value) {
        return Math.floorDiv(value + WIDE / 2, WIDE);
    }

    private void vectors(Bits bits, int kind, int[] values, int part, boolean rest) {
        Book book = books[1 + kind];
        for (int i = 0; i < PART; i += book.dimensions) {
            int entry = 0;
            int scale = 1;
            for (int d = 0; d < book.dimensions; d++) {
                int value = values[part * PART + i + d];
                entry += ((rest ? value - coarse(value) * WIDE : value) + book.reach) * scale;
                scale *= 2 * book.reach + 1;
            }
            book.code(bits, entry);
        }
    }

    private static byte[] ident(int rate) {
        Bits bits = new Bits();
        bits.name(1);
        bits.put(0, 32);
        bits.put(1, 8);
        bits.put(rate, 32);
        bits.put(0, 32);
        bits.put(0, 32);
        bits.put(0, 32);
        bits.put(LOG, 4);
        bits.put(LOG, 4);
        bits.put(1, 1);
        return bits.done();
    }

    private static byte[] comment() {
        Bits bits = new Bits();
        bits.name(3);
        String maker = "epos";
        bits.put(maker.length(), 32);
        for (char c : maker.toCharArray()) {
            bits.put(c, 8);
        }
        bits.put(0, 32);
        bits.put(1, 1);
        return bits.done();
    }

    private byte[] setup() {
        Bits bits = new Bits();
        bits.name(5);
        int count = books.length;
        bits.put(count - 1, 8);
        for (int i = 0; i < count; i++) {
            books[i].describe(bits);
        }
        bits.put(0, 6);
        bits.put(0, 16);
        bits.put(0, 6);
        bits.put(1, 16);
        bits.put(POSTS.length / 8, 5);
        for (int i = 0; i < POSTS.length / 8; i++) {
            bits.put(0, 4);
        }
        bits.put(7, 3);
        bits.put(0, 2);
        bits.put(FLOOR_BOOK + 1, 8);
        bits.put(0, 2);
        bits.put(LOG - 1, 4);
        for (int post : POSTS) {
            bits.put(post, LOG - 1);
        }
        bits.put(0, 6);
        bits.put(1, 16);
        bits.put(0, 24);
        bits.put(HALF, 24);
        bits.put(PART - 1, 24);
        bits.put(REACH.length, 6);
        bits.put(CLASS_BOOK, 8);
        for (int kind = 0; kind <= REACH.length; kind++) {
            bits.put(kind == 0 ? 0 : kind == REACH.length ? 3 : 1, 3);
            bits.put(0, 1);
        }
        for (int kind = 1; kind <= REACH.length; kind++) {
            bits.put(1 + kind, 8);
            if (kind == REACH.length) {
                bits.put(REACH.length, 8);
            }
        }
        bits.put(0, 6);
        bits.put(0, 16);
        bits.put(0, 1);
        bits.put(0, 1);
        bits.put(0, 2);
        bits.put(0, 8);
        bits.put(0, 8);
        bits.put(0, 8);
        bits.put(0, 6);
        bits.put(0, 1);
        bits.put(0, 16);
        bits.put(0, 16);
        bits.put(0, 8);
        bits.put(1, 1);
        return bits.done();
    }

    private static void page(ByteArrayOutputStream file, int[] number, List<byte[]> packets, long samples, int flags) {
        ByteArrayOutputStream lacing = new ByteArrayOutputStream();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (byte[] packet : packets) {
            for (int left = packet.length; ; left -= 255) {
                lacing.write(Math.min(255, left));
                if (left < 255) {
                    break;
                }
            }
            body.writeBytes(packet);
        }
        Bits bits = new Bits();
        for (char c : "OggS".toCharArray()) {
            bits.put(c, 8);
        }
        bits.put(0, 8);
        bits.put(flags, 8);
        bits.put(samples, 64);
        bits.put(0x494146, 32);
        bits.put(number[0]++, 32);
        bits.put(0, 32);
        bits.put(lacing.size(), 8);
        byte[] head = bits.done();
        byte[] all = Arrays.copyOf(head, head.length + lacing.size() + body.size());
        System.arraycopy(lacing.toByteArray(), 0, all, head.length, lacing.size());
        System.arraycopy(body.toByteArray(), 0, all, head.length + lacing.size(), body.size());
        int sum = 0;
        for (byte b : all) {
            sum ^= (b & 255) << 24;
            for (int i = 0; i < 8; i++) {
                sum = sum < 0 ? sum << 1 ^ 0x04c11db7 : sum << 1;
            }
        }
        for (int i = 0; i < 4; i++) {
            all[22 + i] = (byte) (sum >>> 8 * i);
        }
        file.writeBytes(all);
    }
}
