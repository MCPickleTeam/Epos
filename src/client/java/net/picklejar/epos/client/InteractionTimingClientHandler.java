package net.picklejar.epos.client;

import net.picklejar.epos.network.TimingHooks;

public final class InteractionTimingClientHandler {
    private InteractionTimingClientHandler() {
    }

    public static void install() {
        TimingHooks.onConfirmStart = InteractionProgressBarRenderer::onConfirmStart;
        TimingHooks.onConfirmCancel = () -> InteractionProgressBarRenderer.cancelClient("server_cancelled");
        TimingHooks.onConfirmComplete = InteractionProgressBarRenderer::onConfirmComplete;
    }
}
