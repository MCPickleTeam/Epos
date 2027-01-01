package net.picklejar.epos.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Theft;

public final class StolenMark {
    private static final Identifier HAND = Identifier.fromNamespaceAndPath(Epos.MODID, "textures/gui/stolen.png");
    private static final int SIZE = 7;

    private StolenMark() {
    }

    public static void register(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.forEach(item -> event.register(item, StolenMark::render));
    }

    private static boolean render(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
        if (Theft.stolen(stack) != null) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, HAND, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        }
        return false;
    }

    public static void tooltip(ItemTooltipEvent event) {
        Theft.Stolen stolen = Theft.stolen(event.getItemStack());
        if (stolen != null) {
            event.getToolTip().add(1, Component.translatable(stolen.seen() ? "tooltip.epos.stolen_seen" : "tooltip.epos.stolen").withStyle(ChatFormatting.RED));
        }
    }
}
