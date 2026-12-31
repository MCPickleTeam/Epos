package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.world.entity.Interaction;
import net.minecraft.core.component.DataComponents;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.skills.Skills;
import net.picklejar.ignemadferrum.skills.Skill;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.picklejar.ignemadferrum.combat.Exposure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.LoggerFactory;

public class TimerResolver {
    private static TimerResolver instance;

    public static TimerResolver instance() {
        if (instance == null) {
            instance = new TimerResolver();
            BuiltInBindings.registerAll(instance);
        }
        return instance;
    }

    private final List<TimerBinding> bindings = new ArrayList<>();
    private final List<Identifier> exemptBlockIds = new ArrayList<>();
    private final List<TagKey<Block>> exemptBlockTags = new ArrayList<>();
    private final List<Identifier> exemptItemIds = new ArrayList<>();
    private final List<TagKey<Item>> exemptItemTags = new ArrayList<>();
    private final List<Identifier> exemptEntityIds = new ArrayList<>();
    private final List<TagKey<EntityType<?>>> exemptEntityTags = new ArrayList<>();
    private final List<BiPredicate<ItemStack, Player>> exemptItemPredicates = new ArrayList<>();

    private final Map<String, Double> configClassMultipliers = new ConcurrentHashMap<>();
    private final Map<String, Double> configTargetMultipliers = new ConcurrentHashMap<>();
    private volatile Map<String, Double> configResultAt = Map.of();
    private volatile Map<String, String> timedItems = Map.of();
    private double globalMultiplier = 1.0;

    public void addBinding(TimerBinding binding) {
        bindings.add(binding);
    }

    public void addBindingFirst(TimerBinding binding) {
        priority.add(binding);
    }

    private final List<TimerBinding> priority = new ArrayList<>();

