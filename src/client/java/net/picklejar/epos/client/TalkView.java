package net.picklejar.epos.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.smithing.StationView;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.talk.Manner;
import net.picklejar.epos.talk.Patter;
import net.picklejar.epos.mixin.ClientInputAccessor;
import net.picklejar.epos.network.TalkC2S;
import net.picklejar.epos.network.TalkS2C;
import org.lwjgl.glfw.GLFW;

public final class TalkView {
    public static final Identifier LAYER = Identifier.fromNamespaceAndPath(Epos.MODID, "talk");
    private static final Set<Identifier> SEEN = Set.of(LAYER, VanillaGuiLayers.TITLE,
            VanillaGuiLayers.CAMERA_OVERLAYS, VanillaGuiLayers.SUBTITLE_OVERLAY);
    private static final float GLIDE_MS = 550;
    private static final double CLOSE = 1.45;
    private static final float ASIDE = (float) Math.toRadians(20);
    private static final float OWN_ASIDE = (float) Math.toRadians(-34);
    private static final double BESIDE = 0.34;
    private static final double WALL = 0.2;
    private static final double ZOOM = 0.3;
    private static final int READ_MS = 500;
    private static final int LETTER_MS = 14;
    private static final int OWN = 0xFF9DBFD6;
    private static final int GOLD = 0xFFE2B65A;
    private static final int WHITE = 0xFFF2EEE4;
    private static final int ASKED = 0xFF9A958A;
    private static final int ROW = 14;
    static final int MARK = 12;
    private static final int DIMMED = 0xFF7D7570;

    private record Row(int left, int top, int right, int bottom) {
        boolean over(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    private static final List<Row> ROWS = new ArrayList<>();
    private static int person = -1;
    private static Component line = Component.empty();
    private static List<TalkS2C.Option> options = List.of();
    private static TalkS2C.Stage stage = TalkS2C.Stage.OVER;
    private static List<TalkS2C.Mark> temper = List.of();
    private static Component note = Component.empty();
    private static final List<Runnable> LATER = new ArrayList<>();
    private static boolean own;
    private static int selected;
    private static long spoken;
    private static Patter patter = Patter.of("", Manner.PLAIN, new Random());
    private static boolean whole;
    private static long turned;
    private static boolean leaving = true;
    private static boolean freed;
    private static boolean skipped;
    private static Input before = Input.EMPTY;
    private static double mouseX;
    private static double mouseY;
    private static Vec3 seat = Vec3.ZERO;
    private static Vec3 gaze = new Vec3(0, 0, 1);

    private TalkView() {
    }

    public static boolean talking() {
        return !leaving;
    }

    public static boolean with(int entity) {
        return talking() && person == entity;
    }

    public static void receive(TalkS2C packet) {
        if (packet.stage() == TalkS2C.Stage.OVER) {
            if (talking() && packet.person() == person) {
                close();
            }
            return;
        }
        afterOwnWords(() -> hear(packet));
    }

    static void afterOwnWords(Runnable answer) {
        if (talking() && own && !said()) {
            LATER.add(answer);
        } else {
            answer.run();
        }
    }

    private static void hear(TalkS2C packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(packet.person()) instanceof Person) || mc.screen != null) {
            ClientPacketDistributor.sendToServer(new TalkC2S(packet.person(), TalkC2S.LEAVE));
            return;
        }
        if (!talking()) {
            person = packet.person();
            leaving = false;
            turned = System.currentTimeMillis();
            seat = Vec3.ZERO;
            before = new Input(true, true, true, true, true, true, true);
            stage = TalkS2C.Stage.OVER;
            while (mc.options.keyUse.consumeClick()) {
                continue;
            }
            mc.options.keyUse.setDown(false);
            mc.mouseHandler.releaseMouse();
            freed = true;
            mouseX = StationView.mouseX();
            mouseY = StationView.mouseY();
        }
        if (stage != TalkS2C.Stage.THINKS) {
            Voices.hush(mc.player.getId());
            patter = Voices.speak(mc.level.getEntity(packet.person()), packet.line().getString());
            whole = false;
            spoken = System.currentTimeMillis();
            skipped = false;
        }
        own = false;
        line = packet.line();
        options = packet.options();
        temper = packet.temper();
        stage = packet.stage();
        selected = 0;
        ROWS.clear();
    }

