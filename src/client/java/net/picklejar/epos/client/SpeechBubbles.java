package net.picklejar.epos.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.picklejar.epos.Epos;
import net.picklejar.epos.api.EposEvents;
import net.picklejar.epos.network.SpeechS2C;

public final class SpeechBubbles {
    private static final ContextKey<Bubble> BUBBLE = new ContextKey<>(Identifier.fromNamespaceAndPath(Epos.MODID, "speech"));
    private static final int WIDTH = 150;
    private static final int LINE = 10;
    private static final int SHORTEST = 40;
    private static final int LONGEST = 160;
    private static final double SEEN_WITHIN = 24 * 24;
    private static final Map<Integer, Spoken> SPOKEN = new HashMap<>();

    private record Spoken(List<Component> lines, long until) {
    }

    private record Bubble(List<Component> lines, Vec3 place) {
    }

    private SpeechBubbles() {
    }

    public static void receive(SpeechS2C packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || TalkView.with(packet.speaker()) || !(mc.level.getEntity(packet.speaker()) instanceof LivingEntity speaker)) {
            return;
        }
        Voices.speak(speaker, packet.words().getString());
        int ticks = Math.clamp(SHORTEST + packet.words().getString().length(), SHORTEST, LONGEST);
        var event = NeoForge.EVENT_BUS.post(new EposEvents.SpeechShown(speaker, packet.words(), ticks));
        if (!event.isCanceled() && ClientSettings.speechBubbles) {
            long now = mc.level.getGameTime();
            SPOKEN.values().removeIf(old -> old.until() < now);
            SPOKEN.put(speaker.getId(), new Spoken(mc.font.getSplitter().splitLines(packet.words(), WIDTH, Style.EMPTY).stream()
                    .map(FormattedText::getString).map(text -> (Component) Component.literal(text)).toList(), now + ticks));
        }
    }

    public static void clear() {
        SPOKEN.clear();
    }

    public static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new com.google.common.reflect.TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() { },
                (entity, state) -> {
                    Spoken spoken = SPOKEN.get(entity.getId());
                    Vec3 place = spoken == null || TalkView.with(entity.getId()) || spoken.until() < entity.level().getGameTime() ? null
                            : entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot());
                    state.setRenderData(BUBBLE, place == null ? null : new Bubble(spoken.lines(), place));
                });
    }

    public static void onRender(RenderLivingEvent.Post<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Bubble bubble = state.getRenderData(BUBBLE);
        if (bubble == null || state.distanceToCameraSq > SEEN_WITHIN) {
            return;
        }
        var camera = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        int row = -LINE * (bubble.lines().size() - 1) - (state.nameTag == null ? 0 : LINE + 2);
        for (Component line : bubble.lines()) {
            event.getSubmitNodeCollector().submitNameTag(event.getPoseStack(), bubble.place(), row, line, !state.isDiscrete, state.lightCoords,
                    state.distanceToCameraSq, camera);
            row += LINE;
        }
    }
}
