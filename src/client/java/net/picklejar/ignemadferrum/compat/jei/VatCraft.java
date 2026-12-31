package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.vat.VatRecipe;

final class VatCraft extends Craft<VatRecipe> {
    VatCraft(IGuiHelper gui) {
        super(gui, IafJei.VAT, "epos:vat", 60);
    }

    static void fluid(IRecipeLayoutBuilder builder, int x, int y, SizedFluidIngredient fluid) {
        var slot = builder.addInputSlot(x, y).setStandardSlotBackground();
        fluid.ingredient().fluids().forEach(one -> slot.add(one.value(), fluid.amount()));
    }

    static int ticks(int seconds) {
        return (int) Math.round(seconds * 20 * ModConfigs.getGameplay().getVatTime());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, VatRecipe recipe, IFocusGroup focuses) {
        fluid(builder, 8, 10, recipe.fluid());
        for (int i = 0; i < recipe.items().size(); i++) {
            var wanted = recipe.items().get(i);
            in(builder, 8 + i * 18, 30, wanted.ingredient().items().map(item -> new net.minecraft.world.item.ItemStack(item, wanted.count())).toList());
        }
        recipe.liquid().ifPresent(made -> builder.addOutputSlot(118, 10).add(made.fluid().value(), made.amount()).setStandardSlotBackground());
        for (int i = 0; i < recipe.results().size(); i++) {
            out(builder, 118 - i * 18, 30, recipe.results().get(i).create());
        }
    }

    @Override
    public void draw(VatRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        item(graphics, station, 88, 26, 1.8F, 0);
        String how = recipe.stirred() ? Component.translatable("jei.epos.stir").getString() : time(ticks(recipe.seconds()));
        centered(graphics, how, 88, 48);
    }
}
