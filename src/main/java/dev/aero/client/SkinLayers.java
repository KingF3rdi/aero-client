package dev.aero.client;

import dev.aero.client.config.ClientConfig;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 3D Skin Layers: hat, jacket, sleeves and trousers of a skin with real thickness. The outer sides stay six flat faces
 * (the skin's transparent pixels cut them), and every edge next to a transparent pixel gets a wall down to the body.
 */
public final class SkinLayers {
    /** On every ModelPart (ModelPartMixin): a mesh drawn instead of its cuboids, null = as usual. */
    public interface Part {
        void aero$mesh(float[] mesh);

        /** The part's only box, or null when it has none or several. */
        ModelPart.Cuboid aero$box();
    }

    /** On PlayerEntityModel: marks the model that wears the skin (armor uses the same class). */
    public interface Model {
        void aero$wearsSkin();
    }

    /** Per quad: normal (3), then 4 x position (3) + texture (2). */
    private static final int STRIDE = 23;

    private record Key(Identifier texture, boolean slim) {}

    private static final Map<Key, float[][]> CACHE = new HashMap<>();
    private static int cachedDepth;

    private SkinLayers() {}

    public static void apply(PlayerEntityModel m, PlayerEntityRenderState state) {
        ClientConfig c = AeroClient.CONFIG;
        boolean on = c != null && c.skinLayers && state.skinTextures != null
                && state.squaredDistanceToCamera < c.skinLayersDistance * c.skinLayersDistance;
        set(m, on ? state.skinTextures.body().texturePath() : null);
    }

    public static void set(PlayerEntityModel m, Identifier texture) {
        ModelPart[] parts = {m.hat, m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants};
        float[][] meshes = texture == null || AeroClient.CONFIG == null || !AeroClient.CONFIG.skinLayers ? null : meshes(texture, parts);
        for (int i = 0; i < parts.length; i++) {
            if ((Object) parts[i] instanceof Part p) {
                p.aero$mesh(meshes == null || bent(p.aero$box()) ? null : meshes[i]);
            }
        }
    }

    private static java.lang.reflect.Method bend;
    private static boolean bendLooked;

    /** Emotes bend arms and legs at the joint (Bendable Cuboids); the stiff mesh would stick out, so those stay flat. */
    private static boolean bent(ModelPart.Cuboid box) {
        if (box == null) {
            return true;
        }
        try {
            if (!bendLooked) {
                bendLooked = true;
                bend = Class.forName("com.zigythebird.bendable_cuboids.api.Bendable").getMethod("getBend");
            }
            return bend != null && bend.getDeclaringClass().isInstance(box) && ((Number) bend.invoke(box)).floatValue() != 0f;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static float[][] meshes(Identifier texture, ModelPart[] parts) {
        int depth = Math.max(25, Math.min(200, AeroClient.CONFIG.skinLayersDepth));
        if (depth != cachedDepth || CACHE.size() > 300) {
            CACHE.clear();
            cachedDepth = depth;
        }
        if (!((Object) parts[2] instanceof Part sleeve) || sleeve.aero$box() == null) {
            return null;
        }
        Key key = new Key(texture, sleeve.aero$box().maxX - sleeve.aero$box().minX < 3.5f);
        float[][] out = CACHE.get(key);
        if (out == null) {
            out = new float[parts.length][];
            try {
                build(texture, parts, depth / 100f, out);
            } catch (Throwable ignored) { // stays flat
            }
            CACHE.put(key, out);
        }
        return out;
    }

    private static void build(Identifier texture, ModelPart[] parts, float depth, float[][] out) throws Exception {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getTextureManager().getTexture(texture) instanceof NativeImageBackedTexture t) {
            meshes(t.getImage(), parts, depth, out);
            return;
        }
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(texture).getInputStream(); NativeImage img = NativeImage.read(in)) {
            meshes(img, parts, depth, out);
        }
    }

    private static void meshes(NativeImage img, ModelPart[] parts, float depth, float[][] out) {
        if (img == null || img.getWidth() != 64 || img.getHeight() != 64) {
            return;
        }
        for (int i = 0; i < parts.length; i++) {
            ModelPart.Cuboid box = ((Part) (Object) parts[i]).aero$box();
            if (box != null) {
                out[i] = mesh(img, box, (i == 0 ? 0.75f : 0.5f) * depth);
            }
        }
    }

    private static float[] mesh(NativeImage img, ModelPart.Cuboid box, float depth) {
        FloatArrayList out = new FloatArrayList();
        for (ModelPart.Quad q : box.sides) {
            ModelPart.Vertex[] v = q.vertices(); // texture corners in order: right top, left top, left bottom, right bottom
            Vector3f[] outer = new Vector3f[4];
            Vector3f[] inner = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                inner[i] = new Vector3f(near(v[i].x(), box.minX, box.maxX, 0), near(v[i].y(), box.minY, box.maxY, 0),
                        near(v[i].z(), box.minZ, box.maxZ, 0));
                outer[i] = new Vector3f(near(v[i].x(), box.minX, box.maxX, depth), near(v[i].y(), box.minY, box.maxY, depth),
                        near(v[i].z(), box.minZ, box.maxZ, depth));
            }
            float u0 = v[1].u() * 64;
            float v0 = v[1].v() * 64;
            float du = v[0].u() * 64 - u0;
            float dv = v[2].v() * 64 - v0;
            int nu = Math.round(Math.abs(du));
            int nv = Math.round(Math.abs(dv));
            boolean[][] solid = new boolean[nu][nv];
            boolean any = false;
            for (int i = 0; i < nu; i++) {
                for (int j = 0; j < nv; j++) {
                    int px = (int) Math.floor(u0 + (i + 0.5f) * Math.signum(du));
                    int py = (int) Math.floor(v0 + (j + 0.5f) * Math.signum(dv));
                    solid[i][j] = (img.getColorArgb(px, py) >>> 24) > 25; // the same limit as the entity shader
                    any |= solid[i][j];
                }
            }
            if (!any) {
                continue;
            }
            Vector3f n = new Vector3f(q.direction());
            out.addElements(out.size(), new float[]{n.x, n.y, n.z});
            for (int i = 0; i < 4; i++) {
                vertex(out, outer[i], v[i].u(), v[i].v());
            }
            Vector3f right = new Vector3f(outer[0]).sub(outer[1]).normalize();
            Vector3f down = new Vector3f(outer[2]).sub(outer[1]).normalize();
            for (int i = 0; i < nu; i++) {
                for (int j = 0; j < nv; j++) {
                    if (!solid[i][j]) {
                        continue;
                    }
                    float s0 = i / (float) nu;
                    float s1 = (i + 1) / (float) nu;
                    float t0 = j / (float) nv;
                    float t1 = (j + 1) / (float) nv;
                    float tu = (u0 + (i + 0.5f) * Math.signum(du)) / 64f;
                    float tv = (v0 + (j + 0.5f) * Math.signum(dv)) / 64f;
                    if (i == 0 || !solid[i - 1][j]) {
                        wall(out, outer, inner, s0, t0, s0, t1, new Vector3f(right).negate(), tu, tv);
                    }
                    if (i == nu - 1 || !solid[i + 1][j]) {
                        wall(out, outer, inner, s1, t0, s1, t1, right, tu, tv);
                    }
                    if (j == 0 || !solid[i][j - 1]) {
                        wall(out, outer, inner, s0, t0, s1, t0, new Vector3f(down).negate(), tu, tv);
                    }
                    if (j == nv - 1 || !solid[i][j + 1]) {
                        wall(out, outer, inner, s0, t1, s1, t1, down, tu, tv);
                    }
                }
            }
        }
        return out.toFloatArray();
    }

    /** The box edge this (already grown) coordinate belongs to, grown by {@code depth} instead. */
    private static float near(float v, float min, float max, float depth) {
        return v > (min + max) / 2 ? max + depth : min - depth;
    }

    private static void wall(FloatArrayList out, Vector3f[] outer, Vector3f[] inner, float s0, float t0, float s1, float t1,
                             Vector3f normal, float u, float v) {
        out.addElements(out.size(), new float[]{normal.x, normal.y, normal.z});
        vertex(out, at(outer, s0, t0), u, v);
        vertex(out, at(outer, s1, t1), u, v);
        vertex(out, at(inner, s1, t1), u, v);
        vertex(out, at(inner, s0, t0), u, v);
    }

    /** Point on the face, s = 0..1 to the right and t = 0..1 down on the texture. */
    private static Vector3f at(Vector3f[] c, float s, float t) {
        Vector3f top = new Vector3f(c[1]).lerp(c[0], s);
        Vector3f bottom = new Vector3f(c[2]).lerp(c[3], s);
        return top.lerp(bottom, t);
    }

    private static void vertex(FloatArrayList out, Vector3f p, float u, float v) {
        out.addElements(out.size(), new float[]{p.x / 16f, p.y / 16f, p.z / 16f, u, v});
    }

    public static void draw(float[] mesh, MatrixStack.Entry entry, VertexConsumer vc, int light, int overlay, int color) {
        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f();
        for (int q = 0; q + STRIDE <= mesh.length; q += STRIDE) {
            entry.transformNormal(mesh[q], mesh[q + 1], mesh[q + 2], n);
            for (int i = q + 3; i < q + STRIDE; i += 5) {
                entry.getPositionMatrix().transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], p);
                vc.vertex(p.x, p.y, p.z, color, mesh[i + 3], mesh[i + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }
}
