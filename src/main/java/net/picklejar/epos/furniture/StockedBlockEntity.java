package net.picklejar.epos.furniture;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.entity.Theft;
import org.jspecify.annotations.Nullable;

public abstract class StockedBlockEntity extends BlockEntity {
    private @Nullable ResourceKey<LootTable> stock;
    private long seed;
    private @Nullable Identifier land;

    protected StockedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract void fill(List<ItemStack> items, RandomSource random);

    public abstract List<ItemStack> holds();

    public void stock(ResourceKey<LootTable> table, long seed, Identifier land) {
        this.stock = table;
        this.seed = seed;
        this.land = land;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (stock != null && level instanceof ServerLevel server) {
            LootTable table = server.getServer().reloadableRegistries().getLootTable(stock);
            stock = null;
            List<ItemStack> items = table.getRandomItems(new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                    .withOptionalParameter(GearLoot.LAND, land).create(GearLoot.HOUSE), seed);
            items.forEach(Theft::own);
            fill(items, RandomSource.create(seed));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        stock = input.read("Stock", ResourceKey.codec(Registries.LOOT_TABLE)).orElse(null);
        seed = input.getLongOr("StockSeed", 0L);
        land = input.read("StockLand", Identifier.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (stock != null) {
            output.store("Stock", ResourceKey.codec(Registries.LOOT_TABLE), stock);
            output.putLong("StockSeed", seed);
            output.storeNullable("StockLand", Identifier.CODEC, land);
        }
    }
}
