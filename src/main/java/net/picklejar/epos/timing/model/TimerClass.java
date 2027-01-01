package net.picklejar.epos.timing.model;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

public enum TimerClass {
    CONTAINER("epos:container", 25, ExecutorType.VANILLA_USE, 0.0),
    WORKSTATION("epos:workstation", 25, ExecutorType.VANILLA_USE, 0.0),
    BED("epos:bed", 25, ExecutorType.VANILLA_USE),
    MOUNT("epos:mount", 20, ExecutorType.VANILLA_USE),
    TILL("epos:till", 20, ExecutorType.VANILLA_USE),
    PATH("epos:path", 20, ExecutorType.VANILLA_USE),
    PLANT("epos:plant", 20, ExecutorType.VANILLA_USE),
    BONE_MEAL("epos:bone_meal", 20, ExecutorType.VANILLA_USE),
    HARVEST("epos:harvest", 20, ExecutorType.VANILLA_USE),
    HANG("epos:hang", 20, ExecutorType.VANILLA_USE),
    SHEAR("epos:shear", 20, ExecutorType.VANILLA_USE),
    MILK("epos:milk", 20, ExecutorType.VANILLA_USE),
    PLACE_BLOCK("epos:place_block", 10, ExecutorType.VANILLA_USE, 0.0),
    BUCKET("epos:bucket", 15, ExecutorType.VANILLA_USE, 0.0),
    HEW("epos:hew", 40, ExecutorType.VANILLA_USE),
    CHOP("epos:chop", 24, ExecutorType.CUSTOM),
    KINDLE("epos:kindle", 30, ExecutorType.CUSTOM),
    STIR("epos:stir", 40, ExecutorType.CUSTOM),
    BEAT("epos:beat", 30, ExecutorType.CUSTOM),
    GATHER("epos:gather", 16, ExecutorType.VANILLA_USE, 0.5),
    WEAVE("epos:weave", 20, ExecutorType.CUSTOM),
    SCRAPE("epos:scrape", 10, ExecutorType.CUSTOM),
    SMITHING("epos:smithing", 10, ExecutorType.CUSTOM);

    private static final int BLOW_LANDS = 3;
    private static final Map<Identifier, TimerClass> BY_ID = new HashMap<>();

    static {
        for (TimerClass tc : values()) {
            BY_ID.put(tc.id, tc);
        }
    }

    private final Identifier id;
    private final int baseTicks;
    private final ExecutorType executorType;
    private final double resultAt;
    private TagKey<Block> blockTag;
    private TagKey<Item> itemTag;
    private TagKey<EntityType<?>> entityTypeTag;

    TimerClass(String id, int baseTicks, ExecutorType executorType) {
        this(id, baseTicks, executorType, 1.0);
    }

    TimerClass(String id, int baseTicks, ExecutorType executorType, double resultAt) {
        String[] parts = id.split(":");
        this.id = Identifier.fromNamespaceAndPath(parts[0], parts[1]);
        this.baseTicks = baseTicks;
        this.executorType = executorType;
        this.resultAt = resultAt;
    }

    private void ensureTags() {
        if (blockTag != null) return;
        String tagPath = "timer/" + id.getPath();
        Identifier tagId = Identifier.fromNamespaceAndPath(id.getNamespace(), tagPath);
        this.blockTag = TagKey.create(BuiltInRegistries.BLOCK.key(), tagId);
        this.itemTag = TagKey.create(BuiltInRegistries.ITEM.key(), tagId);
        this.entityTypeTag = TagKey.create(BuiltInRegistries.ENTITY_TYPE.key(), tagId);
    }

    public TagKey<Block> getBlockTag() { ensureTags(); return blockTag; }

    public TagKey<Item> getItemTag() { ensureTags(); return itemTag; }

    public TagKey<EntityType<?>> getEntityTypeTag() { ensureTags(); return entityTypeTag; }

    public boolean strikes() {
        return switch (this) {
            case HEW, CHOP, KINDLE, BEAT, STIR, WEAVE, SCRAPE, TILL, PATH, SHEAR -> true;
            default -> false;
        };
    }

    public boolean heavy() {
        return switch (this) {
            case HEW, CHOP, TILL, PATH -> true;
            default -> false;
        };
    }

    public boolean bends() {
        return switch (this) {
            case GATHER, HARVEST, KINDLE, BEAT, STIR, PLANT, BONE_MEAL, HANG, MILK -> true;
            default -> false;
        };
    }

    public boolean blow(long left, int every) {
        return strikes() && left >= BLOW_LANDS && (left - BLOW_LANDS) % Math.max(BLOW_LANDS * 2, every) == 0;
    }

    public double getResultAt() {
        return resultAt;
    }

    public Identifier getId() {
        return id;
    }

    public int getBaseTicks() {
        return baseTicks;
    }

    public ExecutorType getExecutorType() {
        return executorType;
    }

    public static TimerClass getById(Identifier id) {
        return BY_ID.get(id);
    }

    public static TimerClass getByBlockTag(TagKey<Block> tag) {
        for (TimerClass tc : values()) {
            if (tc.blockTag.equals(tag)) return tc;
        }
        return null;
    }

    public static TimerClass getByItemTag(TagKey<Item> tag) {
        for (TimerClass tc : values()) {
            if (tc.itemTag.equals(tag)) return tc;
        }
        return null;
    }

    public static TimerClass getByEntityTypeTag(TagKey<EntityType<?>> tag) {
        for (TimerClass tc : values()) {
            if (tc.entityTypeTag.equals(tag)) return tc;
        }
        return null;
    }

    public enum ExecutorType {
        VANILLA_USE,
        CUSTOM
    }
}
