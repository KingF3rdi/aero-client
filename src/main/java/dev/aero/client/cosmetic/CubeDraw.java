package dev.aero.client.cosmetic;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Flat-colored cube geometry shared by the cosmetic feature renderer and the world particles. */
public final class CubeDraw {
    public static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    public static final int FULLBRIGHT = 0xF000F0;

    private CubeDraw() {}

    /** Cube centered on the origin with half extents a, b, c. */
    public static void cube(MatrixStack.Entry e, VertexConsumer vc, float a, float b, float c, int col, int light) {
        col |= 0xFF000000;
        face(e, vc, col, light, 1, 0, 0, a, -b, -c, a, -b, c, a, b, c, a, b, -c);
        face(e, vc, col, light, -1, 0, 0, -a, -b, c, -a, -b, -c, -a, b, -c, -a, b, c);
        face(e, vc, col, light, 0, 1, 0, -a, b, -c, a, b, -c, a, b, c, -a, b, c);
        face(e, vc, col, light, 0, -1, 0, -a, -b, c, a, -b, c, a, -b, -c, -a, -b, -c);
        face(e, vc, col, light, 0, 0, 1, -a, -b, c, a, -b, c, a, b, c, -a, b, c);
        face(e, vc, col, light, 0, 0, -1, a, -b, -c, -a, -b, -c, -a, b, -c, a, b, -c);
    }

