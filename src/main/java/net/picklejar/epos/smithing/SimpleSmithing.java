package net.picklejar.epos.smithing;

import net.picklejar.epos.settings.Features;

/** The casual way at the anvil and the bench: the same work in half the blows. */
final class SimpleSmithing {
    private SimpleSmithing() {
    }

    static boolean on() {
        return Features.on(Features.Feature.SIMPLE_SMITHING);
    }

    static float blows(float usual) {
        return on() ? Math.max(1, usual / 2) : usual;
    }

    static Target.Spec target(Target.Spec usual) {
        return on() ? new Target.Spec((usual.points() + 1) / 2, usual.radius(), usual.slack()) : usual;
    }
}
