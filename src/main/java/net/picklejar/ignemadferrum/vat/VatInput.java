package net.picklejar.ignemadferrum.vat;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

public record VatInput(List<ItemStack> items, FluidStack fluid) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return items.get(index);
    }

    @Override
    public int size() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return fluid.isEmpty() && items.stream().allMatch(ItemStack::isEmpty);
    }

    public int count(Ingredient wanted) {
        return items.stream().filter(stack -> !stack.isEmpty() && wanted.test(stack)).mapToInt(ItemStack::getCount).sum();
    }
}
