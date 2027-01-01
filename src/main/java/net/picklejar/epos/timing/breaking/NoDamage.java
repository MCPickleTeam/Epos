package net.picklejar.epos.timing.breaking;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.epos.Epos;
import net.picklejar.epos.settings.Features;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;

public final class NoDamage {
    record When(List<String> without, Boolean bareHand, Boolean weakTool, Double strengthBelow) {
        private static final Set<String> KEYS = Set.of("without", "bare_hand", "weak_tool", "strength_below");

        static When read(JsonObject json) {
            for (String key : json.keySet()) {
                if (!KEYS.contains(key)) {
                    throw new IllegalArgumentException("unknown condition '" + key + "'");
                }
            }
            if (json.isEmpty()) {
                throw new IllegalArgumentException("'when' has no conditions");
            }
            return new When(json.has("without") ? names(json.get("without")) : List.of(),
                    json.has("bare_hand") ? json.get("bare_hand").getAsBoolean() : null,
                    json.has("weak_tool") ? json.get("weak_tool").getAsBoolean() : null,
                    json.has("strength_below") ? json.get("strength_below").getAsDouble() : null);
        }

        boolean met(Predicate<String> held, boolean bare, boolean weak, double strength) {
            return without.stream().noneMatch(held)
                    && (bareHand == null || bareHand == bare)
                    && (weakTool == null || weakTool == weak)
                    && (strengthBelow == null || strength < strengthBelow);
        }
    }

    record Rule(List<String> blocks, List<String> except, When when) {
        static Rule read(JsonObject json) {
            if (json.has("enabled") && !json.get("enabled").getAsBoolean()) {
                return null;
            }
            if (!json.has("blocks") || !json.has("when")) {
                throw new IllegalArgumentException("needs 'blocks' and 'when'");
            }
            return new Rule(names(json.get("blocks")), json.has("except") ? names(json.get("except")) : List.of(),
                    When.read(json.getAsJsonObject("when")));
        }

        boolean covers(Predicate<String> block) {
            return blocks.stream().anyMatch(block) && except.stream().noneMatch(block);
        }
    }

    private static final Map<String, TagKey<Block>> TOOLS = Map.of(
            "pickaxe", BlockTags.MINEABLE_WITH_PICKAXE,
            "axe", BlockTags.MINEABLE_WITH_AXE,
            "shovel", BlockTags.MINEABLE_WITH_SHOVEL,
            "hoe", BlockTags.MINEABLE_WITH_HOE);

    private static volatile List<Rule> rules = List.of();

    private NoDamage() {
    }

    static List<String> names(JsonElement json) {
        JsonArray all = new JsonArray();
        if (json.isJsonArray()) {
            all = json.getAsJsonArray();
        } else {
            all.add(json);
        }
        return all.asList().stream().map(JsonElement::getAsString).toList();
    }

    public static boolean stops(ServerPlayer player, BlockState state) {
        if (rules.isEmpty() || !Features.on(Features.Feature.NO_DAMAGE_RULES)) {
            return false;
        }
        ItemStack tool = player.getMainHandItem();
        for (Rule rule : rules) {
            if (rule.covers(what -> is(state, what)) && rule.when().met(what -> is(tool, what), BlockBreaking.bareHanded(tool),
                    state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state), Skills.level(player, Skill.STRENGTH))) {
                return true;
            }
        }
        return false;
    }

    static boolean is(BlockState state, String what) {
        return what.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, Identifier.parse(what.substring(1))))
                : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(what);
    }

    private static boolean is(ItemStack stack, String what) {
        TagKey<Block> mines = TOOLS.get(what);
        if (mines != null) {
            Tool tool = stack.get(DataComponents.TOOL);
            return tool != null && tool.rules().stream().anyMatch(rule -> rule.speed().orElse(0F) > 1
                    && rule.blocks().unwrapKey().filter(mines::equals).isPresent());
        }
        return what.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(what.substring(1))))
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(what);
    }

    private static void check(Rule rule) {
        rule.blocks().forEach(NoDamage::parse);
        rule.except().forEach(NoDamage::parse);
        rule.when().without().stream().filter(what -> !TOOLS.containsKey(what)).forEach(what -> {
            if (!what.contains(":")) {
                throw new IllegalArgumentException("'" + what + "' is neither a tool (" + String.join(", ", TOOLS.keySet().stream().sorted().toList())
                        + ") nor an item or #tag");
            }
            parse(what);
        });
    }

    private static void parse(String what) {
        Identifier.parse(what.startsWith("#") ? what.substring(1) : what);
    }

    static final class Loader extends SimplePreparableReloadListener<List<Rule>> {
        private static final String FOLDER = "epos_timers/no_damage";

        @Override
        protected List<Rule> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Rule> found = new ArrayList<>();
            resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    Rule rule = Rule.read(JsonParser.parseReader(reader).getAsJsonObject());
                    if (rule != null) {
                        check(rule);
                        found.add(rule);
                    }
                } catch (Exception exception) {
                    Epos.LOGGER.warn("Bad no damage rule " + file + ": " + exception.getMessage());
                }
            });
            return found;
        }

        @Override
        protected void apply(List<Rule> loaded, ResourceManager resources, ProfilerFiller profiler) {
            rules = List.copyOf(loaded);
        }
    }
}