    private static void close() {
        Voices.hush(person);
        LATER.clear();
        own = false;
        if (Minecraft.getInstance().level != null) {
            frame(1);
        }
        leaving = true;
        turned = System.currentTimeMillis();
        ROWS.clear();
    }

    public static void leave() {
        if (talking()) {
            close();
            ClientPacketDistributor.sendToServer(new TalkC2S(person, TalkC2S.LEAVE));
        }
    }

    public static void resume() {
        if (talking()) {
            Minecraft.getInstance().mouseHandler.releaseMouse();
            freed = true;
        }
    }

    public static void clear() {
        LATER.clear();
        own = false;
        leaving = true;
        freed = false;
        turned = 0;
        person = -1;
        ROWS.clear();
    }

    private static boolean said() {
        return skipped || System.currentTimeMillis() - spoken > patter.length() + READ_MS + line.getString().length() * LETTER_MS;
    }

    private static boolean typed() {
        return whole || skipped || System.currentTimeMillis() - spoken >= patter.length();
    }

    private static boolean asks() {
        return talking() && stage == TalkS2C.Stage.ASKS && typed();
    }

    private static void accept() {
        if (!typed()) {
            whole = true;
            Voices.hush(own ? Minecraft.getInstance().player.getId() : person);
        } else if (!asks()) {
            skipped = true;
        } else {
            choose(selected);
        }
    }

    private static void choose(int index) {
        if (asks() && index < options.size()) {
            stage = TalkS2C.Stage.OVER;
            ROWS.clear();
            line = spokenAs(options.get(index).text());
            own = true;
            Voices.hush(person);
            patter = Voices.speak(Minecraft.getInstance().player, line.getString());
            whole = false;
            spoken = System.currentTimeMillis();
            skipped = false;
            ClientPacketDistributor.sendToServer(new TalkC2S(person, index));
        }
    }

    private static Component spokenAs(Component choice) {
        if (!(choice.getContents() instanceof TranslatableContents words)) {
            return choice;
        }
        String key = words.getKey() + ".said.";
        int count = 0;
        while (I18n.exists(key + (count + 1))) {
            count++;
        }
        return count == 0 ? choice : Component.translatable(key + (1 + RandomSource.create().nextInt(count)));
    }

    private static double blend() {
        double t = Math.clamp((System.currentTimeMillis() - turned) / GLIDE_MS, 0, 1);
        t = leaving ? 1 - t : t;
        return t * t * (3 - 2 * t);
    }

