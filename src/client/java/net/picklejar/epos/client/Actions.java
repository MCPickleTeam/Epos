package net.picklejar.epos.client;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.furniture.BenchBlock;
import net.picklejar.epos.furniture.CasementBlock;
import net.picklejar.epos.furniture.FettersBlock;
import net.picklejar.epos.furniture.LyingItems;
import net.picklejar.epos.furniture.LyingItemsEntity;
import net.picklejar.epos.furniture.SeatBlock;
import net.picklejar.epos.furniture.ShelfBlockEntity;
import net.picklejar.epos.item.Carrying;
import net.picklejar.epos.smithing.AnvilBlock;
import net.picklejar.epos.smithing.AssemblyBenchBlock;
import net.picklejar.epos.smithing.BellowsBlock;
import net.picklejar.epos.smithing.CrateBlock;
import net.picklejar.epos.smithing.FiberRackBlockEntity;
import net.picklejar.epos.smithing.MillstoneBlockEntity;
import net.picklejar.epos.smithing.MouldBlockEntity;
import net.picklejar.epos.vat.KettleBlockEntity;
import net.picklejar.epos.vat.VatBlock;
import net.picklejar.epos.vat.VatBlockEntity;
import net.picklejar.epos.wood.ChoppingBlockEntity;
import net.picklejar.epos.wood.FirewoodBlock;
import net.picklejar.epos.worldgen.BerryThicketBlock;
import net.picklejar.epos.worldgen.GroundLitterBlock;
import net.picklejar.epos.worldgen.WildBerryBlock;
import org.jspecify.annotations.Nullable;

public final class Actions {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(Epos.MODID, "actions");
    private static final String FOLDER = "epos_actions";
    private static final int THEFT = 0xE8483A;

    private record Rule(List<String> blocks, Map<String, String> when, String say) {
        private static final Codec<Rule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.listOf().fieldOf("blocks").forGetter(Rule::blocks),
                Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("when", Map.of()).forGetter(Rule::when),
                Codec.STRING.fieldOf("say").forGetter(Rule::say)
        ).apply(instance, Rule::new));

        private boolean fits(BlockState state) {
            return blocks.stream().anyMatch(one -> one.startsWith("#")
                    ? state.is(TagKey.create(Registries.BLOCK, Identifier.parse(one.substring(1))))
                    : state.typeHolder().is(Identifier.parse(one)))
                    && when.entrySet().stream().allMatch(one -> has(state, one.getKey(), one.getValue()));
        }

        private static boolean has(BlockState state, String name, String value) {
            Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
            return property != null && named(state, property).equals(value);
        }

        private static <T extends Comparable<T>> String named(BlockState state, Property<T> property) {
            return property.getName(state.getValue(property));
        }
    }

    private static volatile List<Rule> rules = List.of();

    private Actions() {
    }

    static @Nullable Component of(Player player, BlockPos pos, BlockHitResult hit) {
        BlockState state = player.level().getBlockState(pos);
        ItemStack held = player.getMainHandItem();
        for (Rule rule : rules) {
            if (rule.fits(state)) {
                return Component.translatable(rule.say());
            }
        }
        var entity = player.level().getBlockEntity(pos);
        boolean free = !(held.getItem() instanceof BlockItem);
        if (entity instanceof ShelfBlockEntity shelf) {
            return held.isEmpty() ? take(shelf.aimed(hit)) : say("put");
        }
        if (entity instanceof LyingItemsEntity lying) {
            return free && !lying.items().isEmpty() ? take(lying.items().getLast()) : null;
        }
        if (entity instanceof ChoppingBlockEntity block) {
            return held.isEmpty() ? take(block.held()) : null;
        }
        if (entity instanceof VatBlockEntity vat) {
            return !held.isEmpty() ? null : say(!state.getValue(VatBlock.CLOSED) && vat.items().stream().anyMatch(one -> !one.isEmpty()) ? "take" : "look");
        }
        if (entity instanceof KettleBlockEntity kettle) {
            return !held.isEmpty() ? null : kettle.made().isEmpty() ? say("look") : take(kettle.made());
        }
        if (entity instanceof MouldBlockEntity mould) {
            return held.isEmpty() ? take(mould.ingot()) : null;
        }
        if (entity instanceof MillstoneBlockEntity mill) {
            return held.isEmpty() && !mill.input().isEmpty() ? say("turn") : null;
        }
        if (entity instanceof FiberRackBlockEntity rack) {
            return held.isEmpty() ? take(rack.last()) : null;
        }
        return switch (state.getBlock()) {
            case CasementBlock one -> say(state.getValue(CasementBlock.OPEN) ? "close" : "open");
            case SeatBlock one -> say("sit");
            case BenchBlock one -> say("sit");
            case CrateBlock one -> say("open");
            case FettersBlock one -> player.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(2), other -> Captivity.of(other) instanceof Captivity.Bonds bonds && bonds.at().equals(pos)).isEmpty()
                    ? say("lock") : say("free");
            case AnvilBlock one -> say("work");
            case AssemblyBenchBlock one -> say("work");
            case BellowsBlock one -> say("pump");
            case LyingItems one -> null;
            case GroundLitterBlock one -> free ? say("take") : null;
            case FirewoodBlock one -> free ? say("take") : null;
            case WildBerryBlock one -> state.getValue(WildBerryBlock.AGE) >= 2 ? say("pick") : null;
            case BerryThicketBlock one -> state.getValue(BerryThicketBlock.AGE) >= 3 ? say("pick") : null;
            default -> state.getMenuProvider(player.level(), pos) != null ? say("open") : null;
        };
    }

    static @Nullable Component sneaking(Player player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (!player.getMainHandItem().isEmpty()) {
            return null;
        }
        if (state.is(Carrying.CARRIED)) {
            return player.mayBuild() ? say("lift") : null;
        }
        if (state.getBlock() instanceof VatBlock) {
            return say(state.getValue(VatBlock.AXIS).isHorizontal() ? "stand" : state.getValue(VatBlock.CLOSED) ? "open" : "close");
        }
        return player.level().getBlockEntity(pos) instanceof MillstoneBlockEntity mill && !mill.input().isEmpty() ? say("take") : null;
    }

    static Component say(String what) {
        return Component.translatable("action.epos." + what);
    }

    static Component crime(Component what) {
        return what.copy().withColor(THEFT);
    }

    static @Nullable Component take(ItemStack stack) {
        return stack.isEmpty() ? null : Theft.owned(stack) ? crime(Component.translatable("action.epos.steal_one", stack.getHoverName())) : Component.translatable("action.epos.take_one", stack.getHoverName());
    }

    public static final class Loader implements ResourceManagerReloadListener {
        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            List<Rule> read = new ArrayList<>();
            for (Map.Entry<Identifier, Resource> file : manager.listResources(FOLDER, path -> path.getPath().endsWith(".json")).entrySet()) {
                try (Reader reader = file.getValue().openAsReader()) {
                    read.addAll(Rule.CODEC.listOf().parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow());
                } catch (IOException | RuntimeException exception) {
                    Epos.LOGGER.warn("Bad actions in " + file.getKey() + ": " + exception.getMessage());
                }
            }
            rules = List.copyOf(read);
        }
    }
}
