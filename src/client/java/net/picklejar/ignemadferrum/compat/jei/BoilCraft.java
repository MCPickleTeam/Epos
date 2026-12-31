package net.picklejar.ignemadferrum.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.picklejar.ignemadferrum.vat.BoilingRecipe;

final class BoilCraft extends Craft<BoilingRecipe> {
    BoilCraft(IGuiHelper gui) {
        super(gui, IafJei.BOILING, "epos:copper_kettle", 60);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BoilingRecipe recipe, IFocusGroup focuses) {
        VatCraft.fluid(builder, 8, 20, recipe.fluid());
        out(builder, 118, 20, recipe.result().create());
    }

    @Override
    public void draw(BoilingRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        fire(graphics, 60, 86, 46);
        item(graphics, station, 73, 24, 2.0F, 0);
        centered(graphics, time(VatCraft.ticks(recipe.seconds())), 73, 50);
    }
}
