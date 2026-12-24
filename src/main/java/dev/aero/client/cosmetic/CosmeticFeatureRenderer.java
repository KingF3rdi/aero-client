package dev.aero.client.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;

/**
 * Real 3D, animated cosmetics (cape, wings, headwear, pet) drawn as small flat-colored boxes on the
 * local player's model. As a normal feature renderer the same code shows up in third person and in
 * the wardrobe's live preview. Client-only: other players can't see your cosmetics, and first person
 * hides your own model, so use F5 to see them.
 */
public final class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final int FB = CubeDraw.FULLBRIGHT;

    /** One cube of the frame's batch; all of a player's cubes go to the GPU as a single command. */
    private record Cube(MatrixStack.Entry e, float a, float b, float c, int col, int light) {}

    private java.util.List<Cube> batch;

    private static final net.minecraft.util.Identifier STRAW = net.minecraft.util.Identifier.of("aero", "textures/cosmetic/straw.png");
    private static final CubeDraw.Bend ROUND = CubeDraw.Bend.NONE;

    /** Round and flat shapes: plain ones, woven straw, and light that is added on top. */
    private java.util.List<java.util.function.Consumer<net.minecraft.client.render.VertexConsumer>> shapes;
    private java.util.List<java.util.function.Consumer<net.minecraft.client.render.VertexConsumer>> straw;
    private java.util.List<java.util.function.Consumer<net.minecraft.client.render.VertexConsumer>> glow;
    private MatrixStack m;
    private OrderedRenderCommandQueue q;
    private RenderLayer layer;
    private int light;
    private float t;
    private float speed;
    private java.util.UUID who;
    private boolean self;

    private static boolean AeroClient_showOthers() {
        var c = dev.aero.client.AeroClient.CONFIG;
        return c == null || c.showOthersCosmetics;
    }

    private String idOf(Cosmetics.Kind kind) {
        if (self) {
            return Cosmetics.shown(kind);
        }
        String key = switch (kind) {
            case CAPE -> "cape";
            case WINGS -> "wings";
            case HEAD -> "head";
            case FACE -> "shield"; // see AeroApi
            case PET -> "pet";
            default -> "none";
        };
        return dev.aero.client.social.ClientUsers.cosmeticOf(who, key);
    }

    private int colorOf(Cosmetics.Kind kind) {
        if (self) {
            return Cosmetics.shownColor(kind);
        }
        String id = idOf(kind);
        if ("none".equals(id)) {
            return 0;
        }
        Cosmetics.Item item = Cosmetics.named(kind, id);
        return item == null ? 0 : item.color();
    }

    public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float yaw, float pitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean menu = state.id == CosmeticPreview.MENU_ID; // wardrobe preview on the title screen
        if (state.invisible || (!menu && (mc.player == null || mc.world == null))) {
            return;
        }
        boolean self = menu || state.id == mc.player.getId();
        java.util.UUID who = null;
        if (menu) {
            who = mc.getGameProfile().id();
        } else if (self) {
            who = mc.player.getUuid();
        } else {
            var other = mc.world.getEntityById(state.id);
            if (other instanceof net.minecraft.entity.player.PlayerEntity p && AeroClient_showOthers()) {
                who = p.getUuid();
            }
            if (who == null || !dev.aero.client.social.ClientUsers.hasCosmetics(who)) {
                return;
            }
        }
        this.who = who;
        this.self = self;
        this.m = matrices;
        this.q = queue;
        this.light = light;
        this.layer = RenderLayers.entityCutoutNoCull(CubeDraw.WHITE);
        this.t = (System.currentTimeMillis() % 100000L) / 1000f;
        this.speed = menu ? 0f : (float) Math.min(1.0, mc.player.getVelocity().horizontalLength() * 5.0);
        this.batch = new java.util.ArrayList<>(96);
        this.shapes = new java.util.ArrayList<>(16);
        this.straw = new java.util.ArrayList<>(2);
        this.glow = new java.util.ArrayList<>(2);
        PlayerEntityModel model = getContextModel();

        int cape = colorOf(Cosmetics.Kind.CAPE);
        int wings = colorOf(Cosmetics.Kind.WINGS);
        if (cape != 0 || wings != 0) {
            m.push();
            model.body.applyTransform(m);
            if (cape != 0) {
                // Like vanilla: no cape while an elytra is worn (it clipped through the wings as dark bars).
                if (!state.equippedChestStack.isOf(net.minecraft.item.Items.ELYTRA)) {
                    cape(cape, idOf(Cosmetics.Kind.CAPE));
                }
            }
            if (wings != 0) {
                wings(wings, idOf(Cosmetics.Kind.WINGS));
            }
            m.pop();
        }

        int head = colorOf(Cosmetics.Kind.HEAD);
        if (head != 0) {
            m.push();
            model.head.applyTransform(m);
            headwear(head, idOf(Cosmetics.Kind.HEAD));
            m.pop();
        }
        int face = colorOf(Cosmetics.Kind.FACE);
        if (face != 0) {
            m.push();
            model.head.applyTransform(m);
            glasses(face, idOf(Cosmetics.Kind.FACE));
            m.pop();
        }

        int pet = colorOf(Cosmetics.Kind.PET);
        if (pet != 0) {
            pet(pet, idOf(Cosmetics.Kind.PET));
        }

        if (!batch.isEmpty() || !shapes.isEmpty()) {
            java.util.List<Cube> cubes = batch;
            var plain = shapes;
            q.submitCustom(m, layer, (e, vc) -> {
                for (Cube c : cubes) {
                    CubeDraw.cube(c.e(), vc, c.a(), c.b(), c.c(), c.col(), c.light());
                }
                plain.forEach(s -> s.accept(vc));
            });
        }
        if (!straw.isEmpty()) {
            var woven = straw;
            q.submitCustom(m, RenderLayers.entityCutoutNoCull(STRAW), (e, vc) -> woven.forEach(s -> s.accept(vc)));
        }
        if (!glow.isEmpty()) {
            var lights = glow;
            q.submitCustom(m, RenderLayers.dragonRays(), (e, vc) -> lights.forEach(s -> s.accept(vc)));
        }
        batch = null;
        shapes = null;
        straw = null;
        glow = null;
    }

    // ---- cape ---------------------------------------------------------------------------------

    private void cape(int c, String id) {
        float sway = 5f + speed * 22f + (float) Math.sin(t * 1.7) * 3f;
        CapeTextures.Tex tex = CapeTextures.get(id);
        if (tex != null) {
            m.push();
            m.translate(0, 0, 2.4f / 16f);
            m.multiply(new Quaternionf().rotateX((float) Math.toRadians(sway)));
            m.translate(0, 8f / 16f, 0);
            RenderLayer capeLayer = RenderLayers.entityCutoutNoCull(tex.id());
            int lt = light;
            q.submitCustom(m, capeLayer, (e, vc) -> CubeDraw.capeBox(e, vc, 5f / 16f, 8f / 16f, 0.5f / 16f, lt, tex.w(), tex.h()));
            m.pop();
            return;
        }
        int dark = CubeDraw.shade(c, 0.55f);
        int slices = 5;
        for (int i = 0; i < slices; i++) {
            int col = CubeDraw.mix(c, dark, i / (float) (slices - 1));
            if ("glitch".equals(id) && (i + (int) (t * 6)) % 2 == 0) {
                col = CubeDraw.shade(col, 1.5f);
            }
            box(0, 0, 2.4f, sway, 0, 0, 0, 1.6f + i * 3.2f, 0, 10, 3.3f, 1, col, light);
        }
        int trim = CubeDraw.shade(c, 1.4f);
        box(0, 0, 2.4f, sway, 0, 0, 0, 0.7f, -0.15f, 10.4f, 1.4f, 1.4f, trim, light);
        box(0, 0, 2.4f, sway, 0, 0, -4.9f, 8, 0, 0.8f, 16, 1.2f, trim, light);
        box(0, 0, 2.4f, sway, 0, 0, 4.9f, 8, 0, 0.8f, 16, 1.2f, trim, light);
    }

    // ---- wings --------------------------------------------------------------------------------

    private void feather(int side, float px, float py, float pz, float theta, float len, float w, int col, int lt) {
        m.push();
        m.translate(side * px / 16f, py / 16f, pz / 16f);
        m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(side * theta)));
        float a = w * 0.62f;
        plate(new float[]{0, len * 0.42f, a * 0.55f, len * 0.3f, a, -len * 0.1f, a * 0.85f, -len * 0.34f, side * a * 0.2f, -len * 0.55f, -a * 0.85f, -len * 0.34f,
                -a, -len * 0.1f, -a * 0.55f, len * 0.3f}, 0, -len * 0.45f, 0, 0.5f, CubeDraw.mix(col, 0xFFFFFFFF, 0.3f), CubeDraw.shade(col, 0.72f), CubeDraw.shade(col, 0.8f), lt);
        cubeAt(0, -len * 0.42f, 0, 0.35f, len * 0.8f, 0.75f, CubeDraw.shade(col, 0.62f), lt); // quill
        m.pop();
    }

    private void wings(int c, String id) {
        if (shapedWings(c, id)) {
            return;
        }
        float flap = (float) Math.sin(t * 2.4) * (7f + speed * 10f);
        for (int side = -1; side <= 1; side += 2) {
            switch (id) {
                case "fairy" -> {
                    fairyWing(side, 9, -3, 6, 9.5f, 24 + flap, c);
                    fairyWing(side, 7, 8, 4, 6.5f, 62 + flap, CubeDraw.shade(c, 0.85f));
                }
                case "aurora" -> {
                    for (int i = 0; i < 7; i++) {
                        float th = 16 + i * 13f + flap;
                        int col = CubeDraw.mix(0xFF4FE8D8, 0xFFB060FF, ((float) Math.sin(t * 1.4 + i * 0.6) + 1f) / 2f);
                        feather(side, 2.5f, 2, 3f + i * 0.3f, th, 19 - i * 1.6f, 3.2f, col, FB);
                    }
                }
                case "aegis" -> {
                    for (int i = 0; i < 4; i++) {
                        float th = 28 + i * 20f + flap * 0.5f;
                        float len = 17 - i * 2.4f;
                        feather(side, 2.5f, 2, 3f + i * 0.5f, th, len, 4.2f, CubeDraw.shade(c, 1f - i * 0.08f), light);
                        feather(side, 2.5f, 2, 3.5f + i * 0.5f, th, len, 1.2f, 0xFFE8B84A, light);
                    }
                }
                default -> {
                    int n = 6;
                    for (int i = 0; i < n; i++) {
                        float th = 16 + i * 14f + flap;
                        feather(side, 2.5f, 2, 3f + i * 0.3f, th, 19 - i * 2.2f, 3.4f, CubeDraw.shade(c, i % 2 == 0 ? 1f : 0.86f), light);
                    }
                    for (int i = 0; i < 4; i++) {
                        feather(side, 2.5f, 2, 3f + i * 0.3f - 0.4f, 24 + i * 16f + flap, 9 - i, 3f, CubeDraw.shade(c, 0.7f), light);
                    }
                }
            }
        }
    }

    // ---- shaped wings: drawn flat in a "wing plane" (u = outward, v = up, in pixels) hinged at the shoulder
    // ---- blade and swept back around the vertical axis, so flapping is a real back-and-forth beat.

    private int side;
    /** Per-wing depth step: bars that overlap in one plane z-fought (flickered) while the wing moved. */
    private int zStep;

    /** Draws the wing styles that have their own silhouette; false for the classic feather styles. */
    private boolean shapedWings(int c, String id) {
        switch (id) {
            case "dragon", "bat", "butterfly", "mech", "crystal", "phoenix", "seraph", "neon", "phantom" -> {
            }
            default -> {
                return false;
            }
        }
        float beat = (float) Math.sin(t * 2.4);
        if ("mech".equals(id)) {
            thrusters(c);
        }
        for (side = -1; side <= 1; side += 2) {
            zStep = 0;
            float sweep = switch (id) {
                case "butterfly" -> 12 + (0.5f + 0.5f * (float) Math.sin(t * 3.2)) * 30;
                case "bat" -> 20 + (float) Math.sin(t * 4.2) * (12 + speed * 10);
                case "mech" -> 30 + beat * 3 + speed * 12;
                case "crystal" -> 26 + beat * 4;
                default -> 22 + beat * (8 + speed * 12);
            };
            m.push();
            m.translate(side * 1.5f / 16f, 2.5f / 16f, 3f / 16f);
            m.multiply(new Quaternionf().rotateY((float) Math.toRadians(-side * sweep)));
            switch (id) {
                case "dragon" -> membrane(c, 5, 6, new float[][]{{19, 8}, {21, 0}, {17, -7}, {10, -11}, {1, -4}}, 1.8f, 0.45f);
                case "bat" -> membrane(c, 4, 4, new float[][]{{13, 5}, {15, -1}, {12, -6}, {7, -8}, {1, -3}}, 1.3f, 0.55f);
                case "butterfly" -> butterfly(c);
                case "mech" -> mech(c);
                case "crystal" -> crystal(c);
                case "phoenix" -> phoenix(c);
                case "seraph" -> seraph(c);
                case "neon" -> neon(c);
                default -> phantom(c);
            }
            m.pop();
        }
        return true;
    }

    /** A straight bar from (u0,v0) to (u1,v1) in the wing plane. */
    private void bar(float u0, float v0, float u1, float v1, float thick, float depth, int col, int lt) {
        float x0 = side * u0;
        float y0 = -v0;
        float x1 = side * u1;
        float y1 = -v1;
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        if (len < 0.05f) {
            return;
        }
        float ang = (float) Math.toDegrees(Math.atan2(y1 - y0, x1 - x0));
        box((x0 + x1) / 2f, (y0 + y1) / 2f, zStep++ * 0.04f, 0, 0, ang, 0, 0, 0, len + thick * 0.5f, thick, depth, col, lt);
    }

    /** Bat/dragon wing: arm to an elbow, fingers fanning out, scalloped membrane between the fingers. */
    private void membrane(int c, float eu, float ev, float[][] tips, float boneW, float boneShade) {
        int bone = CubeDraw.shade(c, boneShade);
        bar(0, 0, eu, ev, boneW * 1.3f, boneW * 1.3f, bone, light);
        bar(eu, ev, eu + 0.8f, ev + 2.4f, 0.9f, 0.9f, 0xFFE8E0D0, light); // claw
        int n = 4;
        for (int i = 0; i < tips.length - 1; i++) {
            float[] a = tips[i];
            float[] b = tips[i + 1];
            int col = CubeDraw.shade(c, i % 2 == 0 ? 1f : 0.88f);
            float gap = (float) Math.hypot(a[0] - b[0], a[1] - b[1]) / (n + 1);
            for (int k = 1; k <= n; k++) {
                float f = k / (float) (n + 1);
                float scallop = 1f - 0.2f * (float) Math.sin(Math.PI * f);
                float pu = eu + (a[0] + (b[0] - a[0]) * f - eu) * scallop;
                float pv = ev + (a[1] + (b[1] - a[1]) * f - ev) * scallop;
                bar(eu, ev, pu, pv, Math.max(1.3f, gap * 1.2f), 0.4f, col, light);
            }
            bar(eu, ev, a[0], a[1], boneW * 0.7f, boneW * 0.7f, bone, light); // finger
        }
        float[] last = tips[tips.length - 1];
        for (int k = 1; k <= 2; k++) { // fill between the body and the arm
            float f = k / 3f;
            bar(eu, ev, last[0] * f, last[1] * f, 2.4f, 0.4f, c, light);
        }
    }

    private void butterfly(int c) {
        int edge = CubeDraw.shade(c, 0.35f);
        lobe(9, 5, 8.5f, 7f, c, edge);
        lobe(7, -5, 5.2f, 6f, CubeDraw.shade(c, 0.85f), edge);
        bar(0, 0, 15, 9, 0.6f, 0.9f, edge, light); // veins
        bar(0, 0, 10, -9, 0.6f, 0.9f, edge, light);
        box(side * 13.5f, -8f, 0, 0, 0, 0, 0, 0, 0, 1.8f, 1.8f, 0.9f, 0xFFFFFFFF, FB); // spots
        box(side * 10.5f, -10.5f, 0, 0, 0, 0, 0, 0, 0, 1.2f, 1.2f, 0.9f, 0xFFFFFFFF, FB);
    }

    /** Filled ellipse made of horizontal rows, lighter at the center, dark at the rim. */
    private void lobe(float cu, float cv, float rx, float ry, int c, int edge) {
        for (float y = -ry + 0.8f; y <= ry - 0.4f; y += 1.5f) {
            float hw = rx * (float) Math.sqrt(Math.max(0, 1 - (y / ry) * (y / ry)));
            float f = Math.abs(y) / ry;
            bar(cu - hw, cv + y, cu + hw, cv + y, 1.7f, 0.6f, CubeDraw.mix(c, edge, f * f * 0.8f), light);
        }
    }

    private void mech(int c) {
        int plate = 0xFF4A505C;
        int plate2 = 0xFF626A78;
        float[][] p = {{0.5f, 2, 11, 7, 3.2f}, {0.5f, 0, 13, 1.5f, 2.8f}, {0.5f, -2, 10, -5, 2.4f}};
        for (int i = 0; i < p.length; i++) {
            float[] r = p[i];
            bar(r[0], r[1], r[2], r[3], r[4], 1.2f, i % 2 == 0 ? plate : plate2, light);
            float glow = 0.95f + 0.25f * (float) Math.sin(t * 3 + i);
            bar(r[0] + 1.5f, r[1], r[0] + (r[2] - r[0]) * 0.92f, r[1] + (r[3] - r[1]) * 0.92f, 0.5f, 1.5f,
                    CubeDraw.shade(c, glow), FB);
        }
        box(0, 0, 0, 0, 0, 0, 0, 0, 0, 2.4f, 2.4f, 2.4f, plate2, light); // hinge
    }

    /** Twin thrusters on the back with a flickering flame (body space, drawn once). */
    private void thrusters(int c) {
        for (int s = -1; s <= 1; s += 2) {
            box(s * 1.8f, 6f, 2.9f, 0, 0, 0, 0, 0, 0, 2f, 4f, 1.8f, 0xFF3A3F4A, light);
            float len = 2f + (float) Math.abs(Math.sin(t * 6 + s)) * 1.2f + speed * 2f;
            box(s * 1.8f, 8f + len / 2f, 2.9f, 0, 0, 0, 0, 0, 0, 1.2f, len, 1.2f, CubeDraw.mix(c, 0xFFFFB040, 0.6f), FB);
            box(s * 1.8f, 8.3f, 2.9f, 0, 0, 0, 0, 0, 0, 1.5f, 0.8f, 1.5f, 0xFFFFF4D0, FB);
        }
    }

    private void crystal(int c) {
        for (int i = 0; i < 6; i++) {
            float a = (float) Math.toRadians(22 + i * 20);
            float d = 6.5f + i * 1.5f;
            float bob = (float) Math.sin(t * 2 + i * 1.1f) * 0.8f;
            float len = 5.2f - Math.abs(i - 2.5f) * 0.55f;
            m.push();
            m.translate(side * (float) Math.sin(a) * d / 16f, (-(float) Math.cos(a) * d - bob) / 16f, 0);
            m.multiply(new Quaternionf().rotateZ(side * a).rotateY((float) Math.toRadians(45 + t * 40 + i * 20)));
            int col = CubeDraw.mix(c, 0xFFFFFFFF, 0.3f + 0.15f * (0.5f + 0.5f * (float) Math.sin(t * 1.2 + i)));
            cubeHere(1.7f, len, 1.7f, col, FB);
            m.pop();
        }
    }

    private void phoenix(int c) {
        int deep = CubeDraw.mix(0xFFD8321E, c, 0.45f);
        for (int i = 0; i < 7; i++) {
            float a = (float) Math.toRadians(10 + i * 14);
            float len = 17 - i * 1.6f + (float) Math.sin(t * 3 + i * 1.9f) * 0.8f;
            float su = (float) Math.sin(a);
            float sv = (float) Math.cos(a);
            bar(0, 0, su * len * 0.62f, sv * len * 0.62f, 2.4f, 0.8f, i % 2 == 0 ? deep : CubeDraw.shade(deep, 1.15f), FB);
            bar(su * len * 0.58f, sv * len * 0.58f, su * len, sv * len, 1.8f, 0.8f, 0xFFFFC84A, FB);
        }
        for (int k = 0; k < 3; k++) { // embers drifting up off the wing
            float ph = (float) ((t * 0.7 + k * 0.33 + (side + 1) * 0.15) % 1.0);
            float a = (float) Math.toRadians(20 + k * 30);
            float u = (float) Math.sin(a) * 14f;
            float v = (float) Math.cos(a) * 14f + ph * 7f;
            float sz = 1.3f * (1f - ph);
            box(side * u, -v, 0, 0, 0, 0, 0, 0, 0, sz, sz, sz, 0xFFFFE08A, FB);
        }
    }

    private void seraph(int c) {
        fan(0, 3, -4, 32, 4, 11, c);
        fan(0, 0, 58, 98, 5, 13, c);
        fan(0, -3, 118, 160, 4, 10, c);
    }

    /** A small fan of feathers with glowing gold tips (seraph). */
    private void fan(float ru, float rv, float from, float to, int n, float len, int c) {
        for (int i = 0; i < n; i++) {
            float a = (float) Math.toRadians(from + (to - from) * i / (n - 1f));
            float l = len - Math.abs(i - (n - 1) / 2f) * 1.2f;
            float su = (float) Math.sin(a);
            float sv = (float) Math.cos(a);
            bar(ru, rv, ru + su * l * 0.8f, rv + sv * l * 0.8f, 2.2f, 0.7f, CubeDraw.shade(c, i % 2 == 0 ? 1f : 0.9f), light);
            bar(ru + su * l * 0.75f, rv + sv * l * 0.75f, ru + su * l, rv + sv * l, 1.4f, 0.8f, 0xFFFFD86B, FB);
        }
    }

    private static final float[][] NEON = {{0, 2}, {5, 8}, {12, 11}, {19, 10}, {21, 6}, {17, 3}, {20, -1}, {15, -3},
            {16, -7}, {10, -6}, {6, -8}, {3, -4}, {0, -2}};

    /** Glowing outline of a wing, colors running along it. */
    private void neon(int c) {
        for (int i = 0; i < NEON.length - 1; i++) {
            int hue = java.awt.Color.HSBtoRGB((float) ((t * 0.25 + i * 0.06) % 1.0), 0.75f, 1f);
            bar(NEON[i][0], NEON[i][1], NEON[i + 1][0], NEON[i + 1][1], 0.8f, 0.8f, CubeDraw.mix(c, hue, 0.55f), FB);
        }
        int dim = CubeDraw.shade(c, 0.8f);
        bar(0, 0, 17, 3, 0.5f, 0.5f, dim, FB);
        bar(0, 0, 15, -3, 0.5f, 0.5f, dim, FB);
    }

    /** Tattered strips that ripple like cloth, with glowing tips. */
    private void phantom(int c) {
        float[] seg = {5.5f, 4.5f, 3.8f};
        float[] w = {2.6f, 1.9f, 1.2f};
        for (int k = 0; k < 5; k++) {
            float u = 0;
            float v = 1 - k * 0.6f;
            float a = 35 + k * 19;
            for (int j = 0; j < seg.length; j++) {
                a += (float) Math.sin(t * 3 + k * 0.8f + j * 1.2f) * 9f * j;
                float r = (float) Math.toRadians(a);
                float nu = u + (float) Math.sin(r) * seg[j];
                float nv = v + (float) Math.cos(r) * seg[j];
                bar(u, v, nu, nv, w[j], 0.6f, CubeDraw.shade(c, 0.95f - j * 0.17f), light);
                u = nu;
                v = nv;
            }
            box(side * u, -v, 0, 0, 0, 0, 0, 0, 0, 0.9f, 0.9f, 0.9f, 0xFF7FE8FF, FB);
        }
    }


    private void fairyWing(int side, float cx, float cy, float rx, float ry, float tilt, int c) {
        int n = 12;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            float x = (float) Math.cos(a) * rx;
            float y = (float) Math.sin(a) * ry;
            double tr = Math.toRadians(side * -tilt * 0.5);
            float rxp = (float) (x * Math.cos(tr) - y * Math.sin(tr));
            float ryp = (float) (x * Math.sin(tr) + y * Math.cos(tr));
            box(side * (cx + rxp), cy - 4 + ryp, 3.2f, 0, 0, 0, 0, 0, 0, 1.5f, 1.5f, 0.8f, c, FB);
        }
        box(side * cx, cy - 4, 3.1f, 0, 0, 0, 0, 0, 0, rx * 1.3f, ry * 1.3f, 0.5f, CubeDraw.shade(c, 0.6f), light);
    }

    // ---- headwear -----------------------------------------------------------------------------

    private void headwear(int c, String id) {
        int hi = CubeDraw.shade(c, 1.18f);
        int lo = CubeDraw.shade(c, 0.78f);
        int under = CubeDraw.shade(c, 0.5f);
        switch (id) {
            case "straw" -> { // the classic: round crown, red band, wide brim
                var brim = new CubeDraw.Bend(6.6f, 0.45f, 3, 0.7f, 0.05f, 1);
                turn(straw, new float[][]{{0, -13f}, {2.4f, -12.9f}, {4.4f, -12.3f}, {5.7f, -11f}, {6.3f, -9.2f}, {6.6f, -7f},
                        {8.6f, -6.8f}, {11f, -6.5f}, {12.4f, -6.2f}, {12.3f, -5.9f}, {9f, -6.2f}, {6.3f, -6.5f}},
                        new int[]{hi, hi, c, c, c, lo, c, hi, c, under, under, under}, 40, brim, light);
                turn(shapes, new float[][]{{6.35f, -9.3f}, {6.62f, -9.2f}, {6.85f, -7.1f}, {6.6f, -6.9f}},
                        new int[]{0xFFD8323C, 0xFFE0404A, 0xFFB01E2A, 0xFF8A1420}, 40, ROUND, light);
            }
            case "ronin" -> { // wide, dark and frayed, with cloth strips behind
                var torn = new CubeDraw.Bend(6f, 0.35f, 5, 0, 0.2f, 0.94f);
                turn(straw, new float[][]{{0, -13.6f}, {1.2f, -13.3f}, {4.5f, -11.2f}, {8.6f, -8.6f}, {12.6f, -6.6f}, {12.3f, -6.3f}, {7f, -8.6f}, {2f, -9f}},
                        new int[]{lo, c, hi, c, lo, under, 0xFF2A2018, 0xFF2A2018}, 44, torn, light);
                turn(shapes, new float[][]{{0, -14.1f}, {0.9f, -13.9f}, {1.1f, -13.1f}, {0, -12.9f}}, new int[]{0xFF8A1E26, 0xFFB02A34, 0xFF7A1820, 0xFF7A1820}, 10, ROUND, light);
                for (int s = -1; s <= 1; s += 2) {
                    float sway = 14f + (float) Math.sin(t * 2.1 + s) * 6f + speed * 46f;
                    for (int k = 0; k < 4; k++) {
                        box(s * 1.8f, -7.4f + k * 2.3f * (1 - speed * 0.45f), 8.4f + k * (0.35f + speed * 1.7f), sway * (0.6f + k * 0.25f), 0, (float) Math.sin(t * 2.6 + k + s) * 4f,
                                0, 1.2f, 0, 1.5f, 2.6f, 0.25f, CubeDraw.shade(0xFFB02A34, 1f - k * 0.1f), light);
                    }
                }
            }
            case "sunhat" -> { // floppy brim, silk band with a bow, a flower
                var floppy = new CubeDraw.Bend(6.4f, 1.15f, 4, 0, 0, 1);
                turn(straw, new float[][]{{0, -12.4f}, {3f, -12.2f}, {5.2f, -11.2f}, {6.2f, -9.4f}, {6.5f, -7f}, {9.5f, -6.9f}, {13.6f, -5.6f}, {13.4f, -5.3f}, {9f, -6.4f}, {6.2f, -6.6f}},
                        new int[]{hi, hi, c, c, lo, c, hi, under, under, under}, 48, floppy, light);
                turn(shapes, new float[][]{{6.2f, -9.4f}, {6.5f, -9.3f}, {6.75f, -7.2f}, {6.5f, -7f}}, new int[]{0xFFFF9BC8, 0xFFFFA8D0, 0xFFE8709F, 0xFFC85080}, 36, ROUND, light);
                for (int s = -1; s <= 1; s += 2) {
                    box(s * 1.6f, -8.2f, 7f, 0, 0, s * 18, 0, 0, 0, 2.8f, 1.9f, 0.8f, 0xFFFF9BC8, light);
                    box(s * 0.9f, -7.2f, 7.2f, 24 + speed * 40, 0, s * -8, 0, 2f, 0, 1.2f, 4f, 0.3f, 0xFFE8709F, light);
                }
                box(0, -8.2f, 7.2f, 0, 0, 0, 0, 0, 0, 1.2f, 1.3f, 1f, 0xFFE8709F, light);
                for (int k = 0; k < 5; k++) {
                    double a = k * Math.PI * 2 / 5;
                    box(6.9f, -8.3f + (float) Math.sin(a) * 1.2f, -1.4f + (float) Math.cos(a) * 1.2f, 0, 0, 0, 0, 0, 0, 0.6f, 1.3f, 1.3f, 0xFFFFFFFF, light);
                }
                box(7.1f, -8.3f, -1.4f, 0, 0, 0, 0, 0, 0, 0.7f, 1f, 1f, 0xFFFFC94D, light);
            }
            case "kasa" -> { // woven cone with two tassels
                turn(straw, new float[][]{{0, -13.4f}, {2.6f, -11.9f}, {6f, -9.6f}, {10f, -7f}, {10.1f, -6.7f}, {6f, -8.4f}, {0, -8.8f}},
                        new int[]{lo, hi, c, hi, lo, under, under}, 40, ROUND, light);
                ball(0, -13.4f, 0, 0.8f, CubeDraw.shade(c, 0.7f), light);
                for (int s = -1; s <= 1; s += 2) {
                    float sway = (float) Math.sin(t * 2.2 + s) * (5f + speed * 14f);
                    box(s * 6.6f, -7.6f, 1.5f, sway, 0, s * sway * 0.4f, 0, 1.8f, 0, 0.4f, 3.6f, 0.4f, 0xFF7FC8E8, light);
                    box(s * 6.6f, -7.6f, 1.5f, sway, 0, s * sway * 0.4f, 0, 3.9f, 0, 0.9f, 1.3f, 0.9f, 0xFF4FA0D0, light);
                }
            }
            case "halo" -> {
                m.push();
                m.translate(0, (-12.4f + (float) Math.sin(t * 2) * 0.5f) / 16f, 0);
                m.multiply(new Quaternionf().rotateX(0.16f));
                torus(5.2f, 0.6f, 0xFFFFF6DC, c, FB);
                glowRing(5.2f, 1.7f, c, 0x90);
                glowRing(5.2f, 3.4f, c, 0x38);
                m.pop();
            }
            case "horns" -> {
                for (int s = -1; s <= 1; s += 2) {
                    m.push();
                    m.translate(s * 3.4f / 16f, -7.6f / 16f, 0);
                    m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(s * 48)));
                    for (int k = 0; k < 7; k++) { // bends upwards, thinner and lighter to the tip
                        float r = 1.5f - k * 0.19f;
                        turn(shapes, new float[][]{{r - 0.17f, -1.35f}, {r, 0.15f}}, new int[]{CubeDraw.shade(c, 0.86f + k * 0.12f), CubeDraw.shade(c, 0.74f + k * 0.12f)}, 10, ROUND, light);
                        m.translate(0, -1.2f / 16f, 0);
                        m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(s * -11)));
                    }
                    m.pop();
                }
            }
            case "crown" -> {
                var e = m.peek().copy();
                int gold = c;
                int lt = light;
                shapes.add(vc -> CubeDraw.crown(e, vc, 5.9f, -10.2f, -7.4f, 3.4f, 8, gold, lt));
                turn(shapes, new float[][]{{5.85f, -8.1f}, {6.3f, -7.9f}, {6.3f, -7.1f}, {5.8f, -6.9f}}, new int[]{hi, hi, lo, lo}, 32, ROUND, light);
                int[] gems = {0xFFE0405A, 0xFF3CA8FF, 0xFF4FE07A, 0xFFB060FF};
                for (int k = 0; k < 8; k++) {
                    double a = (k + 0.5) * Math.PI * 2 / 8;
                    float gl = 0.85f + 0.35f * (float) Math.sin(t * 3 + k * 1.7);
                    ball((float) Math.cos(a) * 6f, -13.4f, (float) Math.sin(a) * 6f, 0.65f, 0xFFFFF0C0, FB);
                    ball((float) Math.cos(a) * 6.1f, -9f, (float) Math.sin(a) * 6.1f, 0.75f, CubeDraw.shade(gems[k % 4], gl), FB);
                }
            }
            case "cat" -> {
                float twitch = (float) Math.pow(Math.max(0, Math.sin(t * 2.6)), 8) * 16f;
                for (int s = -1; s <= 1; s += 2) {
                    m.push();
                    m.translate(s * 2.9f / 16f, -8.4f / 16f, 0);
                    m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(s * (8 + (s > 0 ? twitch : 0)))).rotateY(s * -0.25f));
                    plate(new float[]{-2.1f, 1.7f, -1.6f, -0.6f, s * 0.5f, -2.9f, 1.7f, -0.4f, 2.1f, 1.7f}, 0, -1.3f, 0, 1.3f, hi, c, lo, light);
                    plate(new float[]{-1.2f, 1.2f, -0.9f, -0.3f, s * 0.35f, -1.8f, 1f, -0.2f, 1.2f, 1.2f}, 0, -1.1f, -0.5f, 0.6f, 0xFFFFC0D0, 0xFFF08AA8, 0xFFF08AA8, light);
                    m.pop();
                }
            }
            case "tophat" -> {
                var brim = new CubeDraw.Bend(6.2f, 0, 0, 1.3f, 0, 1);
                int sheen = CubeDraw.mix(c, 0xFFFFFFFF, 0.22f);
                turn(shapes, new float[][]{{0, -16f}, {5.6f, -16.1f}, {6f, -15.7f}, {5.6f, -12f}, {6.2f, -7.2f}, {9.6f, -7f}, {9.7f, -6.7f}, {6f, -6.8f}},
                        new int[]{sheen, sheen, sheen, c, sheen, sheen, c, lo}, 32, brim, light);
                turn(shapes, new float[][]{{5.75f, -9.8f}, {5.95f, -9.7f}, {6.3f, -7.4f}, {6.1f, -7.2f}}, new int[]{0xFFC83A46, 0xFFD04450, 0xFF9A222E, 0xFF9A222E}, 32, ROUND, light);
            }
            case "wizard" -> {
                turn(shapes, new float[][]{{6.4f, -7.2f}, {9f, -6.9f}, {12f, -6f}, {11.8f, -5.7f}, {6.2f, -6.8f}}, new int[]{c, hi, c, under, under}, 36,
                        new CubeDraw.Bend(6.4f, 0.9f, 3, 0, 0, 1), light);
                m.push();
                m.translate(0, -7f / 16f, 0);
                float bend = 5f + (float) Math.sin(t * 1.6) * 1.5f + speed * 3f;
                for (int k = 0; k < 7; k++) { // leans further back towards the tip
                    float r = 6.5f * (1 - k / 7.2f);
                    float r2 = 6.5f * (1 - (k + 1) / 7.2f);
                    turn(shapes, new float[][]{{r2, -2.4f}, {r + 0.12f, 0.1f}}, new int[]{CubeDraw.shade(c, 1.3f - k * 0.05f), CubeDraw.shade(c, 0.95f)}, 24, ROUND, light);
                    if (k > 0 && k < 6) {
                        double a = t * 0.5 + k * 2.2;
                        float tw = 0.7f + 0.3f * (float) Math.sin(t * 3 + k * 2.1f);
                        starPlate((float) Math.cos(a) * (r + 0.3f), -1f, (float) Math.sin(a) * (r + 0.3f), (float) (-a - Math.PI / 2), 1.1f * tw, 0xFFFFE08A);
                    }
                    m.translate(0, -2.3f / 16f, 0);
                    m.multiply(new Quaternionf().rotateX((float) Math.toRadians(-bend)));
                }
                m.pop();
                turn(shapes, new float[][]{{6.2f, -9f}, {6.35f, -8.9f}, {6.8f, -7.3f}, {6.5f, -7.1f}}, new int[]{0xFFFFD87A, 0xFFFFE08A, 0xFFC8902A, 0xFFC8902A}, 32, ROUND, light);
            }
            case "party" -> {
                m.push();
                m.translate(0.4f / 16f, -7.6f / 16f, 0);
                m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(9)));
                int[] stripes = {c, 0xFFFFE08A, 0xFF6BE8FF, 0xFFF6F3FB};
                for (int k = 0; k < 8; k++) {
                    float r = 5.2f * (1 - k / 8.4f);
                    int col = stripes[k % 4];
                    turn(shapes, new float[][]{{5.2f * (1 - (k + 1) / 8.4f), -k * 1.1f - 1.1f}, {r, -k * 1.1f}}, new int[]{CubeDraw.shade(col, 1.1f), col}, 24, ROUND, light);
                }
                ball(0, -9.2f, 0, 1.2f, 0xFFFFFFFF, FB);
                m.pop();
            }
            case "santa" -> {
                turn(shapes, new float[][]{{5.6f, -9.2f}, {6.6f, -9f}, {7f, -7.9f}, {6.6f, -6.8f}, {5.8f, -6.6f}}, new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0xFFF0EEF6, 0xFFD8D8E4, 0xFFC8C8D8}, 28,
                        new CubeDraw.Bend(0, 0.12f, 14, 0, 0, 0.95f), light);
                m.push();
                m.translate(0, -8.6f / 16f, 0);
                float flop = 13f + (float) Math.sin(t * 2) * 2f + speed * 4f;
                for (int k = 0; k < 7; k++) {
                    float r = 6f * (1 - k / 7.6f);
                    turn(shapes, new float[][]{{6f * (1 - (k + 1) / 7.6f), -1.8f}, {r + 0.1f, 0.15f}}, new int[]{CubeDraw.shade(c, 1.15f), CubeDraw.shade(c, 0.92f)}, 24, ROUND, light);
                    m.translate(0, -1.7f / 16f, 0);
                    m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(flop * (0.4f + k * 0.18f))));
                }
                ball(0, 0, 0, 1.6f, 0xFFFFFFFF, light);
                m.pop();
            }
            case "cowboy" -> {
                m.push();
                m.scale(1f, 1f, 1.14f);
                var brim = new CubeDraw.Bend(6f, 0, 0, 3.4f, 0, 1);
                turn(shapes, new float[][]{{0, -11.7f}, {2f, -12.6f}, {4.2f, -12.7f}, {5.2f, -11.6f}, {5.7f, -9.4f}, {6.2f, -7f}, {8.6f, -6.7f}, {10.8f, -6.5f}, {10.8f, -6.1f}, {6f, -6.6f}},
                        new int[]{lo, c, hi, hi, c, c, hi, c, lo, under}, 36, brim, light);
                turn(shapes, new float[][]{{5.7f, -9.2f}, {5.95f, -9.1f}, {6.4f, -7.3f}, {6.2f, -7.1f}}, new int[]{under, under, CubeDraw.shade(c, 0.4f), under}, 36, ROUND, light);
                m.pop();
                starPlate(0, -8.2f, -7.4f, 0, 1.2f, 0xFFFFD86B);
            }
            case "beanie" -> {
                turn(shapes, new float[][]{{0, -12.2f}, {2.6f, -12f}, {4.8f, -11f}, {6f, -9.2f}, {6.3f, -7.6f}}, new int[]{hi, hi, c, c, lo}, 32, new CubeDraw.Bend(0, 0, 0, 0, 0, 0.86f), light);
                turn(shapes, new float[][]{{6f, -8.8f}, {6.8f, -8.5f}, {6.9f, -6.5f}, {6.2f, -6.1f}}, new int[]{hi, hi, c, lo}, 32, new CubeDraw.Bend(0, 0, 0, 0, 0, 0.82f), light);
                ball(0, -13f, 0, 1.7f, 0xFFF6F3FB, light);
            }
            case "cap" -> {
                turn(shapes, new float[][]{{0, -11.9f}, {2.8f, -11.7f}, {5f, -10.6f}, {6.1f, -8.8f}, {6.35f, -6.9f}, {6f, -6.8f}}, new int[]{hi, hi, c, c, lo, under}, 32, ROUND, light);
                ball(0, -12f, 0, 0.6f, lo, light);
                m.push();
                m.translate(0, -7f / 16f, -5.2f / 16f);
                m.multiply(new Quaternionf().rotateX((float) Math.toRadians(-98)));
                plate(new float[]{-5f, 2.5f, -4.9f, -1.5f, -3.4f, -4.6f, 0, -5.8f, 3.4f, -4.6f, 4.9f, -1.5f, 5f, 2.5f}, 0, 0, 0, 0.6f, c, lo, under, light);
                m.pop();
                starPlate(0, -8.9f, -6.3f, 0, 1.4f, 0xFFF6F3FB);
            }
            case "headphones" -> {
                int shell = 0xFF2A2D36;
                for (int k = 0; k <= 10; k++) {
                    float a = 180f + k * 18f;
                    box((float) Math.cos(Math.toRadians(a)) * 5.4f, -4.4f + (float) Math.sin(Math.toRadians(a)) * 5.2f, 0, 0, 0, a + 90, 0, 0, 0, 2f, 0.9f, 1.9f, k > 2 && k < 8 ? 0xFF3A3E4A : shell, light);
                }
                float pulse = 0.85f + 0.3f * (float) Math.sin(t * 3);
                for (int s = -1; s <= 1; s += 2) {
                    m.push();
                    m.translate(s * 4.4f / 16f, -3.9f / 16f, 0);
                    m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(s * 90)));
                    turn(shapes, new float[][]{{0, -2f}, {1.5f, -2f}, {2.4f, -1.6f}, {2.7f, -0.4f}, {2.5f, 0.2f}}, new int[]{0xFF3A3E4A, 0xFF3A3E4A, shell, shell, 0xFF14161C}, 20, ROUND, light);
                    m.translate(0, -2.05f / 16f, 0);
                    torus(1.6f, 0.28f, CubeDraw.shade(c, pulse * 1.2f), c, FB);
                    glowRing(1.6f, 1.1f, c, (int) (0x70 * pulse));
                    m.pop();
                }
            }
            case "flower" -> {
                int[] petals = {0xFFFF9BC8, 0xFFFFE08A, 0xFFF6F3FB, 0xFFC8A8FF};
                torusAt(-8.2f, 5.6f, 0.45f, 0xFF4CB86A, 0xFF2E8A4A);
                for (int k = 0; k < 10; k++) {
                    double a = k * Math.PI * 2 / 10;
                    m.push();
                    m.translate(Math.cos(a) * 5.9f / 16f, -8.3f / 16f, Math.sin(a) * 5.9f / 16f);
                    m.multiply(new Quaternionf().rotateY((float) (-a - Math.PI / 2)).rotateX(-0.35f));
                    int col = petals[k % 4];
                    float r = k % 2 == 0 ? 1.5f : 1.1f;
                    float[] xy = new float[40];
                    for (int i = 0; i < 20; i++) {
                        double b = i * Math.PI * 2 / 20;
                        float rr = r * (0.72f + 0.28f * (float) Math.cos(b * 5));
                        xy[i * 2] = (float) Math.cos(b) * rr;
                        xy[i * 2 + 1] = (float) Math.sin(b) * rr;
                    }
                    plate(xy, 0, 0, 0, 0.4f, col, CubeDraw.shade(col, 0.88f), CubeDraw.shade(col, 0.8f), light);
                    ball(0, 0, -0.3f, r * 0.33f, 0xFFFFC94D, light);
                    m.pop();
                }
            }
            case "bunny" -> {
                for (int s = -1; s <= 1; s += 2) {
                    m.push();
                    m.translate(s * 2.1f / 16f, -7.8f / 16f, 0.5f / 16f);
                    m.multiply(new Quaternionf().rotateZ((float) Math.toRadians(s * (9f + (float) Math.sin(t * 1.8 + s) * 4f + speed * 10f))).rotateX(speed * -0.3f));
                    plate(new float[]{-1f, 3.6f, -1.5f, 1f, -1.4f, -2f, -0.7f, -3.8f, 0, -4.2f, 0.7f, -3.8f, 1.4f, -2f, 1.5f, 1f, 1f, 3.6f}, 0, -3.6f, 0, 1.1f, hi, c, lo, light);
                    plate(new float[]{-0.5f, 2.8f, -0.8f, 0.8f, -0.7f, -1.6f, 0, -3f, 0.7f, -1.6f, 0.8f, 0.8f, 0.5f, 2.8f}, 0, -3.4f, -0.4f, 0.6f, 0xFFFFC8D8, 0xFFF08AA8, 0xFFF08AA8, light);
                    m.pop();
                }
            }
            default -> box(0, -10, 0, 0, 0, 0, 0, 0, 0, 4, 2, 4, c, light);
        }
    }

    // ---- glasses --------------------------------------------------------------------------------

    private static float[] oval(float rx, float ry, float power, int n) {
        float[] xy = new float[n * 2];
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            double cs = Math.cos(a);
            double sn = Math.sin(a);
            xy[i * 2] = (float) (Math.signum(cs) * Math.pow(Math.abs(cs), 2 / power) * rx);
            xy[i * 2 + 1] = (float) (Math.signum(sn) * Math.pow(Math.abs(sn), 2 / power) * ry);
        }
        return xy;
    }

    private static float[] scaled(float[] xy, float f, int mirror) {
        float[] out = new float[xy.length];
        for (int i = 0; i < xy.length; i += 2) {
            out[i] = xy[i] * f * mirror;
            out[i + 1] = xy[i + 1] * f;
        }
        return out;
    }

    private static final float[] WAYFARER = {-1.9f, -1.05f, 1.75f, -1.15f, 1.95f, -0.5f, 1.45f, 0.95f, 0.6f, 1.2f, -0.8f, 1.15f, -1.5f, 0.7f};
    private static final float[] AVIATOR = {-1.5f, -1f, 0.6f, -1.2f, 1.75f, -0.9f, 1.95f, 0f, 1.5f, 1.15f, 0.6f, 1.65f, -0.5f, 1.35f, -1.4f, 0.4f};
    private static final float[] HEART = {0, -0.75f, 0.5f, -1.4f, 1.2f, -1.55f, 1.8f, -1.05f, 1.75f, -0.25f, 1.1f, 0.7f, 0, 1.7f, -1.1f, 0.7f, -1.75f, -0.25f, -1.8f, -1.05f, -1.2f, -1.55f, -0.5f, -1.4f};

    private static float[] star(float r) {
        float[] xy = new float[20];
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 - Math.PI / 2;
            float rr = i % 2 == 0 ? r : r * 0.48f;
            xy[i * 2] = (float) Math.cos(a) * rr;
            xy[i * 2 + 1] = (float) Math.sin(a) * rr;
        }
        return xy;
    }

    /** Two lenses in a frame, a bridge between them and arms back to the ears. */
    private void pair(float[] shape, float x, float y, float rim, int frame, int topL, int bottomL, int topR, int bottomR, int lt) {
        float shine = 0.5f + 0.5f * (float) Math.sin(t * 1.3);
        for (int s = -1; s <= 1; s += 2) {
            boolean left = s < 0;
            plate(scaled(shape, 1 + rim, s), s * x, y, -4.75f, 0.5f, CubeDraw.shade(frame, 1.15f), CubeDraw.shade(frame, 0.85f), CubeDraw.shade(frame, 0.8f), light);
            plate(scaled(shape, 1, s), s * x, y, -4.9f, 0.4f, left ? topL : topR, left ? bottomL : bottomR, frame, lt);
            m.push(); // light running over the glass
            m.translate((s * x - 0.7f + shine * 0.7f) / 16f, (y - 0.25f) / 16f, -5.13f / 16f);
            m.multiply(new Quaternionf().rotateZ(0.45f));
            cubeHere(0.32f, 1.25f, 0.04f, CubeDraw.mix(left ? topL : topR, 0xFFFFFFFF, 0.75f), FB);
            m.translate(0.5f / 16f, 0, 0);
            cubeHere(0.14f, 1f, 0.04f, CubeDraw.mix(left ? topL : topR, 0xFFFFFFFF, 0.55f), FB);
            m.pop();
            cubeAt(s * 4.72f, y - 0.7f, -2.3f, 0.35f, 0.55f, 5f, frame, light);
            cubeAt(s * 4.35f, y - 0.7f, -4.75f, 1f, 0.55f, 0.4f, frame, light);
        }
        cubeAt(0, y - 0.55f, -4.8f, 1.1f, 0.45f, 0.4f, frame, light);
    }

    private void glasses(int c, String id) {
        int hi = CubeDraw.mix(c, 0xFFFFFFFF, 0.45f);
        int lo = CubeDraw.shade(c, 0.55f);
        switch (id) {
            case "aviator" -> {
                pair(AVIATOR, 2.15f, -3.55f, 0.14f, 0xFFE8B84A, CubeDraw.shade(c, 0.35f), hi, CubeDraw.shade(c, 0.35f), hi, light);
                cubeAt(0, -4.75f, -4.8f, 3.2f, 0.3f, 0.35f, 0xFFE8B84A, light);
            }
            case "round" -> pair(oval(1.55f, 1.55f, 2, 20), 2.05f, -3.6f, 0.16f, 0xFFD8DCE6, lo, hi, lo, hi, light);
            case "heart" -> pair(HEART, 2.15f, -3.6f, 0.2f, CubeDraw.mix(c, 0xFFFFFFFF, 0.75f), hi, c, hi, c, light);
            case "star" -> pair(star(2.1f), 2.2f, -3.7f, 0.22f, CubeDraw.mix(c, 0xFFFFFFFF, 0.8f), hi, c, hi, c, light);
            case "threed" -> pair(new float[]{-1.75f, -1.1f, 1.75f, -1.1f, 1.75f, 1.1f, -1.75f, 1.1f}, 2.2f, -3.6f, 0.24f, c, 0xFF3CE0FF, 0xFF0A90D8, 0xFFFF5060, 0xFFC81E30, light);
            case "pixel" -> { // the meme: black pixel steps with white glints
                int[] from = {-9, -9, -8, -7, -6};
                int[] to = {9, -1, -2, -3, -4};
                float px = 0.5f;
                for (int r = 0; r < 5; r++) {
                    if (r == 0) {
                        cubeAt(0, -4.9f, -4.85f, 9.4f, px, 0.5f, c, light);
                        continue;
                    }
                    for (int s = 0; s < 2; s++) { // both lenses step the same way
                        float a = from[r] * px + s * 4.9f;
                        float b = to[r] * px + s * 4.9f;
                        cubeAt((a + b) / 2 - 0.05f, -4.9f + r * px, -4.85f, b - a, px, 0.5f, c, light);
                    }
                }
                for (int s = 0; s < 2; s++) {
                    for (int k = 0; k < 3; k++) {
                        cubeAt(-3.75f + s * 4.9f + k * px, -4.4f + k * px, -5.13f, px, px, 0.06f, 0xFFFFFFFF, FB);
                        if (k < 2) {
                            cubeAt(-2.75f + s * 4.9f + k * px, -4.4f + k * px, -5.13f, px, px, 0.06f, 0xFFFFFFFF, FB);
                        }
                    }
                }
                for (int s = -1; s <= 1; s += 2) {
                    cubeAt(s * 4.72f, -4.9f, -2.4f, 0.35f, px, 5f, c, light);
                }
            }
            case "visor" -> { // one glowing band with a light scanning along it
                cubeAt(0, -3.8f, -4.75f, 9.6f, 2.6f, 0.4f, 0xFF14161C, light);
                float glowing = 0.85f + 0.15f * (float) Math.sin(t * 5);
                cubeAt(0, -3.8f, -4.9f, 8.9f, 1.7f, 0.35f, CubeDraw.shade(c, 0.42f * glowing), FB);
                cubeAt(0, -4.55f, -4.95f, 8.9f, 0.22f, 0.4f, CubeDraw.shade(c, glowing), FB);
                cubeAt(0, -3.05f, -4.95f, 8.9f, 0.22f, 0.4f, CubeDraw.shade(c, glowing), FB);
                float x = (float) Math.sin(t * 2.4) * 3.7f;
                cubeAt(x, -3.8f, -5f, 1.1f, 1.4f, 0.35f, hi, FB);
                cubeAt(x, -3.8f, -5.05f, 0.4f, 1.4f, 0.35f, 0xFFFFFFFF, FB);
                for (int s = -1; s <= 1; s += 2) {
                    cubeAt(s * 4.75f, -3.8f, -2.7f, 0.4f, 2.2f, 4.2f, 0xFF14161C, light);
                    cubeAt(s * 4.9f, -3.8f, -2.7f, 0.25f, 0.4f, 3.6f, c, FB);
                }
                glowDisc(x, -3.8f, -5.4f, 3f, c, 0x78);
                glowDisc(-3f, -3.8f, -5.3f, 3.2f, c, 0x30);
                glowDisc(3f, -3.8f, -5.3f, 3.2f, c, 0x30);
            }
            case "goggles" -> {
                float[] shape = oval(4.3f, 2.1f, 3.4f, 28);
                plate(scaled(shape, 1.13f, 1), 0, -3.7f, -4.9f, 0.9f, 0xFFF6F7FB, 0xFFD0D4E0, 0xFFB8BCCC, light);
                plate(shape, 0, -3.7f, -5.2f, 0.7f, CubeDraw.mix(c, 0xFFFFE070, 0.55f), CubeDraw.mix(c, 0xFF7A2AD8, 0.6f), 0xFF2A2D36, light);
                float x = -2.4f + 0.8f * (float) Math.sin(t * 0.9);
                for (int k = 0; k < 2; k++) {
                    m.push();
                    m.translate((x + k * 0.9f) / 16f, -4f / 16f, -5.58f / 16f);
                    m.multiply(new Quaternionf().rotateZ(0.5f));
                    cubeHere(k == 0 ? 0.5f : 0.2f, 1.9f, 0.04f, 0xFFFFF2D8, FB);
                    m.pop();
                }
                for (int s = -1; s <= 1; s += 2) {
                    cubeAt(s * 4.75f, -3.8f, 0, 0.4f, 1.9f, 9.6f, 0xFF20232C, light);
                    cubeAt(s * 4.8f, -3.8f, 0, 0.4f, 0.4f, 9.6f, c, light);
                }
                cubeAt(0, -3.8f, 4.75f, 9.6f, 1.9f, 0.4f, 0xFF20232C, light);
                cubeAt(0, -3.8f, 4.8f, 9.6f, 0.4f, 0.4f, c, light);
            }
            default -> pair(WAYFARER, 2.15f, -3.7f, 0.2f, c, CubeDraw.mix(c, 0xFF000000, 0.35f), CubeDraw.mix(c, 0xFF8A93A8, 0.5f),
                    CubeDraw.mix(c, 0xFF000000, 0.35f), CubeDraw.mix(c, 0xFF8A93A8, 0.5f), light);
        }
    }

    // ---- round shapes at the current position, sizes in pixels ------------------------------------

    private void turn(java.util.List<java.util.function.Consumer<net.minecraft.client.render.VertexConsumer>> to, float[][] outline, int[] colors, int segments, CubeDraw.Bend bend, int lt) {
        var e = m.peek().copy();
        to.add(vc -> CubeDraw.lathe(e, vc, outline, colors, segments, bend, lt));
    }

    private void ball(float x, float y, float z, float r, int col, int lt) {
        float[][] p = new float[7][];
        int[] cols = new int[7];
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI / 6;
            p[i] = new float[]{(float) Math.sin(a) * r, y - (float) Math.cos(a) * r};
            cols[i] = CubeDraw.shade(col, 1.08f - i * 0.05f);
        }
        m.push();
        m.translate(x / 16f, 0, z / 16f);
        turn(shapes, p, cols, 12, ROUND, lt);
        m.pop();
    }

    private void torus(float r, float tube, int inner, int outer, int lt) {
        float[][] p = new float[9][];
        int[] cols = new int[9];
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4;
            p[i] = new float[]{r - (float) Math.cos(a) * tube, -(float) Math.sin(a) * tube};
            cols[i] = i > 2 && i < 6 ? outer : inner;
        }
        turn(shapes, p, cols, 32, ROUND, lt);
    }

    private void torusAt(float y, float r, float tube, int inner, int outer) {
        m.push();
        m.translate(0, y / 16f, 0);
        torus(r, tube, inner, outer, light);
        m.pop();
    }

    private void starPlate(float x, float y, float z, float yaw, float r, int col) {
        m.push();
        m.translate(x / 16f, y / 16f, z / 16f);
        m.multiply(new Quaternionf().rotateY(yaw));
        plate(star(r), 0, 0, 0, 0.3f, CubeDraw.mix(col, 0xFFFFFFFF, 0.4f), col, CubeDraw.shade(col, 0.8f), FB);
        m.pop();
    }

    private void plate(float[] xy, float x, float y, float z, float thick, int top, int bottom, int rim, int lt) {
        m.push();
        m.translate(x / 16f, y / 16f, z / 16f);
        var e = m.peek().copy();
        shapes.add(vc -> CubeDraw.plate(e, vc, xy, thick, top, bottom, rim, lt));
        m.pop();
    }

    private void cubeAt(float x, float y, float z, float w, float h, float d, int col, int lt) {
        box(x, y, z, 0, 0, 0, 0, 0, 0, w, h, d, col, lt);
    }

    /** Light around a ring lying flat, fading out over "width" pixels to both sides. */
    private void glowRing(float r, float width, int col, int alpha) {
        var e = m.peek().copy();
        glow.add(vc -> {
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16;
                double b = (i + 1) * Math.PI / 16;
                for (int s = -1; s <= 1; s += 2) {
                    CubeDraw.light(e, vc, (float) Math.cos(a) * r, 0, (float) Math.sin(a) * r, (float) Math.cos(b) * r, 0, (float) Math.sin(b) * r,
                            (float) Math.cos(b) * (r + s * width), 0, (float) Math.sin(b) * (r + s * width),
                            (float) Math.cos(a) * (r + s * width), 0, (float) Math.sin(a) * (r + s * width), col, alpha);
                }
            }
        });
    }

    /** A round glow facing the front (-z). */
    private void glowDisc(float x, float y, float z, float r, int col, int alpha) {
        var e = m.peek().copy();
        glow.add(vc -> {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                double b = (i + 1) * Math.PI / 8;
                CubeDraw.light(e, vc, x, y, z, x, y, z, x + (float) Math.cos(b) * r, y + (float) Math.sin(b) * r, z,
                        x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, z, col, alpha);
            }
        });
    }

    // ---- pets ---------------------------------------------------------------------------------

    private void pet(int c, String id) {
        m.push();
        // Model root space: y = 24 px is the ground. Beside the player, slightly ahead.
        m.translate(19f / 16f, 24f / 16f, -3f / 16f);
        float walk = (float) Math.sin(t * 11) * 32f * speed;
        switch (id) {
            case "bee" -> bee(c);
            case "fox" -> fox(c, walk);
            default -> axolotl(c, walk);
        }
        m.pop();
    }

    private void axolotl(int c, float walk) {
        int belly = CubeDraw.shade(c, 1.12f);
        int gill = CubeDraw.shade(c, 0.62f);
        box(0, -3.6f, 0, 0, 0, 0, 0, 0, 0, 6, 4.6f, 9.5f, c, light);
        box(0, -3.1f, 0, 0, 0, 0, 0, 0, 0, 6.1f, 1.6f, 9.6f, belly, light);
        box(0, -4.7f, -6.4f, 0, 0, 0, 0, 0, 0, 7.4f, 5f, 5f, c, light);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 1.9f, -5.4f, -8.95f, 0, 0, 0, 0, 0, 0, 1.1f, 1.1f, 0.5f, 0xFF161018, FB);
            for (int j = 0; j < 3; j++) {
                box(s * 4.8f, -6.4f + j * 1.5f, -6.4f, 0, 0, s * (12 - j * 12), 0, 0, 0, 2.6f, 0.9f, 0.9f, gill, light);
            }
        }
        float wag = (float) Math.sin(t * 3.2) * 14f;
        box(0, -3.6f, 4.5f, 0, wag, 0, 0, 0, 3.2f, 2.6f, 4.4f, 7.5f, c, light);
        box(0, -5.6f, 4.5f, 0, wag, 0, 0, 0, 3.2f, 0.9f, 2.2f, 7f, gill, light);
        for (int i = 0; i < 4; i++) {
            float x = (i % 2 == 0 ? -1 : 1) * 3.2f;
            float z = i < 2 ? -3.2f : 3f;
            box(x, -2.2f, z, (i % 3 == 0 ? walk : -walk), 0, 0, 0, 1.2f, 0, 1.8f, 2.4f, 2f, gill, light);
        }
    }

    private void bee(int c) {
        float bob = (float) Math.sin(t * 2.6) * 1.4f;
        float y = -15f + bob;
        int black = 0xFF1E1A12;
        box(0, y, 0, 0, 0, 0, 0, 0, 0, 5.4f, 5.4f, 8.4f, c, light);
        box(0, y, -1.2f, 0, 0, 0, 0, 0, 0, 5.6f, 5.6f, 1.7f, black, light);
        box(0, y, 2.2f, 0, 0, 0, 0, 0, 0, 5.6f, 5.6f, 1.7f, black, light);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 1.6f, y - 0.4f, -4.3f, 0, 0, 0, 0, 0, 0, 1.4f, 1.8f, 0.6f, black, FB);
            box(s * 1.2f, y - 3.6f, -3.4f, 0, 0, s * 18, 0, 0, 0, 0.5f, 2f, 0.5f, black, light);
            float fl = 32f + (float) Math.sin(t * 38) * 24f;
            box(s * 1.2f, y - 2.9f, -0.6f, 0, 0, s * fl, s * 3.4f, 0, 0, 6.2f, 0.5f, 3.4f, 0xFFE8F4FF, FB);
        }
        box(0, y + 1.6f, 4.9f, 0, 0, 0, 0, 0, 0, 1f, 1f, 2.2f, black, light);
    }

    private void fox(int c, float walk) {
        int white = 0xFFF4EEE4;
        int dark = 0xFF3A2418;
        box(0, -8.2f, 0, 0, 0, 0, 0, 0, 0, 6, 5f, 10, c, light);
        box(0, -7.2f, -3.8f, 0, 0, 0, 0, 0, 0, 4.2f, 3.2f, 1.2f, white, light);
        box(0, -9.6f, -7.2f, 0, 0, 0, 0, 0, 0, 6.2f, 5f, 5f, c, light);
        box(0, -8.4f, -10.3f, 0, 0, 0, 0, 0, 0, 3.2f, 2.2f, 2.8f, white, light);
        box(0, -9f, -11.8f, 0, 0, 0, 0, 0, 0, 1.2f, 1.1f, 0.5f, dark, light);
        for (int s = -1; s <= 1; s += 2) {
            box(s * 2f, -13.2f, -7.2f, 0, 0, 0, 0, 0, 0, 2f, 2.6f, 1.2f, c, light);
            box(s * 2f, -14.2f, -7.2f, 0, 0, 0, 0, 0, 0, 1.4f, 1f, 1.1f, dark, light);
            box(s * 1.9f, -10.4f, -9.75f, 0, 0, 0, 0, 0, 0, 1f, 1f, 0.5f, 0xFF141010, FB);
        }
        float wag = (float) Math.sin(t * 4.2) * 16f;
        box(0, -8.6f, 5f, -30, wag, 0, 0, 0, 4.4f, 4.2f, 4.2f, 9f, c, light);
        box(0, -8.6f, 5f, -30, wag, 0, 0, 0, 8.6f, 4.3f, 4.3f, 2.6f, white, light);
        for (int i = 0; i < 4; i++) {
            float x = (i % 2 == 0 ? -1 : 1) * 2.1f;
            float z = i < 2 ? -3.4f : 3.4f;
            box(x, -5.4f, z, (i % 3 == 0 ? walk : -walk), 0, 0, 0, 2.6f, 0, 2f, 5.2f, 2f, dark, light);
        }
    }

    // ---- box helper ---------------------------------------------------------------------------

    /** Box in model-space pixels: pivot, rotation (deg) about X/Y/Z, then drawn centered at offset (ox,oy,oz). */
    private void box(float px, float py, float pz, float rotX, float rotY, float rotZ,
                     float ox, float oy, float oz, float w, float h, float d, int argb, int lt) {
        m.push();
        m.translate(px / 16f, py / 16f, pz / 16f);
        if (rotX != 0 || rotY != 0 || rotZ != 0) {
            m.multiply(new Quaternionf().rotateY((float) Math.toRadians(rotY))
                    .rotateX((float) Math.toRadians(rotX)).rotateZ((float) Math.toRadians(rotZ)));
        }
        m.translate(ox / 16f, oy / 16f, oz / 16f);
        cubeHere(w, h, d, argb, lt);
        m.pop();
    }

    /** Box of w x h x d pixels centered on the current matrix origin. */
    private void cubeHere(float w, float h, float d, int argb, int lt) {
        batch.add(new Cube(m.peek().copy(), w / 32f, h / 32f, d / 32f, argb, lt));
    }
}
