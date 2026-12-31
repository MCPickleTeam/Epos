package net.picklejar.ignemadferrum.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.Smithing;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import net.picklejar.ignemadferrum.vat.VatBlock;

import java.util.List;

public final class Carrying {
    public static final TagKey<Block> CARRIED = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "carried"));

    private Carrying() {
    }

    public interface Load {
        List<Component> load();

        default boolean tooHot(Level level) {
            return false;
        }
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Carrying::onUse);
    }

    public static boolean lifts(Player player, BlockPos pos, ItemStack hand) {
        return hand.isEmpty() && player.isSecondaryUseActive() && player.mayBuild() && player.level().getBlockState(pos).is(CARRIED);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && !event.getLevel().isClientSide() && lift(event.getEntity(), event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    public static boolean lift(Player player, BlockPos pos) {
        if (!lifts(player, pos, player.getMainHandItem())) {
            return false;
        }
        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        BlockEntity held = level.getBlockEntity(pos);
        if (held instanceof Load load && load.tooHot(level)) {
            Smithing.burn(player);
            return true;
        }
        ItemStack stack = new ItemStack(state.getBlock());
        if (held != null) {
            pack(stack, held, level.registryAccess());
            level.removeBlockEntity(pos);
        }
        level.removeBlock(pos, false);
        level.playSound(null, pos, state.getSoundType(level, pos, player).getBreakSound(), SoundSource.BLOCKS, 0.5F, 1.1F);
        player.getInventory().placeItemBackInInventory(stack);
        return true;
    }

    public static boolean pack(ItemStack stack, BlockEntity held, HolderLookup.Provider registries) {
        CompoundTag kept = held.saveCustomOnly(registries);
        BlockEntity empty = held.getBlockState().getBlock() instanceof EntityBlock block ? block.newBlockEntity(held.getBlockPos(), held.getBlockState()) : null;
        if (empty != null && empty.saveCustomOnly(registries).equals(kept)) {
            return false;
        }
        stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(held.getType(), kept));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return true;
    }

    public static boolean kept(ItemStack stack) {
        return TongsItem.loaded(stack) || VatBlock.filled(stack);
    }

    public static List<Component> load(ItemStack stack, HolderLookup.Provider registries) {
        TypedEntityData<?> kept = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (kept == null || !(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof EntityBlock block)) {
            return List.of();
        }
        BlockEntity held = block.newBlockEntity(BlockPos.ZERO, item.getBlock().defaultBlockState());
        return held instanceof Load load && kept.loadInto(held, registries) ? load.load() : List.of();
    }
}
