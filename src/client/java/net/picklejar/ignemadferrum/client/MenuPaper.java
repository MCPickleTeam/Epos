package net.picklejar.ignemadferrum.client;

import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

final class MenuPaper extends AbstractWidget {
    private static final int DIM = 0xFF857B72;
    private static final int LIT = 0xFFC8BEB2;
    private static final int CROSS = 14;
    private static final Style FONT = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "menu_button")));
    private static final int WIDEST = 180;
    private static final int NARROWEST = 80;
    private static final int GAP = 10;
    private static final int PAD = 7;
    private static final int LINE = 10;
    private static final int ARROW = 18;
    private static final int FADE_MS = 300;
    private static final long READ_MS = 5000;
    private static final long LETTER_MS = 60;

    private record Page(int note, List<FormattedCharSequence> title, List<FormattedCharSequence> text, long life, Optional<URI> link) {
    }

    private static int open;

    private final Screen screen;
    private final Runnable close;
    private final int roomTop;
    private final int roomHeight;
    private final float scale;
    private final int inner;
    private List<MenuNotes.Note> from;
    private List<Page> pages = List.of();
    private int page;
    private long turned = Util.getMillis();
    private long last = turned;
    private long read;

    private MenuPaper(Screen screen, int x, int y, int width, int height, float scale, Runnable close) {
        super(x, y, width, height, Component.translatable("menu.epos.notes"));
        this.screen = screen;
        this.close = close;
        this.roomTop = y;
        this.roomHeight = height;
        this.scale = scale;
        this.inner = (int) (width / scale) - 2 * PAD;
        lay();
    }

    static Optional<MenuPaper> beside(Screen screen, int buttonsRight, Runnable close) {
        int room = screen.width - buttonsRight - 2 * GAP;
        if (room < NARROWEST) {
            return Optional.empty();
        }
        int paper = Math.min(room, WIDEST);
        int guiScale = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        float scale = (guiScale <= 2 ? guiScale : Math.round(guiScale * 0.75F)) / (float) guiScale;
        return Optional.of(new MenuPaper(screen, buttonsRight + GAP + (room - paper) / 2, 24, paper, screen.height - 64, scale, close));
    }

    private void lay() {
        from = MenuNotes.all();
        Font font = Minecraft.getInstance().font;
        int room = (int) (roomHeight / scale) - 2 * PAD - ARROW;
        List<Page> laid = new ArrayList<>();
        int tallest = 0;
        for (int i = 0; i < from.size(); i++) {
            MenuNotes.Note note = from.get(i);
            List<FormattedCharSequence> title = font.split(note.title().copy().withStyle(FONT), inner - 2 * CROSS);
            List<FormattedCharSequence> text = font.split(note.text().copy().withStyle(FONT), inner);
            int most = Math.max(1, (room - 6) / LINE - title.size() - (note.link().isPresent() ? 2 : 0));
            for (int at = 0; at == 0 || at < text.size(); at += most) {
                List<FormattedCharSequence> part = text.subList(at, Math.min(text.size(), at + most));
                long life = READ_MS + LETTER_MS * note.text().getString().length() * part.size() / Math.max(1, text.size());
                laid.add(new Page(i, title, part, life, note.link()));
                tallest = Math.max(tallest, (title.size() + part.size() + (note.link().isPresent() ? 2 : 0)) * LINE + 6);
            }
        }
        pages = List.copyOf(laid);
        page = 0;
        for (int i = pages.size() - 1; i >= 0; i--) {
            if (pages.get(i).note() == open) {
                page = i;
            }
        }
        setHeight(Math.min(roomHeight, Math.round((tallest + 2 * PAD + ARROW) * scale)));
        setY(roomTop + (roomHeight - height) / 2);
        visible = active = !pages.isEmpty();
    }

    private void turn(int by) {
        page = Math.floorMod(page + by, pages.size());
        open = pages.get(page).note();
        turned = Util.getMillis();
        read = 0;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (from != MenuNotes.all()) {
            lay();
        }
        if (pages.isEmpty()) {
            return;
        }
        long now = Util.getMillis();
        if (!isHoveredOrFocused()) {
            read += Math.min(now - last, 100);
        }
        last = now;
        if (pages.size() > 1 && read > pages.get(page).life()) {
            turn(1);
        }
        Page shown = pages.get(page);
        Font font = Minecraft.getInstance().font;
        PaperUi.sheet(graphics, "menu", getX(), getY(), getRight(), getBottom(), isHoveredOrFocused() ? LIT : DIM);
        graphics.pose().pushMatrix();
        graphics.pose().translate(getX(), getY());
        graphics.pose().scale(scale, scale);
        int alpha = Math.clamp(255 * (now - turned) / FADE_MS, 16, 255);
        int y = PAD;
        for (FormattedCharSequence line : shown.title()) {
            graphics.text(font, line, PAD + (inner - font.width(line)) / 2, y, alpha << 24 | PaperUi.accent() & 0xFFFFFF, false);
            y += LINE;
        }
        graphics.fill(PAD, y, PAD + inner, y + 1, PaperUi.faded(0x60));
        y += 6;
        for (FormattedCharSequence line : shown.text()) {
            graphics.text(font, line, PAD, y, PaperUi.faded(alpha), false);
            y += LINE;
        }
        cross(graphics, PAD + inner - 7, PAD + 1, closing(mouseX, mouseY));
        int bottom = (int) (height / scale) - PAD - font.lineHeight;
        if (shown.link().isPresent()) {
            boolean over = isHovered() && zone(mouseX, mouseY) == 0;
            Component label = Component.translatable("menu.epos.notes.open").withStyle(FONT.withUnderlined(true));
            graphics.text(font, label, PAD + (inner - font.width(label)) / 2, y + 4, over ? PaperUi.ink() : PaperUi.accent(), false);
        }
        if (pages.size() > 1) {
            Component count = Component.literal(page + 1 + " / " + pages.size()).withStyle(FONT);
            graphics.text(font, count, PAD + (inner - font.width(count)) / 2, bottom, PaperUi.faded(0xA0), false);
            arrow(graphics, PAD + 2, bottom, -1, isHovered() && zone(mouseX, mouseY) < 0);
            arrow(graphics, PAD + inner - 2, bottom, 1, isHovered() && zone(mouseX, mouseY) > 0);
        }
        graphics.pose().popMatrix();
    }

    private static void cross(GuiGraphicsExtractor graphics, int x, int y, boolean over) {
        int colour = over ? PaperUi.accent() : PaperUi.ink();
        for (int i = 0; i < 6; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, colour);
            graphics.fill(x + 5 - i, y + i, x + 6 - i, y + i + 1, colour);
        }
    }

    private boolean closing(double mouseX, double mouseY) {
        return mouseX >= getRight() - (PAD + CROSS) * scale && mouseX < getRight() && mouseY >= getY() && mouseY < getY() + (PAD + CROSS) * scale;
    }

    private static void arrow(GuiGraphicsExtractor graphics, int tip, int y, int way, boolean over) {
        int colour = over ? PaperUi.accent() : PaperUi.ink();
        for (int i = 0; i < 4; i++) {
            int x = way > 0 ? tip - 1 - i : tip + i;
            graphics.fill(x, y + 3 - i, x + 1, y + 4 + i, colour);
        }
    }

    private int zone(double mouseX, double mouseY) {
        if (pages.get(page).link().isEmpty() || mouseY >= getBottom() - (PAD + ARROW) * scale) {
            return mouseX < getX() + width / 2.0 ? -1 : 1;
        }
        return 0;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (closing(event.x(), event.y())) {
            close.run();
            return;
        }
        int way = zone(event.x(), event.y());
        if (way == 0) {
            follow();
        } else {
            turn(way);
        }
    }

    private void follow() {
        pages.get(page).link().ifPresent(link -> ConfirmLinkScreen.confirmLinkNow(screen, link, false));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!visible || !isMouseOver(mouseX, mouseY) || scrollY == 0) {
            return false;
        }
        turn(scrollY > 0 ? -1 : 1);
        playDownSound(Minecraft.getInstance().getSoundManager());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!visible || !isFocused()) {
            return false;
        }
        switch (event.key()) {
            case GLFW.GLFW_KEY_DELETE -> close.run();
            case GLFW.GLFW_KEY_LEFT -> turn(-1);
            case GLFW.GLFW_KEY_RIGHT -> turn(1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                follow();
                return true;
            }
            default -> {
                return false;
            }
        }
        playDownSound(Minecraft.getInstance().getSoundManager());
        return true;
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.6F));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {
        if (!pages.isEmpty()) {
            MenuNotes.Note note = from.get(pages.get(page).note());
            narration.add(NarratedElementType.TITLE, note.title());
            narration.add(NarratedElementType.HINT, note.text());
        }
    }
}
