package net.picklejar.ignemadferrum.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.ignemadferrum.network.CancelInteractionC2S;
import net.picklejar.ignemadferrum.client.anim.GatherPose;
import net.picklejar.ignemadferrum.network.GatherS2C;
import net.picklejar.ignemadferrum.timing.InteractionTimer;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.InteractionContextFactory;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class InteractionProgressBarRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger(InteractionProgressBarRenderer.class);

    private static boolean clientActive = false;
    private static BlockPos clientTargetPos = null;
    private static long clientStartTick = 0;
    private static int clientDuration = 0;
    
    private static boolean clientMountActive = false;
    
    private static long cancelFlashStart = 0;
    private static final int CANCEL_FLASH_DURATION = 15;

    private static final int CONFIRM_TIMEOUT_TICKS = 20;
    private static long clientWaitStartTick = 0;
    private static TimerClass clientWork;
    private static int clientRest;
    private static int clientRestLength;
    private static long clientRestsUntil;
    private static long clientUnconfirmedUntil;
    private static boolean clientGathered;

    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && (clientActive || clientGathered || resting() && timed(event.getHand()))) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        InteractionContext context = InteractionContextFactory.forBlockClick(
                player, event.getHand(), event.getItemStack(),
                event.getPos(), event.getHitVec());

        if (context == null) {
            return;
        }

        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            LOGGER.debug("[Client] RightClickBlock: {} — no timer binding, vanilla",
                    BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()));
            return;
        }

        if (resolution.work() == 0) {
            rest(resolution.ticks());
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        begin(resolution, event.getPos(), event.getPos());
    }

    private static long clock() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? 0 : player.tickCount;
    }

    private static boolean timed(InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!InteractionProgressRenderer.isEnabled() || InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return false;
        }
        InteractionContext context = switch (mc.hitResult) {
            case BlockHitResult hit when hit.getType() == HitResult.Type.BLOCK ->
                    InteractionContextFactory.forBlockClick(player, hand, player.getItemInHand(hand), hit.getBlockPos(), hit);
            case EntityHitResult hit -> InteractionContextFactory.forEntityClick(player, hand, player.getItemInHand(hand), hit.getEntity());
            case null, default -> null;
        };
        return context != null && TimerResolver.instance().resolve(context) != null;
    }

    private static boolean resting() {
        return awaits(clientRestsUntil, clientRestLength);
    }

    private static boolean awaits(long until, int most) {
        long left = until - clock();
        return left > 0 && left <= most;
    }

    private static void rest(int ticks) {
        clientRestLength = ticks;
        clientRestsUntil = clock() + ticks;
    }

    private static void begin(TimerResolver.TimerResolution resolution, BlockPos kept, BlockPos target) {
        LocalPlayer player = Minecraft.getInstance().player;
        long now = clock();
        clientActive = true;
        clientWork = resolution.timerClass();
        clientTargetPos = kept;
        clientDuration = resolution.work();
        clientRest = resolution.rest();
        clientStartTick = now;
        clientUnconfirmedUntil = now + CONFIRM_TIMEOUT_TICKS;
        InteractionProgressRenderer.confirmStart(clientDuration, now);
        int bend = InteractionTimer.bend(player, clientWork, target);
        if (bend != GatherS2C.UPRIGHT) {
            GatherPose.receive(new GatherS2C(player.getId(), bend));
        }
    }

    private static void straighten() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            GatherPose.receive(new GatherS2C(player.getId(), GatherS2C.UPRIGHT));
        }
        clientWork = null;
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getSide().isServer()) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        if (!InteractionProgressRenderer.isEnabled()) {
            return;
        }

        if (InteractionProgressRenderer.isSkipInCreative() && (player.getAbilities().instabuild || player.isSpectator())) {
            return;
        }

        if (clientActive || clientMountActive) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }

        InteractionContext context = InteractionContextFactory.forEntityClick(
                player, event.getHand(), event.getItemStack(),
                event.getTarget());

        TimerResolver resolver = TimerResolver.instance();
        TimerResolver.TimerResolution resolution = resolver.resolve(context);

        if (resolution == null) {
            LOGGER.debug("[Client] EntityInteractSpecific: {} — no timer binding, vanilla",
                    BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()));
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);
        begin(resolution, null, event.getTarget().blockPosition());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (clientMountActive) {
            handleMountTick();
            return;
        }
        clientGathered &= Minecraft.getInstance().options.keyUse.isDown();
        if (!clientActive) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelClient("player_null");
            return;
        }

        long now = clock();
        if (clientUnconfirmedUntil > 0 && now >= clientUnconfirmedUntil) {
            cancelClient("confirm_timeout");
            return;
        }

        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelClient("released_button");
                return;
            }
        }

        HitResult hitResult = mc.hitResult;
        if (clientTargetPos != null) {
            if (hitResult == null || hitResult.getType() != HitResult.Type.BLOCK) {
                cancelClient("changed_target");
                return;
            }
            if (hitResult instanceof BlockHitResult blockHit) {
                if (!blockHit.getBlockPos().equals(clientTargetPos)) {
                    cancelClient("moved_away");
                    return;
                }
            }
        } else {
            if (hitResult == null || hitResult.getType() != HitResult.Type.ENTITY) {
                cancelClient("changed_target");
                return;
            }
        }

        long elapsed = now - clientStartTick;
        if (clientWork != null && clientWork.blow(clientDuration - elapsed, InteractionProgressRenderer.getStrikeTicks())) {
            player.swing(InteractionHand.MAIN_HAND, false);
        }
    }

    private static void handleMountTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            cancelMount("player_null");
            return;
        }

        if (clientStartTick == 0 && clientDuration == 0) {
            long currentTick = clock();
            if (currentTick - clientWaitStartTick >= CONFIRM_TIMEOUT_TICKS) {
                LOGGER.warn("[Client] Mount ConfirmStartS2C timeout after {} ticks — resetting state",
                        CONFIRM_TIMEOUT_TICKS);
                cancelMount("confirm_timeout");
                return;
            }
        }

        if (InteractionProgressRenderer.isHoldToUse()) {
            boolean isHeld = mc.options.keyUse.isDown();
            if (!isHeld) {
                cancelMount("released_button");
                return;
            }
        }

        if (!InteractionProgressRenderer.isActive()) {
            LOGGER.debug("[Client] Mount interaction completed (server confirmed)");
            clientMountActive = false;
            clientDuration = 0;
            clientStartTick = 0;
            return;
        }

        if (clientStartTick == 0 && InteractionProgressRenderer.isActive()) {
            clientStartTick = clock();
            InteractionProgressRenderer.setClientStartTick(clientStartTick);
        }

        if (clientStartTick > 0) {
            long currentTick = clock();
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            long elapsed = currentTick - clientStartTick;
            float progress = Math.min(1.0f, ((float) elapsed + partialTick) / clientDuration);
            InteractionProgressRenderer.setProgress(progress);
        }
    }

    private static void cancelMount(String reason) {
        if (!clientMountActive) return;
        LOGGER.debug("[Client] Mount timer cancelled (reason: {})", reason);
        clientMountActive = false;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmCancel();
        cancelFlashStart = clock();
        Minecraft.getInstance().getConnection().send(new CancelInteractionC2S());
    }

    @SubscribeEvent
    public static void onClientLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        cancelClient("logout");
        cancelMount("logout");
    }

    public static void onConfirmStart(int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        long tick = clock();

        if (clientActive || awaits(clientUnconfirmedUntil, CONFIRM_TIMEOUT_TICKS)) {
            clientUnconfirmedUntil = 0;
            return;
        }

        clientMountActive = true;
        clientDuration = durationTicks;
        clientStartTick = tick;
        clientWaitStartTick = tick;
        InteractionProgressRenderer.confirmStart(durationTicks, tick);
    }

    public static void onConfirmComplete() {
        LOGGER.debug("[Client] ConfirmCompleteS2C: interaction completed successfully");
        if (clientActive) {
            clientGathered = clientWork == TimerClass.GATHER;
            rest(clientRest);
        }
        boolean struck = clientActive && clientWork != null && clientWork.strikes();
        straighten();
        clientUnconfirmedUntil = 0;
        clientActive = false;
        clientMountActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmComplete();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !struck) {
            mc.player.swing(InteractionHand.MAIN_HAND, false);
        }
    }

    public static void cancelClient(String reason) {
        if (!clientActive) return;
        LOGGER.debug("[Client] Cancelled: {} (reason: {})", clientTargetPos, reason);
        straighten();
        clientActive = false;
        clientTargetPos = null;
        clientDuration = 0;
        clientStartTick = 0;
        InteractionProgressRenderer.confirmCancel();
        cancelFlashStart = clock();
        Minecraft.getInstance().getConnection().send(new CancelInteractionC2S());
    }

    public static void renderProgressBar(GuiGraphicsExtractor gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int screenWidth = gui.guiWidth();
        int screenHeight = gui.guiHeight();

        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;

        boolean isCancelFlash = cancelFlashStart > 0;
        float cancelFlashAlpha = 1.0f;
        if (isCancelFlash) {
            long elapsed = clock() - cancelFlashStart;
            cancelFlashAlpha = Math.max(0.0f, 1.0f - (elapsed / (float) CANCEL_FLASH_DURATION));
            if (cancelFlashAlpha <= 0.0f) {
                cancelFlashStart = 0;
                isCancelFlash = false;
            }
        }

        if (InteractionProgressRenderer.isActive()) {
            float progress = clientActive
                    ? Math.min(1.0F, (clock() - clientStartTick + deltaTracker.getGameTimeDeltaPartialTick(true)) / clientDuration)
                    : InteractionProgressRenderer.getProgress();
            drawRing(gui, centerX, centerY, 32, 14, 3, progress, 0xFFE8D5B0, 0x3A2A22, 255);
        }

        if (isCancelFlash) {
            int alpha = (int) (255 * cancelFlashAlpha);
            drawRing(gui, centerX, centerY, 36, 14, 5, 1.0f, 0xA33A2C, 0x2B1D14, alpha);
        }
    }

    public static void drawRing(GuiGraphicsExtractor gui, int centerX, int centerY,
                                  int ringSize, int radius, int thickness,
                                  float progress, int fillColor, int dimColor, int maxAlpha) {
        int minX = centerX - ringSize / 2;
        int minY = centerY - ringSize / 2;

        double innerEdge = radius - thickness / 2.0;
        double outerEdge = radius + thickness / 2.0;

        for (int x = 0; x < ringSize; x++) {
            for (int y = 0; y < ringSize; y++) {
                int px = x - ringSize / 2 + 1;
                int py = y - ringSize / 2 + 1;
                double dist = Math.sqrt(px * px + py * py);

                if (dist >= innerEdge && dist <= outerEdge) {
                    double angle = Math.atan2(px, -py);
                    if (angle < 0) angle += 2 * Math.PI;
                    float angleFrac = (float) (angle / (2 * Math.PI));

                    float edgeFade;
                    if (dist < radius) {
                        edgeFade = (float) (dist - innerEdge) / (thickness / 2.0f);
                    } else {
                        edgeFade = (float) (outerEdge - dist) / (thickness / 2.0f);
                    }
                    edgeFade = edgeFade * edgeFade * edgeFade;
                    edgeFade = Math.max(0.0f, Math.min(1.0f, edgeFade));

                    int color;
                    if (angleFrac < progress) {
                        int alpha = (int) (maxAlpha * edgeFade);
                        color = (alpha << 24) | fillColor;
                    } else {
                        int alpha = (int) (maxAlpha * 0.2f * edgeFade);
                        color = (alpha << 24) | dimColor;
                    }

                    gui.fill(minX + x, minY + y, minX + x + 1, minY + y + 1, color);
                }
            }
        }
    }
}
