package net.picklejar.epos.client;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.common.config.PlayStyle;

/** Three dark squares in one upright strip in the corner of the main menu, a frame that slides along it, and a word about the style. */
final class PlayStylePicker {
    private static final Identifier SYMBOLS = Identifier.fromNamespaceAndPath(Epos.MODID, "epos_menu/play_styles.png");
    private static final Identifier NAME_FONT = Identifier.fromNamespaceAndPath(Epos.MODID, "menu_button");
    private static final PlayStyle[] STYLES = PlayStyle.values();
    private static final int SYMBOL = 16;
    private static final int SQUARE = 24;
    private static final int CORNER = 11;
    private static final int WIDEST = 170;
    private static final int NAME_LEFT = CORNER + SQUARE + 8;
    private static final int LINE = 10;
    private static final int GOLD = 0xFFD9A66B;
    private static final int DIM = 0xFFC8BEB2;
    private static final int EDGE = 0xFF5B4A40;
    private static final int DARK = 0xFF1C1516;
    private static final int LIT = 0xFF33272A;
    private static final float SLIDE_MS = 70;

    private PlayStyle style = PlayStyle.of(ModConfigs.getInstall().getPlayStyle());
    private float frame = style.ordinal();
    private long last = Util.getMillis();
    private int nameRoom;
    private int infoWidth;

    /** The name rides beside the frame and shrinks when the logo is close; the one explanation stands under the strip. */
    void place(int logoLeft, int buttonsLeft, Consumer<AbstractButton> add) {
        nameRoom = logoLeft - NAME_LEFT;
        infoWidth = Math.min(WIDEST, buttonsLeft - 6 - CORNER);
        for (PlayStyle each : STYLES) {
            add.accept(new Square(each, CORNER, CORNER + each.ordinal() * SQUARE));
        }
    }

    private static Component name(PlayStyle style) {
        return Component.translatable("menu.epos.play_style." + style.id());
    }

    private static Component info() {
        return Component.translatable("menu.epos.play_style.info");
    }

    void draw(GuiGraphicsExtractor graphics) {
        long now = Util.getMillis();
        frame = Mth.lerp(1 - (float) Math.exp((last - now) / SLIDE_MS), frame, style.ordinal());
        last = now;
        int frameTop = CORNER + Math.round(frame * SQUARE);
        border(graphics, CORNER - 2, frameTop - 2, SQUARE + 4, 2, GOLD);
        Font font = Minecraft.getInstance().font;
        Component name = name(style).copy().withStyle(look -> look.withFont(new FontDescription.Resource(NAME_FONT)));
        float scale = Math.min(1, nameRoom / (float) font.width(name));
        graphics.pose().pushMatrix();
        graphics.pose().translate(NAME_LEFT, frameTop + (SQUARE - font.lineHeight * scale) / 2);
        graphics.pose().scale(scale, scale);
        graphics.text(font, name, 0, 0, GOLD, true);
        graphics.pose().popMatrix();
        int y = CORNER + STYLES.length * SQUARE + 7;
        for (FormattedCharSequence line : font.split(info(), infoWidth)) {
            graphics.text(font, line, CORNER - 1, y, DIM, true);
            y += LINE;
        }
    }

    private static void border(GuiGraphicsExtractor graphics, int x, int y, int size, int thick, int color) {
        graphics.fill(x, y, x + size, y + thick, color);
        graphics.fill(x, y + size - thick, x + size, y + size, color);
        graphics.fill(x, y + thick, x + thick, y + size - thick, color);
        graphics.fill(x + size - thick, y + thick, x + size, y + size - thick, color);
    }

    private final class Square extends AbstractButton {
        private final PlayStyle style;

        private Square(PlayStyle style, int x, int y) {
            super(x, y, SQUARE, SQUARE, name(style));
            this.style = style;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + SQUARE, getY() + SQUARE, isHoveredOrFocused() ? LIT : DARK);
            graphics.fill(getX(), getY(), getX() + 1, getY() + SQUARE, EDGE);
            graphics.fill(getX() + SQUARE - 1, getY(), getX() + SQUARE, getY() + SQUARE, EDGE);
            if (style.ordinal() == 0) {
                graphics.fill(getX(), getY(), getX() + SQUARE, getY() + 1, EDGE);
            }
            graphics.fill(getX(), getY() + SQUARE - 1, getX() + SQUARE, getY() + SQUARE, EDGE);
            int inset = (SQUARE - SYMBOL) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, SYMBOLS, getX() + inset, getY() + inset, style.ordinal() * SYMBOL, 0,
                    SYMBOL, SYMBOL, SYMBOL, SYMBOL, SYMBOL * STYLES.length, SYMBOL);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            PlayStylePicker.this.style = style;
            ModConfigs.pick(style);
            Epos.showDefaults();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}