    /**
     * Smooth cone: apex at the origin, base ring of radius r at y = +h (model space, where +y is down),
     * so hats are round instead of stepped boxes. Shaded from `top` at the apex to `rim`; `under` closes it.
     */
    public static void cone(MatrixStack.Entry e, VertexConsumer vc, float r, float h, int segments, int top, int rim, int under, int light) {
        top |= 0xFF000000;
        rim |= 0xFF000000;
        under |= 0xFF000000;
        float len = (float) Math.sqrt(r * r + h * h);
        float nh = h / len; // horizontal part of the side normal
        float nv = -r / len; // vertical part (pointing up)
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2 / segments;
            double a1 = (i + 1) * Math.PI * 2 / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            vertex(e, vc, 0, 0, 0, 0.5f, 0, top, light, cm * nh, nv, sm * nh);
            vertex(e, vc, 0, 0, 0, 0.5f, 0, top, light, cm * nh, nv, sm * nh);
            vertex(e, vc, c1 * r, h, s1 * r, 1, 1, rim, light, c1 * nh, nv, s1 * nh);
            vertex(e, vc, c0 * r, h, s0 * r, 0, 1, rim, light, c0 * nh, nv, s0 * nh);
            vertex(e, vc, 0, h, 0, 0.5f, 0.5f, under, light, 0, 1, 0);
            vertex(e, vc, 0, h, 0, 0.5f, 0.5f, under, light, 0, 1, 0);
            vertex(e, vc, c0 * r, h, s0 * r, 0, 1, under, light, 0, 1, 0);
            vertex(e, vc, c1 * r, h, s1 * r, 1, 1, under, light, 0, 1, 0);
        }
    }

    /** How the outer part of a turned shape bends: waves and curl in pixels, jag 0..1 frays the edge, ribs darkens every other segment. */
    public record Bend(float from, float wave, int waves, float curl, float jag, float ribs) {
        public static final Bend NONE = new Bend(0, 0, 0, 0, 0, 1);
    }

    /**
     * A shape turned around the y axis from its outline: points {radius, y} in pixels from the top outwards (back in for
     * the underside), one color each. Round hats, pompoms and rims are all made from it.
     */
    public static void lathe(MatrixStack.Entry e, VertexConsumer vc, float[][] p, int[] col, int segments, Bend b, int light) {
        float max = 0.01f;
        float total = 0;
        float[] at = new float[p.length];
        float[][] n = new float[p.length - 1][];
        for (int k = 0; k < p.length; k++) {
            max = Math.max(max, p[k][0]);
            if (k > 0) {
                float dr = p[k][0] - p[k - 1][0];
                float dy = p[k][1] - p[k - 1][1];
                float len = Math.max(1e-4f, (float) Math.hypot(dr, dy));
                n[k - 1] = new float[]{dy / len, -dr / len};
                total += len;
                at[k] = total;
            }
        }
        for (int i = 0; i < segments; i++) {
            float shade = i % 2 == 0 ? 1f : b.ribs;
            for (int k = 0; k < p.length - 1; k++) {
                for (int c = 0; c < 4; c++) { // (i,k) (i+1,k) (i+1,k+1) (i,k+1)
                    int s = (c == 1 || c == 2 ? i + 1 : i) % segments;
                    int j = c >= 2 ? k + 1 : k;
                    float a = (float) (s * Math.PI * 2 / segments);
                    float cos = (float) Math.cos(a);
                    float sin = (float) Math.sin(a);
                    float r = p[j][0];
                    float f = max <= b.from ? 0 : Math.max(0, (r - b.from) / (max - b.from));
                    float y = p[j][1] + (b.wave * (float) Math.sin(b.waves * a) - b.curl * cos * cos) * f * f;
                    if (b.jag > 0) {
                        r *= 1 - b.jag * f * f * f * (0.5f + 0.5f * (float) Math.sin(s * 12.9898 + s * s * 4.1));
                    }
                    float[] m = n[k];
                    int o = c >= 2 ? k + 1 : k - 1; // the neighbour on this side: soften the edge when it is not a sharp one
                    float nr = m[0];
                    float ny = m[1];
                    if (o >= 0 && o < n.length && n[o][0] * m[0] + n[o][1] * m[1] > 0.5f) {
                        nr = (nr + n[o][0]) / 2;
                        ny = (ny + n[o][1]) / 2;
                    }
                    float u = ((c == 1 || c == 2 ? i % 8 + 1 : i % 8)) / 8f;
                    vertex(e, vc, cos * r / 16f, y / 16f, sin * r / 16f, u, at[j] / total,
                            shade == 1f ? col[j] | 0xFF000000 : shade(col[j], shade), light, cos * nr, ny, sin * nr);
                }
            }
        }
    }

    /** A flat outline {x, y, x, y, ...} in pixels around the origin, "thick" deep, front face (-z) shaded from top to bottom. */
    public static void plate(MatrixStack.Entry e, VertexConsumer vc, float[] xy, float thick, int top, int bottom, int rim, int light) {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int i = 1; i < xy.length; i += 2) {
            min = Math.min(min, xy[i]);
            max = Math.max(max, xy[i]);
        }
        float h = Math.max(0.01f, max - min);
        float z = thick / 32f;
        int mid = mix(top, bottom, -min / h);
        rim |= 0xFF000000;
        for (int i = 0; i < xy.length; i += 2) {
            int j = (i + 2) % xy.length;
            float x0 = xy[i] / 16f, y0 = xy[i + 1] / 16f, x1 = xy[j] / 16f, y1 = xy[j + 1] / 16f;
            int c0 = mix(top, bottom, (xy[i + 1] - min) / h);
            int c1 = mix(top, bottom, (xy[j + 1] - min) / h);
            for (int s = -1; s <= 1; s += 2) {
                vertex(e, vc, 0, 0, s * z, 0.5f, 0.5f, mid, light, 0, 0, s);
                vertex(e, vc, 0, 0, s * z, 0.5f, 0.5f, mid, light, 0, 0, s);
                vertex(e, vc, x0, y0, s * z, 0, 0, c0, light, 0, 0, s);
                vertex(e, vc, x1, y1, s * z, 1, 0, c1, light, 0, 0, s);
            }
            float len = Math.max(1e-4f, (float) Math.hypot(x1 - x0, y1 - y0));
            float nx = (y1 - y0) / len, ny = -(x1 - x0) / len;
            vertex(e, vc, x0, y0, -z, 0, 0, rim, light, nx, ny, 0);
            vertex(e, vc, x1, y1, -z, 1, 0, rim, light, nx, ny, 0);
            vertex(e, vc, x1, y1, z, 1, 1, rim, light, nx, ny, 0);
            vertex(e, vc, x0, y0, z, 0, 1, rim, light, nx, ny, 0);
        }
    }

    /** A crown's band with "spikes" points, inside and outside. */
    public static void crown(MatrixStack.Entry e, VertexConsumer vc, float r, float top, float bottom, float spike, int spikes, int col, int light) {
        int hi = shade(col, 1.25f);
        int lo = shade(col, 0.8f);
        int n = spikes * 2;
        for (int i = 0; i < n; i++) {
            float a = (float) (i * Math.PI / spikes);
            float b = (float) ((i + 1) * Math.PI / spikes);
            float ya = (top - (i % 2 == 1 ? spike : 0)) / 16f;
            float yb = (top - (i % 2 == 0 ? spike : 0)) / 16f;
            float yl = bottom / 16f;
            for (int s = 0; s < 2; s++) {
                float rr = (s == 0 ? r : r - 0.6f) / 16f;
                float sg = s == 0 ? 1 : -1;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
                vertex(e, vc, ca * rr, ya, sa * rr, 0, 0, s == 0 ? hi : lo, light, sg * ca, 0, sg * sa);
                vertex(e, vc, cb * rr, yb, sb * rr, 1, 0, s == 0 ? hi : lo, light, sg * cb, 0, sg * sb);
                vertex(e, vc, cb * rr, yl, sb * rr, 1, 1, s == 0 ? col : lo, light, sg * cb, 0, sg * sb);
                vertex(e, vc, ca * rr, yl, sa * rr, 0, 1, s == 0 ? col : lo, light, sg * ca, 0, sg * sa);
            }
        }
    }

    /** Added light (RenderLayers.dragonRays): bright along p1-p2, gone at p3-p4, seen from both sides; pixels. */
    public static void light(MatrixStack.Entry e, VertexConsumer vc, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4, int col, int alpha) {
        int on = alpha << 24 | col & 0xFFFFFF;
        int off = col & 0xFFFFFF;
        float k = 1 / 16f;
        for (int s = 0; s < 2; s++) {
            glow(e, vc, x1 * k, y1 * k, z1 * k, on);
            glow(e, vc, s == 0 ? x2 * k : x3 * k, s == 0 ? y2 * k : y3 * k, s == 0 ? z2 * k : z3 * k, s == 0 ? on : off);
            glow(e, vc, s == 0 ? x3 * k : x2 * k, s == 0 ? y3 * k : y2 * k, s == 0 ? z3 * k : z2 * k, s == 0 ? off : on);
            glow(e, vc, x1 * k, y1 * k, z1 * k, on);
            glow(e, vc, s == 0 ? x3 * k : x4 * k, s == 0 ? y3 * k : y4 * k, s == 0 ? z3 * k : z4 * k, off);
            glow(e, vc, s == 0 ? x4 * k : x3 * k, s == 0 ? y4 * k : y3 * k, s == 0 ? z4 * k : z3 * k, off);
        }
    }

    /** One corner of an unlit shape: position and color. */
    public static void glow(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, int argb) {
        e.getPositionMatrix().transformPosition(x, y, z, POS);
        vc.vertex(POS.x, POS.y, POS.z).color(argb);
    }

    private static void face(MatrixStack.Entry e, VertexConsumer vc, int col, int light, float nx, float ny, float nz,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4) {
        vertex(e, vc, x1, y1, z1, 0, 0, col, light, nx, ny, nz);
        vertex(e, vc, x2, y2, z2, 1, 0, col, light, nx, ny, nz);
        vertex(e, vc, x3, y3, z3, 1, 1, col, light, nx, ny, nz);
        vertex(e, vc, x4, y4, z4, 0, 1, col, light, nx, ny, nz);
    }

    // vc.vertex(entry, ...) and normal(entry, ...) each allocate a Vector3f per vertex; with wings and capes on
    // several players that was hundreds of MB per minute of garbage (GC stutter in fights). Geometry is only
    // built on the render thread, so two shared scratch vectors are enough.
    private static final org.joml.Vector3f POS = new org.joml.Vector3f();
    private static final org.joml.Vector3f NRM = new org.joml.Vector3f();

    private static void vertex(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, float u, float v,
                               int col, int light, float nx, float ny, float nz) {
        e.getPositionMatrix().transformPosition(x, y, z, POS);
        e.transformNormal(nx, ny, nz, NRM);
        vc.vertex(POS.x, POS.y, POS.z).color(col).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(NRM.x, NRM.y, NRM.z);
    }

    /** Cape box in the standard cape layout (outside = px (1,1)-(11,17), inside = (12,1)-(22,17)) for a texW x texH texture. */
    public static void capeBox(MatrixStack.Entry e, VertexConsumer vc, float a, float b, float c, int light, int texW, int texH) {
        int w = 0xFFFFFFFF;
        float tw = texW;
        float th = texH;
        uvFace(e, vc, w, light, 0, 0, 1, -a, -b, c, a, -b, c, a, b, c, -a, b, c, 1 / tw, 1 / th, 11 / tw, 17 / th);
        uvFace(e, vc, w, light, 0, 0, -1, a, -b, -c, -a, -b, -c, -a, b, -c, a, b, -c, 12 / tw, 1 / th, 22 / tw, 17 / th);
        uvFace(e, vc, w, light, 1, 0, 0, a, -b, -c, a, -b, c, a, b, c, a, b, -c, 0f, 1 / th, 1 / tw, 17 / th);
        uvFace(e, vc, w, light, -1, 0, 0, -a, -b, c, -a, -b, -c, -a, b, -c, -a, b, c, 11 / tw, 1 / th, 12 / tw, 17 / th);
        uvFace(e, vc, w, light, 0, 1, 0, -a, b, -c, a, b, -c, a, b, c, -a, b, c, 11 / tw, 0f, 21 / tw, 1 / th);
        uvFace(e, vc, w, light, 0, -1, 0, -a, -b, c, a, -b, c, a, -b, -c, -a, -b, -c, 1 / tw, 0f, 11 / tw, 1 / th);
    }

    private static void uvFace(MatrixStack.Entry e, VertexConsumer vc, int col, int light, float nx, float ny, float nz,
                               float x1, float y1, float z1, float x2, float y2, float z2,
                               float x3, float y3, float z3, float x4, float y4, float z4,
                               float u0, float v0, float u1, float v1) {
        vertex(e, vc, x1, y1, z1, u0, v0, col, light, nx, ny, nz);
        vertex(e, vc, x2, y2, z2, u1, v0, col, light, nx, ny, nz);
        vertex(e, vc, x3, y3, z3, u1, v1, col, light, nx, ny, nz);
        vertex(e, vc, x4, y4, z4, u0, v1, col, light, nx, ny, nz);
    }

    public static int shade(int argb, float f) {
        int r = Math.min(255, (int) (((argb >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((argb >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((argb & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
