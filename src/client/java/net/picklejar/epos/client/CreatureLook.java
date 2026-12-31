package net.picklejar.epos.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.anim.BoneAnimations;
import net.picklejar.epos.entity.creature.CreatureKind;

public record CreatureLook(Identifier model, Identifier texture, Optional<Identifier> glow, Optional<Identifier> animations, float scale,
        float shadow, float walkStep, float runStep, float runsFrom) {
    public static final Identifier RELOAD = Identifier.fromNamespaceAndPath(Epos.MODID, "creature_looks");

    private static final Codec<CreatureLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("model").forGetter(CreatureLook::model),
            Identifier.CODEC.fieldOf("texture").forGetter(CreatureLook::texture),
            Identifier.CODEC.optionalFieldOf("glow").forGetter(CreatureLook::glow),
            Identifier.CODEC.optionalFieldOf("animations").forGetter(CreatureLook::animations),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("scale", 1F).forGetter(CreatureLook::scale),
            ExtraCodecs.NON_NEGATIVE_FLOAT.optionalFieldOf("shadow", 0.7F).forGetter(CreatureLook::shadow),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("walk_step", 1.8F).forGetter(CreatureLook::walkStep),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("run_step", 3.5F).forGetter(CreatureLook::runStep),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("runs_from", 0.12F).forGetter(CreatureLook::runsFrom)
    ).apply(instance, CreatureLook::new));

    private static final Map<Identifier, CreatureLook> LOOKS = new HashMap<>();
    private static final Map<Identifier, CreatureModel> MODELS = new HashMap<>();

    public static final class Loader implements ResourceManagerReloadListener {
        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            LOOKS.clear();
            MODELS.clear();
            BoneAnimations.clear();
        }
    }

    static CreatureLook of(HolderLookup.Provider registries, Identifier creature) {
        CreatureLook known = LOOKS.get(creature);
        if (known == null) {
            known = load(registries, creature);
            LOOKS.put(creature, known);
        }
        return known;
    }

    private static CreatureLook load(HolderLookup.Provider registries, Identifier creature) {
        for (Identifier id : CreatureKind.line(registries, creature)) {
            Identifier file = id.withPath(path -> "mob_looks/" + path + ".json");
            if (Minecraft.getInstance().getResourceManager().getResource(file).isEmpty()) {
                continue;
            }
            try {
                return CODEC.parse(JsonOps.INSTANCE, read(file)).getOrThrow().animatedAs(id);
            } catch (IOException | RuntimeException problem) {
                Epos.LOGGER.warn("Could not read " + file + ": " + problem);
            }
        }
        Epos.LOGGER.warn("Creature " + creature + " has no look, neither have its parents");
        return new CreatureLook(creature, creature.withPrefix("entity/"), Optional.empty(), Optional.of(creature), 1, 0.7F, 1.8F, 3.5F, 0.12F);
    }

    private CreatureLook animatedAs(Identifier id) {
        return new CreatureLook(model, texture, glow, Optional.of(animations.orElse(id)), scale, shadow, walkStep, runStep, runsFrom);
    }

    static CreatureModel model(Identifier model) {
        return MODELS.computeIfAbsent(model, id -> {
            try {
                BlockbenchModel.Baked baked = BlockbenchModel.read(read(id.withPath(path -> "mob_models/" + path + ".bbmodel")));
                return new CreatureModel(baked.root(), baked.bones());
            } catch (IOException | RuntimeException problem) {
                Epos.LOGGER.warn("Could not read creature model " + id + ": " + problem);
                return CreatureModel.empty();
            }
        });
    }

    private static JsonObject read(Identifier file) throws IOException {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    static Identifier texture(Identifier name) {
        return name.withPath(path -> "textures/" + path + ".png");
    }
}
