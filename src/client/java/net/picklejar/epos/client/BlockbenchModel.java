package net.picklejar.epos.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

public final class BlockbenchModel {
    private static final float[] ZERO = {0, 0, 0};
    private static final float[] GROUND = {0, 24, 0};

    private final Map<String, JsonObject> cubes = new HashMap<>();
    private final Map<String, JsonObject> groups = new HashMap<>();
    private final Set<String> bones = new HashSet<>();
    private int cube;

    private BlockbenchModel() {
    }

    record Baked(ModelPart root, Set<String> bones) {
    }

    static Baked read(JsonObject json) {
        BlockbenchModel model = new BlockbenchModel();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "elements")) {
            JsonObject one = element.getAsJsonObject();
            if (GsonHelper.getAsString(one, "type", "cube").equals("cube") && GsonHelper.getAsBoolean(one, "export", true)) {
                if (!GsonHelper.getAsBoolean(one, "box_uv", true)) {
                    throw new IllegalArgumentException("cube " + GsonHelper.getAsString(one, "name", "?") + " is not Box UV");
                }
                model.cubes.put(one.get("uuid").getAsString(), one);
            }
        }
        for (JsonElement group : GsonHelper.getAsJsonArray(json, "groups", new JsonArray())) {
            model.groups.put(group.getAsJsonObject().get("uuid").getAsString(), group.getAsJsonObject());
        }
        MeshDefinition mesh = new MeshDefinition();
        for (JsonElement node : GsonHelper.getAsJsonArray(json, "outliner")) {
            model.add(node, mesh.getRoot(), GROUND);
        }
        JsonObject size = GsonHelper.getAsJsonObject(json, "resolution");
        return new Baked(LayerDefinition.create(mesh, size.get("width").getAsInt(), size.get("height").getAsInt()).bakeRoot(), model.bones);
    }

    private void add(JsonElement node, PartDefinition parent, float[] around) {
        if (node.isJsonPrimitive()) {
            JsonObject one = cubes.get(node.getAsString());
            if (one != null) {
                addCube(one, parent, around);
            }
            return;
        }
        JsonObject tree = node.getAsJsonObject();
        JsonObject group = groups.getOrDefault(GsonHelper.getAsString(tree, "uuid", ""), tree);
        if (!GsonHelper.getAsBoolean(group, "export", true)) {
            return;
        }
        String name = GsonHelper.getAsString(group, "name");
        while (!bones.add(name)) {
            name += "_";
        }
        float[] origin = vector(group, "origin");
        PartDefinition bone = parent.addOrReplaceChild(name, CubeListBuilder.create(), pose(origin, around, vector(group, "rotation")));
        for (JsonElement child : GsonHelper.getAsJsonArray(tree, "children", new JsonArray())) {
            add(child, bone, origin);
        }
    }

    private void addCube(JsonObject one, PartDefinition parent, float[] around) {
        float[] origin = vector(one, "origin");
        float[] from = vector(one, "from");
        float[] to = vector(one, "to");
        float[] uv = vector(one, "uv_offset");
        float inflate = GsonHelper.getAsFloat(one, "inflate", 0);
        float[] size = new float[3];
        float[] grow = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            float exact = to[axis] - from[axis];
            size[axis] = Mth.floor(exact + 0.001F);
            grow[axis] = (exact - size[axis]) / 2;
        }
        parent.addOrReplaceChild("cube:" + cube++, CubeListBuilder.create().mirror(GsonHelper.getAsBoolean(one, "mirror_uv", false))
                .texOffs((int) uv[0], (int) uv[1])
                .addBox(origin[0] - to[0] + grow[0], origin[1] - to[1] + grow[1], from[2] - origin[2] + grow[2], size[0], size[1], size[2],
                        new CubeDeformation(grow[0] + inflate, grow[1] + inflate, grow[2] + inflate)),
                pose(origin, around, vector(one, "rotation")));
    }

    private static PartPose pose(float[] origin, float[] around, float[] rotation) {
        return PartPose.offsetAndRotation(around[0] - origin[0], around[1] - origin[1], origin[2] - around[2],
                -rotation[0] * Mth.DEG_TO_RAD, -rotation[1] * Mth.DEG_TO_RAD, rotation[2] * Mth.DEG_TO_RAD);
    }

    private static float[] vector(JsonObject json, String name) {
        if (!json.has(name)) {
            return ZERO;
        }
        JsonArray array = json.getAsJsonArray(name);
        float[] values = new float[Math.max(3, array.size())];
        for (int i = 0; i < array.size(); i++) {
            values[i] = array.get(i).getAsFloat();
        }
        return values;
    }
}
