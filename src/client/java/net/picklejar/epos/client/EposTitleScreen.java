package net.picklejar.epos.client;

import net.neoforged.neoforge.client.gui.ModListScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.picklejar.epos.Epos;

public final class EposTitleScreen extends Screen {
    private static final Identifier BUTTON = texture("buttons/button.png");
    private static final Identifier BUTTON_HIGHLIGHTED = texture("buttons/button_highlighted.png");
    private static final Identifier BUTTON_DISABLED = texture("buttons/button_disabled.png");
    private static final Identifier TITLE_ORNAMENT = texture("buttons/title_ornament.png");
    private static final Identifier LOGO = texture("branding/logo.png");
    private static final int LOGO_WIDTH = 256;
    private static final int LOGO_HEIGHT = 64;
    private static final int GROUP_HEIGHT = 204;
    private static final Identifier BRANDING = texture("branding/pickle_jar_badge.png");
    private static final Identifier MENU_BUTTON_FONT = Identifier.fromNamespaceAndPath(Epos.MODID, "menu_button");
    private static final String DISCORD_URL = "https://discord.gg/QtxgJPzduS";
    private static final int BUTTON_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ORNAMENT_WIDTH = 160;
    private static final int ORNAMENT_HEIGHT = 12;
    private static final int BRANDING_WIDTH = 78;
    private static final int BRANDING_HEIGHT = 22;
    private static final int BUTTON_GAP = 8;

    private final PlayStylePicker styles = new PlayStylePicker();

    public EposTitleScreen() {
        super(Component.literal("Epos"));
    }

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(Epos.MODID, "epos_menu/" + path);
    }

    private int firstButtonY() {
        return logoY() + LOGO_HEIGHT + Minecraft.getInstance().font.lineHeight + ORNAMENT_HEIGHT + 12;
    }

    private int logoY() {
        return Math.max(2, (height - GROUP_HEIGHT) / 2);
    }

    private Component land() {
        return Component.translatable("menu.epos.land").withStyle(style -> style.withFont(new FontDescription.Resource(MENU_BUTTON_FONT)));
    }

    @Override
    protected void init() {
        clearWidgets();

        int buttonX = (width - BUTTON_WIDTH) / 2;
        int firstButtonY = firstButtonY();
        addRenderableWidget(new MenuButton(buttonX, firstButtonY, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("menu.singleplayer"), BUTTON,
                () -> minecraft.setScreen(new SelectWorldScreen(this))));
        addRenderableWidget(new MenuButton(buttonX, firstButtonY + BUTTON_HEIGHT + BUTTON_GAP,
                BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("menu.multiplayer"), BUTTON,
                () -> minecraft.setScreen(new JoinMultiplayerScreen(this))));
        addRenderableWidget(new MenuButton(buttonX, firstButtonY + 2 * (BUTTON_HEIGHT + BUTTON_GAP),
                BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("menu.options"), BUTTON,
                () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options, false))));
        addRenderableWidget(new MenuButton(buttonX, firstButtonY + 3 * (BUTTON_HEIGHT + BUTTON_GAP),
                BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("fml.menu.mods"), BUTTON,
                () -> minecraft.setScreen(new ModListScreen(this))));
        addRenderableWidget(new MenuButton(width - 80, height - 24, 72, 16,
                Component.translatable("menu.quit"), null, minecraft::stop));
        styles.place((width - LOGO_WIDTH) / 2 + 20, buttonX, this::addRenderableWidget);
        if (ClientSettings.menuNotes) {
            MenuPaper.beside(this, buttonX + BUTTON_WIDTH, () -> showNotes(false)).ifPresent(this::addRenderableWidget);
        } else if (!MenuNotes.all().isEmpty()) {
            addRenderableWidget(new MenuButton(width - 80, 8, 72, 16, Component.translatable("menu.epos.notes"), null, () -> showNotes(true)));
        }
    }

    private void showNotes(boolean shown) {
        ClientSettings.menuNotes = shown;
        ClientSettings.save();
        rebuildWidgets();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        EposMenuScreens.renderBackground(graphics, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        styles.draw(graphics);

        int ornamentX = (width - ORNAMENT_WIDTH) / 2;
        int firstButtonY = firstButtonY();
        int ornamentY = firstButtonY - ORNAMENT_HEIGHT - 8;
        graphics.blit(RenderPipelines.GUI_TEXTURED, LOGO, (width - LOGO_WIDTH) / 2, logoY(), 0, 0,
                LOGO_WIDTH, LOGO_HEIGHT, LOGO_WIDTH, LOGO_HEIGHT, LOGO_WIDTH, LOGO_HEIGHT);
        graphics.centeredText(Minecraft.getInstance().font, land(), width / 2,
                ornamentY - Minecraft.getInstance().font.lineHeight - 1, 0xFFD9A66B);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TITLE_ORNAMENT,
                ornamentX, ornamentY, 0, 0, ORNAMENT_WIDTH, ORNAMENT_HEIGHT,
                ORNAMENT_WIDTH, ORNAMENT_HEIGHT);
        boolean brandingHovered = isOverBranding(mouseX, mouseY);
        int brandingScale = brandingHovered ? 2 : 0;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BRANDING,
                8 - brandingScale, height - BRANDING_HEIGHT - 8 - brandingScale,
                0, 0, BRANDING_WIDTH + 2 * brandingScale, BRANDING_HEIGHT + 2 * brandingScale,
                BRANDING_WIDTH, BRANDING_HEIGHT,
                BRANDING_WIDTH, BRANDING_HEIGHT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && (isOverTitle(event.x(), event.y()) || isOverBranding(event.x(), event.y()))) {
            Util.getPlatform().openUri(DISCORD_URL);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean isOverTitle(double mouseX, double mouseY) {
        int logoX = (width - LOGO_WIDTH) / 2;
        return mouseX >= logoX && mouseX < logoX + LOGO_WIDTH && mouseY >= logoY() && mouseY < logoY() + LOGO_HEIGHT;
    }

    private boolean isOverBranding(double mouseX, double mouseY) {
        int brandingX = 8;
        int brandingY = height - BRANDING_HEIGHT - 8;
        return mouseX >= brandingX && mouseX < brandingX + BRANDING_WIDTH
                && mouseY >= brandingY && mouseY < brandingY + BRANDING_HEIGHT;
    }

    @Override
    public void onClose() {}

    private static final class MenuButton extends AbstractButton {
        private final Identifier texture;
        private final Runnable action;

        private MenuButton(int x, int y, int width, int height, Component label,
                           Identifier texture, Runnable action) {
            super(x, y, width, height, label);
            this.texture = texture;
            this.action = action;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                       float partialTick) {
            boolean highlighted = active && isHoveredOrFocused();
            if (texture != null) {
                Identifier stateTexture = !active ? BUTTON_DISABLED : highlighted
                        ? BUTTON_HIGHLIGHTED : BUTTON;
                graphics.blit(RenderPipelines.GUI_TEXTURED, stateTexture,
                        getX(), getY(), 0, 0, width, height, BUTTON_WIDTH, BUTTON_HEIGHT,
                        BUTTON_WIDTH, BUTTON_HEIGHT);
            }

            int color = texture == null
                    ? (isHoveredOrFocused() ? 0xFFFFCF85 : 0xFFE0D4C1)
                    : 0xFFFFE6D0;
            graphics.centeredText(Minecraft.getInstance().font,
                    getMessage().copy().withStyle(style -> style.withFont(new FontDescription.Resource(MENU_BUTTON_FONT))),
                    getX() + width / 2, getY() + (height - Minecraft.getInstance().font.lineHeight) / 2, color);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            action.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}