    private static boolean closeUp() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson() && blend() > 0;
    }

    private static void frame(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (talking() && mc.level.getEntity(person) instanceof Person other) {
            Entity shown = own ? mc.player : other;
            Vec3 face = shown.getEyePosition(partialTick);
            Vec3 back = (own ? other : mc.player).getEyePosition(partialTick).subtract(face).multiply(1, 0, 1);
            back = (back.lengthSqr() < 1.0E-4 ? shown.getLookAngle().multiply(1, 0, 1) : back).normalize();
            Vec3 way = back.yRot(own ? OWN_ASIDE : ASIDE);
            Vec3 to = face.add(way.scale(CLOSE + WALL));
            HitResult hit = mc.level.clip(new ClipContext(face, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            seat = face.add(way.scale(Math.max(0.6, hit.getLocation().distanceTo(face) - WALL)));
            Vec3 right = own ? new Vec3(-way.z, 0, way.x) : new Vec3(way.z, 0, -way.x);
            gaze = face.add(right.scale(BESIDE)).add(0, -0.12, 0).subtract(seat);
        }
    }

    public static boolean showsPlayer() {
        return own && talking() && closeUp();
    }

    public static Vec3 camera(Vec3 from) {
        return closeUp() && seat != Vec3.ZERO ? from.lerp(seat, blend()) : from;
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!closeUp()) {
            return;
        }
        frame((float) event.getPartialTick());
        float yaw = (float) Math.toDegrees(Math.atan2(-gaze.x, gaze.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(gaze.y, Math.sqrt(gaze.x * gaze.x + gaze.z * gaze.z)));
        event.setYaw(Mth.rotLerp((float) blend(), event.getYaw(), yaw));
        event.setPitch(Mth.lerp((float) blend(), event.getPitch(), pitch));
    }

    public static void onFov(ViewportEvent.ComputeFov event) {
        if (closeUp() && event.usedConfiguredFov()) {
            event.setFOV((float) (event.getFOV() * (1 - ZOOM * blend())));
        }
    }

    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (freed && !talking()) {
            freed = false;
            if (mc.screen == null) {
                mc.mouseHandler.grabMouse();
            }
        }
        if (!talking() || mc.player == null) {
            return;
        }
        if (!mc.player.isAlive() || !(mc.level.getEntity(person) instanceof Person other)) {
            leave();
            return;
        }
        KeyMapping[] slots = mc.options.keyHotbarSlots;
        for (int i = 0; i < slots.length; i++) {
            while (slots[i].consumeClick()) {
                choose(i);
            }
        }
        Vec3 to = other.getEyePosition().subtract(mc.player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * 0.3F);
        mc.player.setXRot(Mth.lerp(0.3F, mc.player.getXRot(), (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)))));
        if (own && said() && !LATER.isEmpty()) {
            List<Runnable> answers = List.copyOf(LATER);
            LATER.clear();
            answers.forEach(Runnable::run);
        }
        if (stage == TalkS2C.Stage.LAST && said()) {
            leave();
        }
    }

    public static void onMovement(MovementInputUpdateEvent event) {
        if (!talking()) {
            return;
        }
        Input keys = event.getInput().keyPresses;
        if (keys.forward() && !before.forward()) {
            select(-1);
        }
        if (keys.backward() && !before.backward()) {
            select(1);
        }
        if (keys.jump() && !before.jump()) {
            accept();
        }
        before = keys;
        event.getInput().keyPresses = Input.EMPTY;
        ((ClientInputAccessor) event.getInput()).epos$setMoveVector(Vec2.ZERO);
    }

    private static void select(int by) {
        if (asks() && !options.isEmpty()) {
            selected = Math.floorMod(selected + by, options.size());
        }
    }

    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (talking() && Minecraft.getInstance().screen == null) {
            if (event.getScrollDeltaY() != 0) {
                select(event.getScrollDeltaY() > 0 ? -1 : 1);
            }
            event.setCanceled(true);
        }
    }

    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!talking() || Minecraft.getInstance().screen != null) {
            return;
        }
        if (event.getAction() == GLFW.GLFW_PRESS && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (!asks()) {
                accept();
            } else {
                for (int i = 0; i < ROWS.size(); i++) {
                    if (ROWS.get(i).over(StationView.mouseX(), StationView.mouseY())) {
                        choose(i);
                        break;
                    }
                }
            }
        }
        if (event.getAction() == GLFW.GLFW_PRESS) {
            event.setCanceled(true);
        }
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (talking()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (talking() && event.getNewScreen() != null && !(event.getNewScreen() instanceof TradeScreen)) {
            if (event.getNewScreen() instanceof PauseScreen) {
                event.setCanceled(true);
            }
            leave();
        }
    }

    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (talking() && !SEEN.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    public static void onRenderHand(RenderHandEvent event) {
        if (closeUp()) {
            event.setCanceled(true);
        }
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!talking() || mc.level == null || mc.screen != null || !(mc.level.getEntity(person) instanceof Person other)) {
            return;
        }
        Font font = mc.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        note = Component.empty();
        int shade = (int) (0xC0 * blend());
        graphics.fillGradient(0, height - height * 2 / 5, width, height, 0, shade << 24);
        subtitle(graphics, font, own ? mc.player.getDisplayName() : other.named() ? Component.translatable("dialogue.epos.who", other.getName(), other.trade()) : other.getDisplayName(), width, height);
        if (asks()) {
            choices(graphics, font, width, height);
        }
        if (!note.getString().isEmpty()) {
            int x = (int) Math.min(StationView.mouseX() + 8, width - font.width(note) - 10);
            int y = (int) Math.max(4, StationView.mouseY() - 16);
            PaperUi.note(graphics, x, y, x + font.width(note) + 7, y + 13);
            graphics.text(font, note, x + 4, y + 3, PaperUi.ink(), false);
        }
    }

    private static void subtitle(GuiGraphicsExtractor graphics, Font font, Component name, int width, int height) {
        List<FormattedCharSequence> lines = font.split(line, Math.min(360, width - 40));
        int y = height - 16 - lines.size() * 10;
        graphics.centeredText(font, name, width / 2, y - 12, own ? OWN : GOLD);
        int badge = width / 2 - font.width(name) / 2 - 3;
        for (TalkS2C.Mark one : own ? List.<TalkS2C.Mark>of() : temper) {
            badge -= MARK + 1;
            mark(graphics, one, badge, y - 14);
        }
        int left = typed() ? Integer.MAX_VALUE : patter.shown(System.currentTimeMillis() - spoken);
        for (FormattedCharSequence one : lines) {
            int[] letters = {0};
            int most = left;
            FormattedCharSequence part = sink -> one.accept((at, style, letter) -> letters[0]++ >= most || sink.accept(at, style, letter));
            graphics.text(font, part, width / 2 - font.width(one) / 2, y, WHITE, true);
            left = Math.max(0, left - letters[0] - 1);
            y += 10;
        }
    }

    private static void mark(GuiGraphicsExtractor graphics, TalkS2C.Mark mark, int x, int y) {
        icon(graphics, mark.icon(), x, y, mark.sign() == TalkS2C.Sign.SHORT ? DIMMED : -1);
        if (mark.sign() != TalkS2C.Sign.PLAIN) {
            icon(graphics, Identifier.fromNamespaceAndPath(Epos.MODID, mark.sign() == TalkS2C.Sign.ENOUGH ? "enough" : "short"), x, y, -1);
        }
        if (new Row(x, y, x + MARK, y + MARK).over(StationView.mouseX(), StationView.mouseY())) {
            note = mark.note();
        }
    }

    static void icon(GuiGraphicsExtractor graphics, Identifier name, int x, int y, int tint) {
        Identifier texture = name.withPath(path -> "textures/gui/talk/" + path + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) {
            texture = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/talk/skill.png");
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, MARK, MARK, MARK, MARK, tint);
    }

    private static void choices(GuiGraphicsExtractor graphics, Font font, int width, int height) {
        int room = width / 2 - 24;
        int left = width / 2 + 12;
        List<List<FormattedCharSequence>> texts = options.stream().map(option -> font.split(option.text(), room - 20 - option.marks().size() * (MARK + 1))).toList();
        int tall = texts.stream().mapToInt(text -> ROW + (text.size() - 1) * 10).sum();
        int y = Math.max(8, height - 62 - tall);
        ROWS.clear();
        for (List<FormattedCharSequence> text : texts) {
            int next = y + ROW + (text.size() - 1) * 10;
            ROWS.add(new Row(left, y, left + room, next));
            y = next;
        }
        point();
        for (int i = 0; i < texts.size(); i++) {
            Row row = ROWS.get(i);
            boolean chosen = i == selected;
            if (chosen) {
                graphics.fill(row.left(), row.top(), row.right(), row.bottom(), 0x50000000);
                graphics.fill(row.left(), row.top(), row.left() + 1, row.bottom(), GOLD);
            }
            int colour = chosen ? GOLD : options.get(i).asked() ? ASKED : WHITE;
            graphics.text(font, Component.literal(Integer.toString(i + 1)), row.left() + 6, row.top() + 3, colour, true);
            TalkS2C.Option option = options.get(i);
            int text = row.left() + 18;
            for (TalkS2C.Mark one : option.marks()) {
                mark(graphics, one, text, row.top() + 1);
                text += MARK + 1;
            }
            text += option.marks().isEmpty() ? 0 : 3;
            int at = row.top() + 3;
            for (FormattedCharSequence one : texts.get(i)) {
                graphics.text(font, one, text, at, colour, true);
                at += 10;
            }
        }
    }

    private static void point() {
        double x = StationView.mouseX();
        double y = StationView.mouseY();
        if (x == mouseX && y == mouseY) {
            return;
        }
        mouseX = x;
        mouseY = y;
        for (int i = 0; i < ROWS.size(); i++) {
            if (ROWS.get(i).over(x, y)) {
                selected = i;
            }
        }
    }
}
