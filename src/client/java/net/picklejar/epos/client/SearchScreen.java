package net.picklejar.epos.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.picklejar.epos.entity.SearchMenu;

public class SearchScreen extends AbstractContainerScreen<SearchMenu> {
    private static final int WIDTH = 176;
    private static final int UNDER = 82;
    private static final int EDGE = 0xFF120B0A;
    private static final int PANEL = 0xFF2E201C;
    private static final int RIM = 0xFF5A4636;
    private static final int RECESS = 0xFF1A1110;
    private static final int UNKNOWN = 0xFF241816;
    private static final int TEXT = 0xFFE8D5B0;
    private static final int TEXT_DIM = 0xFF9A8670;

    public SearchScreen(SearchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, menu.playerY() + UNDER);
        inventoryLabelY = menu.playerY() - 11;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, EDGE);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, PANEL);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            graphics.fill(x, y, x + 18, y + 18, RIM);
            graphics.fill(x, y, x + 17, y + 17, menu.hidden(slot) ? UNKNOWN : RECESS);
            if (menu.hidden(slot)) {
                graphics.text(font, "?", x + 6, y + 5, TEXT_DIM, false);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && menu.hidden(hoveredSlot) && menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(font, Component.translatable("search.epos.hidden"), mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
    }
}