    public void addBindingByBlockTag(TagKey<Block> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .blockTag(tag).multiplier(multiplier).build());
    }

    public void addBindingByItemTag(TagKey<Item> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .itemTag(tag).multiplier(multiplier).build());
    }

    public void addBindingByEntityTypeTag(TagKey<EntityType<?>> tag, TimerClass timerClass, double multiplier) {
        addBinding(TimerBinding.builder().target(timerClass)
                .entityTypeTag(tag).multiplier(multiplier).build());
    }

    public void exemptBlock(Identifier id) {
        exemptBlockIds.add(id);
    }

    public void exemptBlock(TagKey<Block> tag) {
        exemptBlockTags.add(tag);
    }

    public void exemptItem(Identifier id) {
        exemptItemIds.add(id);
    }

    public void exemptItem(TagKey<Item> tag) {
        exemptItemTags.add(tag);
    }

    public void exemptItemPredicate(BiPredicate<ItemStack, Player> predicate) {
        exemptItemPredicates.add(predicate);
    }

    public void exemptEntity(Identifier id) {
        exemptEntityIds.add(id);
    }

    public void exemptEntity(TagKey<EntityType<?>> tag) {
        exemptEntityTags.add(tag);
    }

    public void setClassMultiplier(String className, double multiplier) {
        configClassMultipliers.put(className, multiplier);
    }

    public void setTargetMultiplier(String targetId, double multiplier) {
        configTargetMultipliers.put(targetId, multiplier);
    }

    public void setGlobalMultiplier(double multiplier) {
        this.globalMultiplier = multiplier;
    }

    public void setResultAt(Map<String, Double> shares) {
        configResultAt = shares == null ? Map.of() : Map.copyOf(shares);
    }

    public void setTimedItems(Map<String, String> items) {
        timedItems = items == null ? Map.of() : Map.copyOf(items);
    }

    public Map<String, String> getTimedItems() {
        return timedItems;
    }

    public Map<String, Double> getClassMultipliers() {
        return configClassMultipliers;
    }

    public Map<String, Double> getTargetMultipliers() {
        return configTargetMultipliers;
    }

    public double getGlobalMultiplier() {
        return globalMultiplier;
    }

    public TimerResolution resolve(InteractionContext context) {
        TimerResolution found = find(context);
        return found == null ? null : found.stretched(Exposure.work(context.player()) * practice(context.player(), found.timerClass()));
    }

    private static double practice(Player player, TimerClass work) {
        Skill skill = work.heavy() ? Skill.STRENGTH : Skill.AGILITY;
        double shorter = (Skills.level(player, skill) - 1) * ModConfigs.getTiming().getSkillPerLevel();
        return Math.clamp(1 - shorter, 0.3, 1.0);
    }

    private TimerResolution find(InteractionContext context) {
        for (TimerBinding binding : priority) {
            if (binding.matches(context)) {
                TimerClass timerClass = binding.getTimerClass();
                double multiplier = binding.getMultiplier() * globalMultiplier;
                Double classMult = configClassMultipliers.get(timerClass.getId().getPath());
                if (classMult != null) {
                    multiplier *= classMult;
                }
                return timed(timerClass, multiplier, Math.max(0, (int) Math.round(timerClass.getBaseTicks() * multiplier)));
            }
        }
        if (isExempt(context)) {
            return null;
        }

        TimerResolution configResult = resolveByConfigTimedItem(context);
        if (configResult != null) return configResult;

        TimerResolution tagResult = resolveByTag(context);
        if (tagResult != null) return tagResult;

        for (TimerBinding binding : bindings) {
            if (binding.matches(context)) {
                TimerClass timerClass = binding.getTimerClass();
                int baseTicks = timerClass.getBaseTicks();

                double multiplier = binding.getMultiplier();
                String className = timerClass.getId().getPath();
                Double classMult = configClassMultipliers.get(className);
                if (classMult != null) {
                    multiplier *= classMult;
                }
                multiplier *= globalMultiplier;

                int ticks = Math.max(0, (int)Math.round(baseTicks * multiplier));
                return timed(timerClass, multiplier, ticks);
            }
        }

        return null;
    }

    private TimerResolution resolveByConfigTimedItem(InteractionContext context) {
        if (context.stack().isEmpty()) return null;

        Item item = context.stack().getItem();
        Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
        String itemIdString = itemId.toString();

        String timerClassId = timedItems.get(itemIdString);
        if (timerClassId == null) return null;

        TimerClass timerClass = TimerClass.getById(Identifier.tryParse(timerClassId));
        if (timerClass == null) {
            LoggerFactory.getLogger(TimerResolver.class)
                    .warn("Unknown timer class '{}' for timed item '{}'", timerClassId, itemIdString);
            return null;
        }

        return createResolution(timerClass, 1.0);
    }

    private TimerResolution resolveByTag(InteractionContext context) {
        for (TimerClass timerClass : TimerClass.values()) {
            if (context.hasBlockTarget()) {
                var blockState = context.player().level().getBlockState(context.targetPos());
                if (blockState.is(timerClass.getBlockTag())) {
                    return createResolution(timerClass, 1.0);
                }
            }
            if (!context.stack().isEmpty() && context.stack().is(timerClass.getItemTag())) {
                return createResolution(timerClass, 1.0);
            }
            if (context.hasEntityTarget()) {
                var entity = context.targetEntity();
                if (entity.typeHolder().is(timerClass.getEntityTypeTag())) {
                    return createResolution(timerClass, 1.0);
                }
            }
        }
        return null;
    }

    private TimerResolution timed(TimerClass timerClass, double multiplier, int ticks) {
        double share = configResultAt.getOrDefault(timerClass.getId().getPath(), timerClass.getResultAt());
        return new TimerResolution(timerClass, multiplier, ticks, (int) Math.round(ticks * Math.clamp(share, 0.0, 1.0)));
    }

    private TimerResolution createResolution(TimerClass timerClass, double bindingMultiplier) {
        int baseTicks = timerClass.getBaseTicks();
        double multiplier = bindingMultiplier;
        String className = timerClass.getId().getPath();
        Double classMult = configClassMultipliers.get(className);
        if (classMult != null) {
            multiplier *= classMult;
        }
        multiplier *= globalMultiplier;
        int ticks = Math.max(0, (int)Math.round(baseTicks * multiplier));
        return timed(timerClass, multiplier, ticks);
    }

    private boolean isExempt(InteractionContext context) {
        if (!context.stack().isEmpty() && context.stack().has(DataComponents.CUSTOM_DATA) || context.hasEntityTarget() && context.targetEntity() instanceof Interaction) {
            return true;
        }
        if (context.hasBlockTarget()) {
            var blockState = context.player().level().getBlockState(context.targetPos());
            Identifier blockId = BuiltInRegistries.BLOCK.getKey(blockState.getBlock());
            if (exemptBlockIds.contains(blockId)) return true;
            for (TagKey<Block> tag : exemptBlockTags) {
                if (blockState.is(tag)) return true;
            }
        }
        if (!context.stack().isEmpty()) {
            Item item = context.stack().getItem();
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            if (exemptItemIds.contains(itemId)) return true;
            for (TagKey<Item> tag : exemptItemTags) {
                if (context.stack().is(tag)) return true;
            }
            for (BiPredicate<ItemStack, Player> predicate : exemptItemPredicates) {
                if (predicate.test(context.stack(), context.player())) return true;
            }
        }
        if (context.hasEntityTarget()) {
            Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(context.targetEntity().getType());
            if (exemptEntityIds.contains(entityId)) return true;
        }
        return false;
    }

    public record TimerResolution(TimerClass timerClass, double multiplier, int ticks, int work) {
        public int rest() {
            return ticks - work;
        }

        private TimerResolution stretched(double by) {
            return ticks <= 0 || by == 1 ? this
                    : new TimerResolution(timerClass, multiplier * by, (int) Math.round(ticks * by), (int) Math.round(work * by));
        }
    }
}
