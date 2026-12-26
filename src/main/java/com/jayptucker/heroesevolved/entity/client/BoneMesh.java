package com.jayptucker.heroesevolved.entity.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * A body whose bones common code works out, because the server needs its hands where they are drawn: Guynorman's ({@link GuyMesh}) and the
 * lighthouse keeper's ({@link KeeperMesh}). A generator in tools/ writes the shape, every face of it by the bone it hangs on, and this
 * puts a bone's faces wherever that bone is.
 */
final class BoneMesh {
    /** Eight numbers a corner: where it is, where on the sheet, and which way its face looks. */
    private static final int CORNER = 8;

    private BoneMesh() {}

    /** Each bone's faces, or none of them (and a line in the log) if the shape can't be read. */
    static Map<String, float[]> load(ResourceManager from, ResourceLocation shape) {
        Map<String, float[]> parts = new HashMap<>();
        try (Reader in = from.openAsReader(shape)) {
            JsonObject all = JsonParser.parseReader(in).getAsJsonObject();
            float sheet = all.get("sheet").getAsFloat();
            for (Map.Entry<String, JsonElement> bone : all.getAsJsonObject("bones").entrySet()) {
                JsonArray faces = bone.getValue().getAsJsonArray();
                float[] out = new float[faces.size() * 4 * CORNER];
                int i = 0;
                for (JsonElement face : faces) {
                    JsonArray n = face.getAsJsonObject().getAsJsonArray("n");
                    for (JsonElement corner : face.getAsJsonObject().getAsJsonArray("v")) {
                        JsonArray v = corner.getAsJsonArray();
                        for (int k = 0; k < 3; k++) out[i++] = v.get(k).getAsFloat();
                        for (int k = 3; k < 5; k++) out[i++] = v.get(k).getAsFloat() / sheet;
                        for (int k = 0; k < 3; k++) out[i++] = n.get(k).getAsFloat();
                    }
                }
                parts.put(bone.getKey(), out);
            }
        } catch (IOException | RuntimeException e) {
            HeroesEvolved.LOGGER.error("Nobody has the shape {}", shape, e);
        }
        return parts;
    }

    /** One bone's faces where that bone is; {@code pose} is at the feet, turned with the body, a block long each way. */
    static void put(PoseStack.Pose pose, VertexConsumer out, float[] part, GuyRig.Placed at, float r, float g, float b, float a, int light, int overlay) {
        if (part == null) return;
        Matrix3d turn = at.turn();
        Vector3d v = new Vector3d(), n = new Vector3d();
        for (int i = 0; i < part.length; i += CORNER) {
            turn.transform(v.set(part[i], part[i + 1], part[i + 2]));
            turn.transform(n.set(part[i + 5], part[i + 6], part[i + 7])).normalize();
            out.addVertex(pose, (float) (v.x + at.at().x) / 16, (float) (v.y + at.at().y) / 16, (float) (v.z + at.at().z) / 16).setColor(r, g, b, a).setUv(part[i + 3], part[i + 4])
                    .setOverlay(overlay).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
