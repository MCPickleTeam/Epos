package net.picklejar.epos.entity;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;

public final class SearchMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Epos.MODID);
    public static final Supplier<MenuType<SearchMenu>> TYPE = MENUS.register("search",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new SearchMenu(id, inventory, read(buffer))));
    public static final int ROW = 9;
    public static final int MOST = 6 * ROW;
    public static final int LEFT = 8;
    public static final int TOP = 20;

    private final Container things;
    private final List<Boolean> hidden;

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }

    private SearchMenu(int id, Inventory inventory, List<Boolean> hidden) {
        this(id, inventory, new SimpleContainer(hidden.size()), hidden);
    }

    SearchMenu(int id, Inventory inventory, Container things, List<Boolean> hidden) {
        super(TYPE.get(), id);
        this.things = things;
        this.hidden = hidden;
        for (int i = 0; i < hidden.size(); i++) {
            addSlot(new Found(things, i, LEFT + i % ROW * 18, TOP + i / ROW * 18));
        }
        for (int i = 0; i < 27; i++) {
            addSlot(new Slot(inventory, ROW + i, LEFT + i % ROW * 18, playerY() + i / ROW * 18));
        }
        for (int i = 0; i < ROW; i++) {
            addSlot(new Slot(inventory, i, LEFT + i * 18, playerY() + 58));
        }
    }

    static void write(FriendlyByteBuf buffer, List<Boolean> hidden) {
        buffer.writeCollection(hidden, FriendlyByteBuf::writeBoolean);
    }

    private static List<Boolean> read(FriendlyByteBuf buffer) {
        return buffer.readList(FriendlyByteBuf::readBoolean);
    }

    public int playerY() {
        return TOP + Math.ceilDiv(hidden.size(), ROW) * 18 + 14;
    }

    public boolean hidden(Slot slot) {
        return slot.index < hidden.size() && hidden.get(slot.index);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= hidden.size() || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = slot.safeTake(slot.getItem().getCount(), Integer.MAX_VALUE, player);
        ItemStack copy = taken.copy();
        boolean moved = moveItemStackTo(taken, hidden.size(), slots.size(), true);
        if (!taken.isEmpty()) {
            slot.set(taken);
            return ItemStack.EMPTY;
        }
        return moved ? copy : ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return things.stillValid(player);
    }

    private final class Found extends Slot {
        private Found(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            super.onTake(player, stack);
            if (things instanceof Search search) {
                search.taken(player, stack);
            }
        }
    }
}
