package net.picklejar.epos.compat.jei;

import net.picklejar.epos.craft.FrameWork;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.picklejar.epos.craft.SimpleCraft;
import net.picklejar.epos.smithing.QuickTool;
import net.picklejar.epos.vat.Vats;
import net.picklejar.epos.wood.Woodwork;

final class WorkCraft extends Craft<WorkCraft.Step> {
    record Step(String key, List<List<ItemStack>> needs, List<ItemStack> tools, ItemStack result, String count, String note) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Step step && step.key.equals(key);
        }

        @Override
        public int hashCode() {
            return key.hashCode();
        }
    }

    WorkCraft(IGuiHelper gui, IRecipeType<Step> type, String station) {
        super(gui, type, station, 62);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Step step, IFocusGroup focuses) {
        for (int i = 0; i < step.needs().size(); i++) {
            in(builder, 2 + i % 3 * 19, 4 + i / 3 * 19, step.needs().get(i));
        }
        if (!step.tools().isEmpty()) {
            builder.addInputSlot(66, 4).addItemStacks(step.tools()).setStandardSlotBackground();
        }
        out(builder, 104, 4, step.result());
    }

    @Override
    public void draw(Step step, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        text(graphics, "→", 90, 8);
        text(graphics, step.count(), 124, 9);
        var font = Minecraft.getInstance().font;
        int y = 42 - (font.split(Component.translatable(step.note()), WIDTH - 4).size() - 1) * 4;
        for (var line : font.split(Component.translatable(step.note()), WIDTH - 4)) {
            graphics.text(font, line, 2, y, TEXT, false);
            y += 10;
        }
    }

    private static List<ItemStack> axes() {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(Woodwork::isAxe).toList();
    }

    private static Step step(String kind, ItemStack from, List<ItemStack> tools, Woodwork.Chop chop) {
        String count = chop.min() == chop.max() ? "×" + chop.max() : "×" + chop.min() + "–" + chop.max();
        String id = BuiltInRegistries.ITEM.getKey(from.getItem()) + ">" + BuiltInRegistries.ITEM.getKey(chop.result());
        return new Step(kind + ":" + id, List.of(List.of(from)), tools, new ItemStack(chop.result(), Math.max(1, chop.min())), count,
                "jei.epos." + kind + ".note");
    }

    static List<Step> chopping() {
        List<ItemStack> axes = axes();
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> Woodwork.chop(stack) != null)
                .map(stack -> step("chopping", stack, axes, Woodwork.chop(stack))).toList();
    }

    static List<Step> hewing() {
        List<ItemStack> axes = axes();
        List<Step> found = new ArrayList<>();
        BuiltInRegistries.BLOCK.forEach(block -> {
            var stump = block.builtInRegistryHolder().getData(Woodwork.HEWS_INTO);
            if (stump != null) {
                found.add(step("hewing", new ItemStack(block), axes, new Woodwork.Chop(stump.asItem(), 1, 1)));
            }
            var bark = block.builtInRegistryHolder().getData(Woodwork.BARK);
            if (bark != null) {
                found.add(step("stripping", new ItemStack(block), axes, bark));
            }
        });
        return found.stream().filter(step -> !step.needs().getFirst().getFirst().isEmpty()).toList();
    }

    static List<Step> frames(String station) {
        List<Step> found = new ArrayList<>();
        BuiltInRegistries.ITEM.stream().map(ItemStack::new).forEach(stack -> {
            var work = FrameWork.of(stack, station);
            if (work != null) {
                found.add(new Step(station + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem()), List.of(List.of(stack.copyWithCount(work.needs()))),
                        station.equals(FrameWork.LOOM) ? List.of() : List.of(new ItemStack(net.minecraft.world.item.Items.FLINT)),
                        new ItemStack(work.result(), work.count()), "", "jei.epos." + station + ".note"));
            }
        });
        return found;
    }

    static List<Step> quick(Level level) {
        List<Step> found = new ArrayList<>();
        for (QuickTool tool : Vats.quickTools(level)) {
            List<List<ItemStack>> needs = tool.ingredients().stream()
                    .map(need -> need.items().map(item -> new ItemStack(item.value())).toList()).toList();
            ItemStack made = tool.make();
            found.add(new Step("quick:" + made.getHoverName().getString(), needs, List.of(), made, "", "jei.epos.quick.note"));
        }
        if (SimpleCraft.on()) {
            for (SimpleCraft craft : Vats.simpleCrafts(level)) {
                List<List<ItemStack>> needs = craft.ingredients().stream()
                        .map(need -> need.items().map(item -> new ItemStack(item.value())).toList()).toList();
                ItemStack made = craft.make();
                found.add(new Step("simple:" + needs.size() + needs.getFirst().getFirst() + made, needs, List.of(), made, made.getCount() > 1 ? "×" + made.getCount() : "", "jei.epos.simple.note"));
            }
        }
        return found;
    }
}
