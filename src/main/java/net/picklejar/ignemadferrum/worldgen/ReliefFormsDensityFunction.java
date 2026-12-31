package net.picklejar.ignemadferrum.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.picklejar.ignemadferrum.common.worldgen.ParamField;

public final class ReliefFormsDensityFunction implements DensityFunction.SimpleFunction {
    private static final double HIGHEST = 4096.0;
    public static final KeyDispatchDataCodec<ReliefFormsDensityFunction> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    RegistryCodecs.homogeneousList(Registries.DENSITY_FUNCTION).fieldOf("forms").forGetter(function -> function.tag),
                    DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("carve").forGetter(function -> Optional.ofNullable(function.carved)),
                    Codec.DOUBLE.optionalFieldOf("driest", -HIGHEST).forGetter(function -> function.driest)
            ).apply(instance, (tag, land, driest) -> new ReliefFormsDensityFunction(tag, null, land.orElse(null), driest))));

    private final HolderSet<DensityFunction> tag;
    private final List<Form> forms;
    private final DensityFunction carved;
    private final double driest;
    private volatile Slots slots;

    private ReliefFormsDensityFunction(HolderSet<DensityFunction> tag, List<Form> forms, DensityFunction carved, double driest) {
        this.tag = tag;
        this.forms = forms;
        this.carved = carved;
        this.driest = driest;
    }

    @Override
    public double compute(FunctionContext context) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        List<Form> known = forms == null ? listed() : forms;
        Slots current = slots;
        if (current == null || current.map() != runtime.map()) {
            current = slots(runtime.map(), known);
            slots = current;
        }
        ParamField.Sample land = runtime.map().landAt(context, runtime.seed());
        double ground = carved == null ? 0.0 : carved.compute(context);
        if (carved != null && ground <= driest) {
            return ground;
        }
        double height = 0.0;
        for (int index = 0; index < current.places().length; index++) {
            double strength = land.value(TerrumbraMapData.FIRST_FORM + index);
            if (carved == null ? strength > 0.0 : strength < 0.0) {
                height += strength * known.get(current.places()[index]).shape().compute(context);
            }
        }
        return carved == null ? height : height == 0.0 ? ground : Math.max(driest, ground + height);
    }

    private static Slots slots(TerrumbraMapData map, List<Form> known) {
        List<Identifier> used = map.forms();
        int[] places = new int[used.size()];
        for (int index = 0; index < places.length; index++) {
            Identifier id = used.get(index);
            places[index] = -1;
            for (int place = 0; place < known.size(); place++) {
                if (known.get(place).id().equals(id)) {
                    places[index] = place;
                }
            }
            if (places[index] < 0) {
                throw new IllegalStateException("Relief form " + id + " is used by a biome but is not in the tag epos:relief_forms");
            }
        }
        return new Slots(map, places);
    }

    private List<Form> listed() {
        List<Form> list = new ArrayList<>();
        Set<Identifier> seen = new HashSet<>();
        tag.forEach(holder -> holder.unwrapKey().filter(key -> seen.add(key.identifier()))
                .ifPresent(key -> list.add(new Form(key.identifier(), holder.value()))));
        return list;
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        List<Form> source = forms == null ? listed() : forms;
        return visitor.apply(new ReliefFormsDensityFunction(tag,
                source.stream().map(form -> new Form(form.id(), form.shape().mapAll(visitor))).toList(),
                carved == null ? null : carved.mapAll(visitor), driest));
    }

    @Override
    public double minValue() {
        return -HIGHEST;
    }

    @Override
    public double maxValue() {
        return HIGHEST;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ReliefFormsDensityFunction function && forms != null && forms.equals(function.forms)
                && Objects.equals(carved, function.carved) && driest == function.driest;
    }

    @Override
    public int hashCode() {
        return forms == null ? System.identityHashCode(this) : Objects.hash(forms, carved, driest);
    }

    private record Form(Identifier id, DensityFunction shape) {
    }

    private record Slots(TerrumbraMapData map, int[] places) {
    }
}
