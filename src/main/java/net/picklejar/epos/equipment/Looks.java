package net.picklejar.epos.equipment;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.Wounds;

public final class Looks {
    public static final int MOST = 20;
    public static final int STRIKING = 10;
    private static final int NAKED = -3;
    private static final int DIRTY = -3;
    private static final int FILTHY = -7;
    private static final int BLOODY = -4;
    private static final int SOAKED_IN_BLOOD = -8;
    private static final float VIVID = 0.45F;

    public static final DataMapType<Item, Integer> LOOKS = DataMapType.builder(
            Identifier.fromNamespaceAndPath(Epos.MODID, "looks"), Registries.ITEM, Codec.intRange(-MOST, MOST)).synced(Codec.intRange(-MOST, MOST), true).build();

    private Looks() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(LOOKS));
    }

    public static int of(Player player) {
        int sum = 0;
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (Layering.wornOver(player, kind) == null) {
                sum += of(Wounds.worn(player, kind));
            }
        }
        if (bare(player, EquipmentSlotKind.SHIRT, EquipmentSlotKind.CHAINMAIL, EquipmentSlotKind.CUIRASS)) {
            sum += NAKED;
        }
        if (bare(player, EquipmentSlotKind.TROUSERS, EquipmentSlotKind.CHAUSSES, EquipmentSlotKind.GREAVES)) {
            sum += NAKED;
        }
        return Math.clamp(sum + Eye.soiled(Soiling.visible(player, Soiling.DIRT), Soiling.visible(player, Soiling.BLOOD)), -MOST, MOST);
    }

    private static boolean bare(Player player, EquipmentSlotKind... kinds) {
        for (EquipmentSlotKind kind : kinds) {
            if (!Wounds.worn(player, kind).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static int of(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Integer looks = stack.typeHolder().getData(LOOKS);
        var dye = stack.get(DataComponents.DYED_COLOR);
        return Eye.worn((looks == null ? 0 : looks) + (dye != null && Eye.vivid(dye.rgb()) ? 1 : 0),
                stack.isDamageableItem() ? (float) stack.getDamageValue() / stack.getMaxDamage() : 0);
    }

    static final class Eye {
        private Eye() {
        }

        static int worn(int looks, float damage) {
            return damage > 0.75F ? Math.min(0, looks) - 2 : damage > 0.4F ? looks > 0 ? looks / 2 : looks - 1 : looks;
        }

        static boolean vivid(int rgb) {
            int red = rgb >> 16 & 255;
            int green = rgb >> 8 & 255;
            int blue = rgb & 255;
            int most = Math.max(red, Math.max(green, blue));
            return most >= 110 && most - Math.min(red, Math.min(green, blue)) >= most * VIVID;
        }

        static int soiled(double dirt, double blood) {
            return (dirt >= Soiling.FILTHY_AT ? FILTHY : dirt >= Soiling.DIRTY_AT ? DIRTY : 0)
                    + (blood >= Soiling.SOAKED_IN_BLOOD_AT ? SOAKED_IN_BLOOD : blood >= Soiling.BLOODY_AT ? BLOODY : 0);
        }
    }
}
