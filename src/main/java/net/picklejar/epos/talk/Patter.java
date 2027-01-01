package net.picklejar.epos.talk;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public record Patter(int[] shownAt, List<Beat> beats) {
    private static final float LETTER = 30;
    private static final float BREATH = 150;
    private static final float STOP = 300;
    private static final float BETWEEN = 68;

    public record Beat(int at, float pitch, float loud) {
    }

    public static Patter of(String text, Manner manner, Random random) {
        int[] shownAt = new int[text.length()];
        List<Beat> beats = new ArrayList<>();
        float at = 0;
        float last = -BETWEEN;
        int start = 0;
        int end = -1;
        for (int i = 0; i < text.length(); i++) {
            char letter = text.charAt(i);
            if (i > end) {
                start = i;
                end = sentence(text, i);
            }
            shownAt[i] = Math.round(at);
            if (Character.isLetterOrDigit(letter) && at - last >= BETWEEN / manner.tempo()) {
                beats.add(new Beat(Math.round(at), tone((float) (i - start) / Math.max(1, end - start), text.charAt(end), manner, random),
                        manner.loud() * (text.charAt(end) == '!' ? 1.3F : 1)));
                last = at;
            }
            at += (LETTER + pause(text, i)) / manner.tempo();
        }
        return new Patter(shownAt, List.copyOf(beats));
    }

    private static float tone(float along, char end, Manner manner, Random random) {
        float turn = switch (end) {
            case '?' -> 0.97F + 0.25F * along * along;
            case '!' -> 1.12F;
            default -> 1.04F - 0.1F * along;
        };
        return manner.pitch() * turn * (1 + (random.nextFloat() - 0.5F) * 0.12F * manner.lively());
    }

    private static int sentence(String text, int from) {
        for (int i = from; i < text.length(); i++) {
            if (stops(text.charAt(i)) && (i + 1 == text.length() || !stops(text.charAt(i + 1)))) {
                return i;
            }
        }
        return text.length() - 1;
    }

    private static boolean stops(char letter) {
        return letter == '.' || letter == '!' || letter == '?' || letter == '…';
    }

    private static float pause(String text, int i) {
        if (i + 1 >= text.length() || text.charAt(i + 1) != ' ') {
            return 0;
        }
        return stops(text.charAt(i)) ? STOP : ",;:—".indexOf(text.charAt(i)) >= 0 ? BREATH : 0;
    }

    public int shown(long passed) {
        int count = 0;
        while (count < shownAt.length && shownAt[count] <= passed) {
            count++;
        }
        return count;
    }

    public int length() {
        return shownAt.length == 0 ? 0 : shownAt[shownAt.length - 1];
    }
}
