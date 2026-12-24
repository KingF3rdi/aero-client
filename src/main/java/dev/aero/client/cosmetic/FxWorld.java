package dev.aero.client.cosmetic;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Our own world-space effects: glowing particles and smooth ribbons drawn in the normal world render pass, so
 * trails, kill/mace effects and custom totem pops don't depend on the vanilla particle engine or the player's
 * particle setting. Particle positions are computed analytically from the spawn time (no per-tick simulation);
 * ribbons follow the players' positions frame by frame.
 */
public final class FxWorld {
    private static final class P {
        long t0;
        int life;
        double x0, y0, z0, vx, vy, vz, g;
        float s0, s1;
        int color;
        double r0, rv, w, a0;
        float yaw, spin;
        Shape shape = Shape.GLOW;
        /** Color it turns into while it fades. */
        int to;
    }

    /** GLOW is a soft point of light, SPARKLE a twinkling star of light; the others are little flat pictures. */
    private enum Shape { GLOW, SPARKLE, HEART, PETAL, FLAKE, STEP, BUTTERFLY, RING }

    /** Per-player trail state (footstep rhythm, helix/rainbow phase). */
    public static final class Walker {
        double x, z, acc;
        boolean have, left, ground;
        float phase;
        /** Ribbon trails: whose it is, what it looks like, and where they have been. */
        net.minecraft.entity.player.PlayerEntity owner;
        String ribbon;
        int color;
        double way;
        final java.util.ArrayDeque<Point> path = new java.util.ArrayDeque<>();
    }

    /** A place on somebody's way: position, sideways unit vector, distance walked so far, time. */
    private record Point(double x, double y, double z, double sx, double sz, double way, long at) {}

    /** Trails drawn as ribbons along the way, and how long the way stays (ms). */
    private static final java.util.Map<String, Integer> RIBBONS = java.util.Map.of("silk", 1100, "neonwall", 1600, "comet", 800,
            "storm", 700, "aurora", 2200, "galaxy", 1300, "rainbow", 1500, "helix", 1300, "circle", 300);

    public static boolean isRibbon(String id) {
        return RIBBONS.containsKey(id);
    }

    private static final java.util.ArrayDeque<P> LIST = new java.util.ArrayDeque<>();
    private static final int MAX = 900;
    private static final double MAX_DIST_SQ = 72 * 72;

    private FxWorld() {}

    public static void register() {
        try {
            WorldRenderEvents.AFTER_ENTITIES.register(FxWorld::render);
        } catch (Throwable ignored) {
        }
    }

    private static ThreadLocalRandom rnd() {
        return ThreadLocalRandom.current();
    }

    private static P add(int life, double x, double y, double z, double vx, double vy, double vz, double g,
                         float s0, float s1, int color) {
        P p = new P();
        p.t0 = System.currentTimeMillis();
        p.life = life;
        p.x0 = x;
        p.y0 = y;
        p.z0 = z;
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.g = g;
        p.s0 = s0;
        p.s1 = s1;
        p.color = color;
        p.to = color;
        synchronized (LIST) {
            if (LIST.size() >= MAX) {
                LIST.pollFirst();
            }
            LIST.addLast(p);
        }
        return p;
    }

    private static void swirl(P p, double r0, double rv, double w, double a0) {
        p.r0 = r0;
        p.rv = rv;
        p.w = w;
        p.a0 = a0;
    }

    private static int tint(int base, float f) {
        return CubeDraw.shade(base, f);
    }

    // ---- emitters -------------------------------------------------------------------------

    /** Aura: two lights circling the feet, also while standing still (called every tick). */
    public static void aura(int color, Walker wk, double x, double y, double z) {
        for (int i = 0; i < 2; i++) {
            P p = add(900, x, y + 0.08, z, 0, 0.5, 0, 0, 0.26f, 0.04f, color);
            p.to = CubeDraw.mix(color, 0xFFFFFFFF, 0.5f);
            swirl(p, 0.7, -0.15, 3.2, wk.phase + i * Math.PI);
        }
        wk.phase += 0.42f;
    }

    /** Jump rings: rings of light that spread out over the ground where the player took off. */
    public static void ring(int color, double x, double y, double z) {
        add(700, x, y + 0.04, z, 0, 0, 0, 0, 0.2f, 1.7f, color).shape = Shape.RING;
        add(900, x, y + 0.05, z, 0, 0, 0, 0, 0.1f, 1.05f, CubeDraw.mix(color, 0xFFFFFFFF, 0.5f)).shape = Shape.RING;
        for (int i = 0; i < 14; i++) {
            swirl(add(620, x, y + 0.05, z, 0, 0.7, 0, 1.2, 0.18f, 0.02f, color), 0.25, 1.7, 0, i * Math.PI * 2 / 14);
        }
    }

    /** One trail step for a player who moved (dx, dz) since the last tick and now stands at (x, y, z). */
    public static void trail(String id, int color, Walker wk, double x, double y, double z, double dx, double dz) {
        var r = rnd();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double px = -dz / dist; // unit vector to the player's side
        double pz = dx / dist;
        int bright = CubeDraw.mix(color, 0xFFFFFFFF, 0.55f);
        switch (id) {
            case "steps" -> { // glowing footprints, left and right
                wk.acc += dist;
                if (wk.acc >= 0.55) {
                    wk.acc = 0;
                    wk.left = !wk.left;
                    double off = wk.left ? 0.13 : -0.13;
                    P p = add(2600, x + px * off, y + 0.02, z + pz * off, 0, 0, 0, 0, 0.17f, 0.17f, color);
                    p.shape = Shape.STEP;
                    p.yaw = (float) Math.atan2(dx, dz);
                    add(900, x + px * off, y + 0.06, z + pz * off, 0, 0.25, 0, 0, 0.3f, 0.02f, color);
                }
            }
            case "sakura" -> { // petals tumbling down around the player
                for (int i = 0; i < 2; i++) {
                    P p = add(2400, x + jitter(0.55), y + 1.5 + r.nextDouble() * 0.6, z + jitter(0.55), jitter(0.2), -0.55, jitter(0.2), 0,
                            0.17f, 0.12f, r.nextBoolean() ? color : bright);
                    swirl(p, 0.14, 0.06, 2.5, r.nextDouble() * 6.28);
                    p.shape = Shape.PETAL;
                    p.spin = 2f + r.nextFloat() * 3f;
                    p.yaw = r.nextFloat() * 6.28f;
                }
            }
            case "butterflies" -> { // they flutter up and away
                wk.acc += dist;
                if (wk.acc >= 0.45) {
                    wk.acc = 0;
                    P p = add(2600, x + jitter(0.3), y + 0.4 + r.nextDouble() * 0.9, z + jitter(0.3), jitter(0.5), 0.45, jitter(0.5), 0,
                            0.2f, 0.13f, r.nextInt(3) == 0 ? bright : color);
                    swirl(p, 0.1, 0.18, 2.2 + r.nextDouble(), r.nextDouble() * 6.28);
                    p.shape = Shape.BUTTERFLY;
                    p.yaw = r.nextFloat() * 6.28f;
                    p.spin = 0.8f;
                }
            }
            case "stars" -> { // twinkling stars left hanging in the air
                P p = add(1500, x + jitter(0.5), y + 0.3 + r.nextDouble() * 1.4, z + jitter(0.5), 0, 0.05, 0, 0, 0.42f, 0.1f,
                        r.nextInt(3) == 0 ? 0xFFFFFFFF : color);
                p.shape = Shape.SPARKLE;
                p.yaw = r.nextFloat() * 6.28f;
                add(900, x + jitter(0.5), y + 0.2 + r.nextDouble() * 1.4, z + jitter(0.5), 0, 0.1, 0, 0, 0.13f, 0.02f, color);
            }
            case "heart" -> {
                P p = add(1300, x + jitter(0.4), y + 0.2 + r.nextDouble() * 0.7, z + jitter(0.4), jitter(0.1), 0.6, jitter(0.1), 0, 0.2f, 0.07f, r.nextInt(3) == 0 ? bright : color);
                p.shape = Shape.HEART;
                swirl(p, 0.07, 0, 4, r.nextDouble() * 6.28);
            }
            case "snow" -> {
                P p = add(1900, x + jitter(0.55), y + 1.2 + r.nextDouble() * 0.7, z + jitter(0.55), jitter(0.2), -0.65, jitter(0.2), 0, 0.17f, 0.1f, color);
                p.shape = Shape.FLAKE;
                p.spin = 1.4f;
                swirl(p, 0.08, 0, 2.4, r.nextDouble() * 6.28);
                add(1100, x + jitter(0.4), y + 0.1, z + jitter(0.4), 0, 0.15, 0, 0, 0.14f, 0.02f, color);
            }
            case "flame" -> { // tongues of fire: white-yellow at the bottom, red as they go out
                int n = Math.max(2, (int) Math.ceil(dist / 0.07));
                for (int k = 1; k <= n; k++) {
                    double f = k / (double) n;
                    P p = add(420 + r.nextInt(360), x - dx * (1 - f) + jitter(0.13), y + 0.08, z - dz * (1 - f) + jitter(0.13), jitter(0.15), 1.1 + r.nextDouble() * 1.1, jitter(0.15), -0.5,
                            0.4f + r.nextFloat() * 0.18f, 0.05f, CubeDraw.mix(color, 0xFFFFE890, 0.6f));
                    p.to = CubeDraw.mix(color, 0xFFC01808, 0.75f);
                }
                if (r.nextInt(2) == 0) {
                    add(1300, x + jitter(0.3), y + 0.3, z + jitter(0.3), jitter(0.5), 1.4, jitter(0.5), 0.4, 0.08f, 0.02f, 0xFFFFC060);
                }
            }
            case "void" -> {
                for (int i = 0; i < 2; i++) {
                    P p = add(1100, x, y + 0.1, z, 0, 0.7, 0, 0, 0.3f, 0.04f, color);
                    p.to = 0xFF30106A;
                    swirl(p, 0.35, -0.2, 4, r.nextDouble() * 6.28);
                }
            }
            case "gold" -> {
                add(1000, x + jitter(0.35), y + 0.1 + r.nextDouble() * 0.9, z + jitter(0.35), 0, 0.25, 0, 0, 0.17f, 0.02f, color);
                P p = add(900, x + jitter(0.4), y + 0.2 + r.nextDouble() * 1.2, z + jitter(0.4), 0, -0.2, 0, 0, 0.26f, 0.05f, bright);
                p.shape = Shape.SPARKLE;
                p.yaw = r.nextFloat() * 6.28f;
            }
            case "magma" -> {
                for (int i = 0; i < 3; i++) {
                    P p = add(900, x + jitter(0.2), y + 0.1, z + jitter(0.2), jitter(0.9), 1.2 + r.nextDouble() * 1.4, jitter(0.9), 6, 0.26f, 0.06f, CubeDraw.mix(color, 0xFFFFE080, 0.5f));
                    p.to = 0xFFA01808;
                }
            }
            case "plasma" -> {
                for (int i = 0; i < 3; i++) {
                    P p = add(850, x, y + 0.3 + i * 0.4, z, 0, 0.3, 0, 0, 0.24f, 0.03f, bright);
                    p.to = color;
                    swirl(p, 0.4, 0.35, 8, wk.phase + i * 2.1);
                }
                wk.phase += 0.7f;
            }
            case "spirit" -> {
                P p = add(1700, x + jitter(0.25), y + 0.3 + r.nextDouble() * 0.5, z + jitter(0.25), jitter(0.1), 0.5, jitter(0.1), 0, 0.5f, 0.1f, color);
                swirl(p, 0.1, 0.05, 2.5, r.nextDouble() * 6.28);
            }
            default -> {
                for (int i = 0; i < 4; i++) {
                    P p = add(650, x + jitter(0.15), y + 0.1, z + jitter(0.15), jitter(1.3), 0.9 + r.nextDouble(), jitter(1.3), 4, 0.17f, 0.02f, bright);
                    p.to = color;
                }
            }
        }
    }

    private static double jitter(double amp) {
        return (rnd().nextDouble() - 0.5) * 2 * amp;
    }

    public static void kill(String id, int color, double x, double y, double z) {
        var r = rnd();
        switch (id) {
            case "ember" -> {
                for (int i = 0; i < 18; i++) {
                    add(1100, x + jitter(0.4), y + 0.2 + r.nextDouble(), z + jitter(0.4), jitter(0.5), 0.9 + r.nextDouble(), jitter(0.5), -0.6,
                            0.16f, 0.02f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                }
            }
            case "venom" -> {
                for (int i = 0; i < 16; i++) {
                    add(1200, x + jitter(0.3), y + 0.3, z + jitter(0.3), jitter(1.2), 0.8 + r.nextDouble(), jitter(1.2), 1.5, 0.14f, 0.03f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                }
            }
            case "lightning" -> {
                double cx = x, cz = z;
                for (int i = 0; i < 16; i++) {
                    cx += jitter(0.18);
                    cz += jitter(0.18);
                    add(420, cx, y + i * 0.45, cz, 0, 0, 0, 0, 0.2f, 0.05f, i % 3 == 0 ? 0xFFFFFFFF : color);
                }
                for (int i = 0; i < 10; i++) {
                    add(500, x, y + 0.2, z, jitter(3), 1 + r.nextDouble() * 2, jitter(3), 6, 0.1f, 0.02f, color);
                }
            }
            case "soul" -> {
                for (int i = 0; i < 12; i++) {
                    P p = add(1500, x, y + 0.2, z, 0, 0.8 + r.nextDouble() * 0.6, 0, 0, 0.2f, 0.02f, tint(color, 0.8f + r.nextFloat() * 0.5f));
                    swirl(p, 0.2 + r.nextDouble() * 0.4, 0.1, 3 + r.nextDouble() * 2, r.nextDouble() * 6.28);
                }
            }
            case "void" -> {
                for (int i = 0; i < 20; i++) {
                    P p = add(700, x, y + 0.9, z, 0, 0, 0, 0, 0.16f, 0.02f, tint(color, 0.6f + r.nextFloat() * 0.7f));
                    swirl(p, 1.6, -2.2, 6, r.nextDouble() * 6.28);
                }
            }
            case "totem" -> {
                for (int i = 0; i < 22; i++) {
                    add(1000, x, y + 1, z, jitter(2.5), 1 + r.nextDouble() * 2.5, jitter(2.5), 5, 0.15f, 0.02f,
                            r.nextBoolean() ? 0xFF8CE060 : 0xFFFFD040);
                }
            }
            case "nova" -> {
                for (int i = 0; i < 28; i++) {
                    P p = add(700, x, y + 1, z, 0, jitter(0.4), 0, 0, 0.17f, 0.02f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                    swirl(p, 0.2, 3.4, 0, i * 6.283 / 28);
                }
            }
            default -> {
                for (int i = 0; i < 20; i++) {
                    add(800, x, y + 1, z, jitter(3), 0.5 + r.nextDouble() * 2.5, jitter(3), 4, 0.13f, 0.02f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                }
            }
        }
    }

    public static void mace(String id, int color, double x, double y, double z) {
        var r = rnd();
        switch (id) {
            case "quake" -> {
                for (int i = 0; i < 34; i++) {
                    add(900, x + jitter(0.3), y + 0.1, z + jitter(0.3), jitter(2.2), 1.5 + r.nextDouble() * 3, jitter(2.2), 12, 0.15f, 0.04f, tint(color, 0.6f + r.nextFloat() * 0.6f));
                }
            }
            case "thunder" -> kill("lightning", color, x, y, z);
            case "crater" -> {
                for (int i = 0; i < 26; i++) {
                    add(1100, x + jitter(0.4), y + 0.1, z + jitter(0.4), jitter(1.6), 3 + r.nextDouble() * 4, jitter(1.6), 16, 0.2f, 0.08f, tint(color, 0.5f + r.nextFloat() * 0.6f));
                }
            }
            case "nova" -> {
                for (int i = 0; i < 40; i++) {
                    P p = add(900, x, y + 0.6, z, 0, 0.7 + jitter(0.4), 0, 0, 0.16f, 0.02f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                    swirl(p, 0.2, 3.8, 3, i * 6.283 / 40);
                }
            }
            default -> {
                for (int i = 0; i < 40; i++) {
                    P p = add(800, x, y + 0.1, z, 0, 0.1, 0, 0, 0.16f, 0.03f, tint(color, 0.7f + r.nextFloat() * 0.6f));
                    swirl(p, 0.3, 4.2, 0, i * 6.283 / 40);
                }
            }
        }
    }

    // ---- rendering ------------------------------------------------------------------------

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (mc.world == null || matrices == null || consumers == null) {
            synchronized (LIST) {
                LIST.clear();
            }
            return;
        }
        long now = System.currentTimeMillis();
        var camera = mc.gameRenderer.getCamera();
        cam = camera.getCameraPos();
        camera.getRotation().transform(1f, 0f, 0f, RIGHT);
        camera.getRotation().transform(0f, 1f, 0f, UP);
        entry = matrices.peek();
        float part = mc.getRenderTickCounter().getTickProgress(false);
        for (Walker w : CosmeticEffects.WALKERS.values()) {
            follow(w, now, part);
        }
        // Everything lives on the render thread, so draw straight from the list (no per-frame copy).
        // Solid shapes first, then light: each layer is one draw call.
        synchronized (LIST) {
            LIST.removeIf(p -> now - p.t0 > p.life);
            // Light is half painted and half added: only added it turns white in front of a bright sky.
            out = consumers.getBuffer(PAINT);
            lightLayer = false;
            gain = 1f;
            ribbons(false, now);
            particles(false, now);
            gain = 0.6f;
            ribbons(true, now);
            particles(true, now);
            out = consumers.getBuffer(RenderLayers.dragonRays());
            lightLayer = true;
            gain = 0.55f;
            ribbons(true, now);
            particles(true, now);
        }
        out = null;
    }

    // Set for the frame being drawn.
    private static Vec3d cam = Vec3d.ZERO;
    private static final org.joml.Vector3f RIGHT = new org.joml.Vector3f();
    private static final org.joml.Vector3f UP = new org.joml.Vector3f();
    private static MatrixStack.Entry entry;
    private static VertexConsumer out;

    /** Notes where a player with a ribbon trail is now and forgets the old end of the way. */
    private static void follow(Walker w, long now, float part) {
        if (w.ribbon == null || w.owner == null || w.owner.isRemoved()) {
            w.path.clear();
            return;
        }
        int life = RIBBONS.get(w.ribbon);
        while (!w.path.isEmpty() && now - w.path.peekFirst().at > life) {
            w.path.pollFirst();
        }
        Vec3d at = w.owner.getLerpedPos(part);
        Point last = w.path.peekLast();
        if (last == null) {
            w.path.addLast(new Point(at.x, at.y, at.z, 1, 0, w.way, now));
            return;
        }
        double dx = at.x - last.x;
        double dy = at.y - last.y;
        double dz = at.z - last.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > 5) {
            w.path.clear(); // teleported
        } else if (d > 0.05) {
            double flat = Math.sqrt(dx * dx + dz * dz);
            double sx = flat < 0.01 ? last.sx : -dz / flat;
            double sz = flat < 0.01 ? last.sz : dx / flat;
            // the side turns slowly, otherwise a ribbon folds over in corners
            double mx = last.sx * 0.6 + sx * 0.4;
            double mz = last.sz * 0.6 + sz * 0.4;
            double l = Math.sqrt(mx * mx + mz * mz);
            if (l > 0.05) {
                sx = mx / l;
                sz = mz / l;
            }
            w.way += d;
            w.path.addLast(new Point(at.x, at.y, at.z, sx, sz, w.way, now));
        }
    }

    // ---- ribbons ----------------------------------------------------------------------------

    /** One strip along the way. Everything is asked per point: f = 0 at the player, 1 at the end that fades. */
    private interface Strand {
        /** Fills o with: side, up (blocks from the way), half width, alpha 0..1. */
        void at(Point p, float f, float[] o);
    }

    private interface Tint {
        int at(Point p, float f);
    }

    private static final int FACING = 0, STANDING = 1, FLAT = 2;

    /** See-through, seen from both sides, and never hides what is drawn behind it later. */
    private static final RenderLayer PAINT = RenderLayer.of("aero_paint", net.minecraft.client.render.RenderSetup.builder(
            com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.gl.RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(net.minecraft.util.Identifier.of("aero", "pipeline/paint")).withCull(false).withDepthWrite(false).build()).translucent().build());
    private static boolean lightLayer;
    private static float gain;

    private static void put(float x, float y, float z, int argb) {
        CubeDraw.glow(entry, out, x, y, z, gain == 1f ? argb : (int) ((argb >>> 24) * gain) << 24 | argb & 0xFFFFFF);
    }

    private static void ribbons(boolean light, long now) {
        for (Walker w : CosmeticEffects.WALKERS.values()) {
            if (w.ribbon == null || w.path.isEmpty()) {
                continue;
            }
            int life = RIBBONS.get(w.ribbon);
            int c = w.color;
            int white = CubeDraw.mix(c, 0xFFFFFFFF, 0.65f);
            double t = (now % 1_000_000) / 1000.0;
            switch (w.ribbon) {
                case "silk" -> {
                    for (int s = -1; s <= 1; s += 2) {
                        int sd = s;
                        Strand cloth = (p, f, o) -> {
                            o[0] = sd * (0.2f + 0.14f * f) + (float) Math.sin(p.way * 2.6 + t * 4 + sd) * 0.13f * f;
                            o[1] = 1.22f - 0.35f * f + (float) Math.sin(p.way * 3.4 + t * 5 + sd * 2) * 0.12f * f;
                            o[2] = 0.085f * (1 - f * 0.55f);
                            o[3] = 1 - f * f;
                        };
                        if (light) {
                            strip(w, now, life, STANDING, wider(cloth, 2.6f, 0.16f), (p, f) -> c, true);
                        } else {
                            strip(w, now, life, STANDING, cloth, (p, f) -> CubeDraw.mix(CubeDraw.shade(c, 0.85f + 0.25f * (float) Math.sin(p.way * 5 + t * 5)), white, f * 0.5f), false);
                        }
                    }
                }
                case "neonwall" -> {
                    if (light) {
                        wall(w, now, life, 0.02f, (p, f) -> 0.95f * (1 - f * f * f), (p, f) -> c, 0.75f, 0.28f);
                        for (int k = 0; k < 2; k++) {
                            boolean topEdge = k == 0;
                            Strand edge = (p, f, o) -> {
                                o[1] = topEdge ? 0.02f + 0.95f * (1 - f * f * f) : 0.03f;
                                o[2] = 0.022f;
                                o[3] = 1 - f * f;
                            };
                            strip(w, now, life, FACING, wider(edge, 5f, 0.6f), (p, f) -> c, true);
                            strip(w, now, life, FACING, edge, (p, f) -> white, false);
                        }
                    }
                }
                case "comet" -> {
                    if (light) {
                        Strand tail = (p, f, o) -> {
                            o[1] = 0.95f;
                            o[2] = 0.34f * (1 - f);
                            o[3] = (1 - f) * 0.85f;
                        };
                        strip(w, now, life, FACING, wider(tail, 1.7f, 0.5f), (p, f) -> c, true);
                        strip(w, now, life, FACING, wider(tail, 0.6f, 1f), (p, f) -> CubeDraw.mix(0xFFFFFFFF, c, Math.min(1, f * 1.6f)), true);
                    }
                }
                case "storm" -> {
                    if (light) {
                        long beat = now / 55;
                        for (int k = 0; k < 3; k++) {
                            int bolt = k;
                            Strand arc = (p, f, o) -> {
                                int i = (int) Math.floor(p.way * 5);
                                o[0] = jag(i, beat, bolt) * 0.34f;
                                o[1] = 0.95f + jag(i, beat, bolt + 7) * 0.55f;
                                o[2] = 0.02f;
                                o[3] = (1 - f) * (jag(bolt, beat, 3) > -0.6f ? 1f : 0.15f);
                            };
                            strip(w, now, life, FACING, wider(arc, 8f, 0.45f), (p, f) -> c, true);
                            strip(w, now, life, FACING, arc, (p, f) -> 0xFFFFFFFF, false);
                        }
                    }
                }
                case "aurora" -> {
                    if (light) {
                        for (int k = 0; k < 2; k++) {
                            int layer = k;
                            int second = layer == 0 ? 0xFF3C8CFF : 0xFFB050FF;
                            curtain(w, now, life, (p, f, o) -> {
                                o[0] = (float) Math.sin(p.way * 1.5 + t * 1.3 + layer * 2.4) * 0.32f * (0.3f + f) + (layer - 0.5f) * 0.3f;
                                o[1] = 0.05f + 0.25f * f;
                                o[2] = 1.15f + 0.5f * (float) Math.sin(p.way * 2.7 - t * 2 + layer);
                                o[3] = 0.75f * (1 - f) * (0.65f + 0.35f * (float) Math.sin(p.way * 9 + t * 3));
                            }, (p, f) -> CubeDraw.mix(c, second, 0.5f + 0.5f * (float) Math.sin(p.way * 0.9 + t * 0.6 + layer)));
                        }
                    }
                }
                case "galaxy" -> {
                    if (light) {
                        for (int k = 0; k < 3; k++) {
                            int arm = k;
                            strip(w, now, life, FACING, (p, f, o) -> {
                                double a = p.way * 1.7 + arm * 2.1 - t * 1.5;
                                o[0] = (float) Math.cos(a) * 0.2f;
                                o[1] = 0.95f + (float) Math.sin(a) * 0.32f;
                                o[2] = 0.36f * (1 - f * 0.4f);
                                o[3] = 0.42f * (1 - f);
                            }, (p, f) -> arm == 0 ? c : arm == 1 ? 0xFF3C5CFF : 0xFFFF4FB8, true);
                        }
                    }
                }
                case "rainbow" -> {
                    if (!light) {
                        for (int b = 0; b < 6; b++) {
                            int band = b;
                            int col = java.awt.Color.HSBtoRGB(band / 6.6f, 0.82f, 1f);
                            strip(w, now, life, FLAT, (p, f, o) -> {
                                o[0] = (band - 2.5f) * 0.1f * (1 - f * 0.35f);
                                o[1] = 0.04f;
                                o[2] = 0.051f * (1 - f * 0.35f);
                                o[3] = 0.95f * (1 - f * f);
                            }, (p, f) -> CubeDraw.mix(col, 0xFFFFFFFF, 0.25f * (1 + (float) Math.sin(p.way * 4 - t * 7)) / 2), false);
                        }
                    } else {
                        strip(w, now, life, FLAT, (p, f, o) -> {
                            o[1] = 0.05f;
                            o[2] = 0.6f * (1 - f * 0.35f);
                            o[3] = 0.3f * (1 - f);
                        }, (p, f) -> java.awt.Color.HSBtoRGB((float) (p.way * 0.15 - t * 0.3), 0.6f, 1f), true);
                    }
                }
                case "helix" -> {
                    for (int k = 0; k < 2; k++) {
                        int strand = k;
                        Strand coil = (p, f, o) -> {
                            double a = p.way * 4.2 + strand * Math.PI;
                            o[0] = (float) Math.cos(a) * 0.36f;
                            o[1] = 0.95f + (float) Math.sin(a) * 0.36f;
                            o[2] = 0.038f * (1 - f * 0.4f);
                            o[3] = 1 - f * f;
                        };
                        int col = strand == 0 ? c : white;
                        if (light) {
                            strip(w, now, life, FACING, wider(coil, 4f, 0.4f), (p, f) -> col, true);
                        } else {
                            strip(w, now, life, FACING, coil, (p, f) -> col, false);
                        }
                    }
                }
                case "circle" -> {
                    if (light) {
                        magicCircle(w, c, white, t);
                    }
                }
                default -> {
                }
            }
        }
    }

    private static float jag(int i, long beat, int salt) {
        long h = (i * 73_856_093L) ^ (beat * 19_349_663L) ^ (salt * 83_492_791L);
        h = (h ^ (h >>> 13)) * 1_274_126_177L;
        return ((h >>> 16) & 0xFFFF) / 32768f - 1f;
    }

    private static Strand wider(Strand s, float width, float alpha) {
        return (p, f, o) -> {
            s.at(p, f, o);
            o[2] *= width;
            o[3] *= alpha;
        };
    }

    private static final float[] O = new float[4];

    /** Strip along a player's way; soft = bright in the middle and gone at both edges (light layer only). */
    private static void strip(Walker w, long now, int life, int how, Strand s, Tint tint, boolean soft) {
        float ax = 0, ay = 0, az = 0, awx = 0, awy = 0, awz = 0;
        int ac = 0;
        float px = 0, py = 0, pz = 0;
        boolean have = false;
        boolean drawn = false;
        for (var it = w.path.descendingIterator(); it.hasNext(); ) { // from the player to the end
            Point p = it.next();
            float f = Math.min(1f, (now - p.at) / (float) life);
            O[0] = O[1] = O[2] = O[3] = 0;
            s.at(p, f, O);
            float x = (float) (p.x + p.sx * O[0] - cam.x);
            float y = (float) (p.y + O[1] - cam.y);
            float z = (float) (p.z + p.sz * O[0] - cam.z);
            int c = tint.at(p, f) & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, O[3]))) << 24;
            float wx, wy, wz;
            if (how == STANDING) {
                wx = 0;
                wy = O[2];
                wz = 0;
            } else if (how == FLAT) {
                wx = (float) p.sx * O[2];
                wy = 0;
                wz = (float) p.sz * O[2];
            } else { // turned to the camera: across the line and the view
                float dx = have ? x - px : (float) p.sz, dy = have ? y - py : 0, dz = have ? z - pz : (float) -p.sx;
                wx = dy * z - dz * y;
                wy = dz * x - dx * z;
                wz = dx * y - dy * x;
                float l = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
                if (l < 1e-5f) {
                    wx = 0;
                    wy = O[2];
                    wz = 0;
                } else {
                    wx *= O[2] / l;
                    wy *= O[2] / l;
                    wz *= O[2] / l;
                }
                if (drawn && wx * awx + wy * awy + wz * awz < 0) {
                    wx = -wx;
                    wy = -wy;
                    wz = -wz;
                }
            }
            if (have) {
                if (soft) {
                    quad(ax, ay, az, ac, x, y, z, c, x + wx, y + wy, z + wz, c & 0xFFFFFF, ax + awx, ay + awy, az + awz, ac & 0xFFFFFF);
                    quad(ax, ay, az, ac, x, y, z, c, x - wx, y - wy, z - wz, c & 0xFFFFFF, ax - awx, ay - awy, az - awz, ac & 0xFFFFFF);
                } else {
                    quad(ax - awx, ay - awy, az - awz, ac, x - wx, y - wy, z - wz, c, x + wx, y + wy, z + wz, c, ax + awx, ay + awy, az + awz, ac);
                }
                drawn = true;
            }
            px = x;
            py = y;
            pz = z;
            ax = x;
            ay = y;
            az = z;
            awx = wx;
            awy = wy;
            awz = wz;
            ac = c;
            have = true;
        }
    }

    private interface Num {
        float at(Point p, float f);
    }

    /** Standing wall of light: "low" alpha at the bottom, "high" at the top. */
    private static void wall(Walker w, long now, int life, float from, Num height, Tint tint, float low, float high) {
        Point a = null;
        float fa = 0;
        for (var it = w.path.descendingIterator(); it.hasNext(); ) {
            Point p = it.next();
            float f = Math.min(1f, (now - p.at) / (float) life);
            if (a != null) {
                int ca = tint.at(a, fa) & 0xFFFFFF;
                int cb = tint.at(p, f) & 0xFFFFFF;
                quad((float) (a.x - cam.x), (float) (a.y + from - cam.y), (float) (a.z - cam.z), ca | (int) (255 * low * (1 - fa)) << 24,
                        (float) (p.x - cam.x), (float) (p.y + from - cam.y), (float) (p.z - cam.z), cb | (int) (255 * low * (1 - f)) << 24,
                        (float) (p.x - cam.x), (float) (p.y + from + height.at(p, f) - cam.y), (float) (p.z - cam.z), cb | (int) (255 * high * (1 - f)) << 24,
                        (float) (a.x - cam.x), (float) (a.y + from + height.at(a, fa) - cam.y), (float) (a.z - cam.z), ca | (int) (255 * high * (1 - fa)) << 24);
            }
            a = p;
            fa = f;
        }
    }

    /** Hanging light: o = side, bottom, height, alpha; brightest low, gone at the top. */
    private static void curtain(Walker w, long now, int life, Strand s, Tint tint) {
        boolean have = false;
        float ax = 0, ay = 0, az = 0, ah = 0;
        int ac = 0;
        for (var it = w.path.descendingIterator(); it.hasNext(); ) {
            Point p = it.next();
            float f = Math.min(1f, (now - p.at) / (float) life);
            O[0] = O[1] = O[2] = O[3] = 0;
            s.at(p, f, O);
            float x = (float) (p.x + p.sx * O[0] - cam.x);
            float y = (float) (p.y + O[1] - cam.y);
            float z = (float) (p.z + p.sz * O[0] - cam.z);
            float h = O[2];
            int c = tint.at(p, f) & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, O[3]))) << 24;
            if (have) {
                float am = ay + ah * 0.22f, bm = y + h * 0.22f;
                quad(ax, ay, az, ac & 0xFFFFFF, x, y, z, c & 0xFFFFFF, x, bm, z, c, ax, am, az, ac);
                quad(ax, am, az, ac, x, bm, z, c, x, y + h, z, c & 0xFFFFFF, ax, ay + ah, az, ac & 0xFFFFFF);
            }
            ax = x;
            ay = y;
            az = z;
            ah = h;
            ac = c;
            have = true;
        }
    }

    /** Turning circle with a six-pointed star under a player's feet. */
    private static void magicCircle(Walker w, int c, int white, double t) {
        Vec3d at = w.owner.getLerpedPos(MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false));
        float x = (float) (at.x - cam.x), y = (float) (at.y + 0.03 - cam.y), z = (float) (at.z - cam.z);
        float pulse = 0.8f + 0.2f * (float) Math.sin(t * 3);
        annulus(x, y, z, 1.05f, 0.03f, white, pulse);
        annulus(x, y, z, 1.05f, 0.16f, c, 0.7f * pulse);
        annulus(x, y, z, 0.78f, 0.02f, white, 0.8f * pulse);
        annulus(x, y, z, 0.78f, 0.1f, c, 0.5f * pulse);
        for (int tri = 0; tri < 2; tri++) {
            double turn = (tri == 0 ? 1 : -1) * t * 0.8;
            for (int i = 0; i < 3; i++) {
                double a = turn + i * Math.PI * 2 / 3;
                double b = a + Math.PI * 2 / 3;
                line(x, y, z, (float) Math.cos(a) * 0.78f, (float) Math.sin(a) * 0.78f, (float) Math.cos(b) * 0.78f, (float) Math.sin(b) * 0.78f, 0.05f, c, 0.9f * pulse);
                line(x, y, z, (float) Math.cos(a) * 0.78f, (float) Math.sin(a) * 0.78f, (float) Math.cos(b) * 0.78f, (float) Math.sin(b) * 0.78f, 0.016f, white, pulse);
            }
        }
        for (int i = 0; i < 12; i++) { // marks between the two rings
            double a = -t * 0.5 + i * Math.PI / 6;
            float r1 = 0.84f, r2 = i % 3 == 0 ? 1.0f : 0.93f;
            line(x, y, z, (float) Math.cos(a) * r1, (float) Math.sin(a) * r1, (float) Math.cos(a) * r2, (float) Math.sin(a) * r2, 0.035f, white, pulse);
        }
        for (int i = 0; i < 40; i++) { // light rising from the outer ring
            double a = i * Math.PI / 20;
            double b = (i + 1) * Math.PI / 20;
            float h = 0.34f + 0.12f * (float) Math.sin(i * Math.PI / 4 + t * 4);
            float h2 = 0.34f + 0.12f * (float) Math.sin((i + 1) * Math.PI / 4 + t * 4);
            int on = c & 0xFFFFFF | (int) (110 * pulse) << 24;
            float x1 = x + (float) Math.cos(a) * 1.05f, z1 = z + (float) Math.sin(a) * 1.05f, x2 = x + (float) Math.cos(b) * 1.05f, z2 = z + (float) Math.sin(b) * 1.05f;
            quad(x1, y, z1, on, x2, y, z2, on, x2, y + h2, z2, c & 0xFFFFFF, x1, y + h, z1, c & 0xFFFFFF);
        }
    }

    /** Ring of light on the ground, "wide" to both sides. */
    private static void annulus(float x, float y, float z, float r, float wide, int col, float alpha) {
        int on = col & 0xFFFFFF | (int) (255 * Math.max(0, Math.min(1, alpha))) << 24;
        int off = col & 0xFFFFFF;
        for (int i = 0; i < 40; i++) {
            float ca = (float) Math.cos(i * Math.PI / 20), sa = (float) Math.sin(i * Math.PI / 20);
            float cb = (float) Math.cos((i + 1) * Math.PI / 20), sb = (float) Math.sin((i + 1) * Math.PI / 20);
            for (int s = -1; s <= 1; s += 2) {
                float q = r + s * wide;
                quad(x + ca * r, y, z + sa * r, on, x + cb * r, y, z + sb * r, on, x + cb * q, y, z + sb * q, off, x + ca * q, y, z + sa * q, off);
            }
        }
    }

    private static void line(float x, float y, float z, float x1, float z1, float x2, float z2, float wide, int col, float alpha) {
        int on = col & 0xFFFFFF | (int) (255 * Math.min(1, alpha)) << 24;
        float l = Math.max(1e-4f, (float) Math.hypot(x2 - x1, z2 - z1));
        float nx = -(z2 - z1) / l * wide, nz = (x2 - x1) / l * wide;
        for (int s = -1; s <= 1; s += 2) {
            quad(x + x1, y, z + z1, on, x + x2, y, z + z2, on, x + x2 + nx * s, y, z + z2 + nz * s, col & 0xFFFFFF, x + x1 + nx * s, y, z + z1 + nz * s, col & 0xFFFFFF);
        }
    }

    /** Four corners with their colors; the light layer takes triangles and needs both sides, the other one quads. */
    private static void quad(float x1, float y1, float z1, int c1, float x2, float y2, float z2, int c2,
                             float x3, float y3, float z3, int c3, float x4, float y4, float z4, int c4) {
        if (!lightLayer) {
            put(x1, y1, z1, c1);
            put(x2, y2, z2, c2);
            put(x3, y3, z3, c3);
            put(x4, y4, z4, c4);
            return;
        }
        put(x1, y1, z1, c1);
        put(x2, y2, z2, c2);
        put(x3, y3, z3, c3);
        put(x1, y1, z1, c1);
        put(x3, y3, z3, c3);
        put(x4, y4, z4, c4);
        put(x1, y1, z1, c1);
        put(x3, y3, z3, c3);
        put(x2, y2, z2, c2);
        put(x1, y1, z1, c1);
        put(x4, y4, z4, c4);
        put(x3, y3, z3, c3);
    }

    // ---- particles --------------------------------------------------------------------------

    private static final float[] HEART = {0, 0.45f, 0.3f, 0.85f, 0.7f, 0.95f, 1f, 0.6f, 0.9f, 0.1f, 0.5f, -0.45f, 0, -1f, -0.5f, -0.45f, -0.9f, 0.1f, -1f, 0.6f, -0.7f, 0.95f, -0.3f, 0.85f};
    private static final float[] PETAL = {0, -1f, 0.55f, -0.35f, 0.65f, 0.35f, 0.25f, 0.95f, 0, 0.7f, -0.25f, 0.95f, -0.65f, 0.35f, -0.55f, -0.35f};
    private static final float[] SOLE = {0, 1.15f, 0.42f, 0.85f, 0.45f, 0.2f, 0.28f, -0.25f, 0.33f, -0.8f, 0, -1.1f, -0.33f, -0.8f, -0.28f, -0.25f, -0.45f, 0.2f, -0.42f, 0.85f};
    private static final float[] WING = {0, 0.1f, 0.35f, 0.75f, 0.95f, 0.95f, 1f, 0.45f, 0.6f, 0f, 0.8f, -0.45f, 0.5f, -0.8f, 0.15f, -0.5f, 0, -0.1f};

    private static void particles(boolean light, long now) {
        for (P p : LIST) {
            boolean solid = p.shape != Shape.GLOW && p.shape != Shape.SPARKLE && p.shape != Shape.RING;
            if (solid == light) {
                continue;
            }
            double t = (now - p.t0) / 1000.0;
            float f = (now - p.t0) / (float) p.life;
            double rad = p.r0 + p.rv * t;
            double ang = p.a0 + p.w * t;
            float x = (float) (p.x0 + p.vx * t + Math.cos(ang) * rad - cam.x);
            float z = (float) (p.z0 + p.vz * t + Math.sin(ang) * rad - cam.z);
            float y = (float) (p.y0 + p.vy * t - 0.5 * p.g * t * t - cam.y);
            float size = p.s0 + (p.s1 - p.s0) * f;
            if (size <= 0.004f || x * x + y * y + z * z > MAX_DIST_SQ) {
                continue;
            }
            int col = p.color == p.to ? p.color : CubeDraw.mix(p.color, p.to, f);
            float alpha = Math.min(1f, (1 - f) * 2.2f);
            float turn = p.yaw + (float) (p.spin * t);
            switch (p.shape) {
                case GLOW -> {
                    disc(x, y, z, size, col, alpha * 0.8f);
                    disc(x, y, z, size * 0.42f, CubeDraw.mix(col, 0xFFFFFFFF, 0.7f), alpha);
                }
                case SPARKLE -> {
                    float tw = size * (0.55f + 0.45f * (float) Math.sin(t * 9 + p.yaw * 3));
                    disc(x, y, z, tw * 0.55f, col, alpha * 0.7f);
                    spike(x, y, z, tw, tw * 0.09f, col, alpha);
                }
                case RING -> {
                    float a = 1 - f;
                    annulus(x, y, z, size, 0.05f, CubeDraw.mix(col, 0xFFFFFFFF, 0.6f), a);
                    annulus(x, y, z, size, 0.3f, col, a * 0.5f);
                }
                case HEART -> shape(HEART, x, y, z, size, col, alpha, RIGHT, UP, 0);
                case FLAKE -> {
                    for (int i = 0; i < 3; i++) {
                        flakeArm(x, y, z, size, turn + i * (float) Math.PI / 3, col, alpha);
                    }
                }
                case PETAL -> {
                    AXIS_A.set((float) Math.cos(turn), (float) Math.sin(turn * 0.7f) * 0.6f, (float) Math.sin(turn)).normalize();
                    AXIS_B.set(-(float) Math.sin(turn) * 0.7f, (float) Math.cos(turn * 0.7f) * 0.7f, (float) Math.cos(turn) * 0.7f).normalize();
                    shape(PETAL, x, y, z, size * 0.55f, col, alpha, AXIS_A, AXIS_B, 0.25f);
                }
                case STEP -> {
                    AXIS_A.set((float) Math.cos(p.yaw), 0, -(float) Math.sin(p.yaw));
                    AXIS_B.set((float) Math.sin(p.yaw), 0, (float) Math.cos(p.yaw));
                    shape(SOLE, x, y, z, size, col, alpha * 0.9f, AXIS_A, AXIS_B, 0);
                }
                case BUTTERFLY -> {
                    float flap = 0.25f + 0.95f * (float) Math.abs(Math.sin(t * 11 + p.yaw));
                    AXIS_B.set((float) Math.sin(turn), 0.35f, (float) Math.cos(turn)).normalize();
                    for (int s = -1; s <= 1; s += 2) {
                        AXIS_A.set(s * (float) (Math.cos(turn) * Math.cos(flap)), (float) Math.sin(flap), -s * (float) (Math.sin(turn) * Math.cos(flap)));
                        shape(WING, x, y, z, size, col, alpha, AXIS_A, AXIS_B, 0.6f);
                    }
                }
                default -> {
                }
            }
        }
    }

    private static final org.joml.Vector3f AXIS_A = new org.joml.Vector3f();
    private static final org.joml.Vector3f AXIS_B = new org.joml.Vector3f();

    /** Soft round light facing the camera. */
    private static void disc(float x, float y, float z, float r, int col, float alpha) {
        int on = col & 0xFFFFFF | (int) (255 * alpha) << 24;
        int off = col & 0xFFFFFF;
        r *= 0.75f;
        float pc = 1, ps = 0;
        for (int i = 1; i <= 8; i++) {
            float c = (float) Math.cos(i * Math.PI / 4), s = (float) Math.sin(i * Math.PI / 4);
            put(x, y, z, on);
            if (!lightLayer) {
                put(x, y, z, on); // this layer takes four corners
            }
            put(x + (RIGHT.x * pc + UP.x * ps) * r, y + (RIGHT.y * pc + UP.y * ps) * r, z + (RIGHT.z * pc + UP.z * ps) * r, off);
            put(x + (RIGHT.x * c + UP.x * s) * r, y + (RIGHT.y * c + UP.y * s) * r, z + (RIGHT.z * c + UP.z * s) * r, off);
            pc = c;
            ps = s;
        }
    }

    /** Four thin rays facing the camera. */
    private static void spike(float x, float y, float z, float r, float w, int col, float alpha) {
        int on = 0xFFFFFF | (int) (255 * alpha) << 24;
        int off = col & 0xFFFFFF;
        for (int i = 0; i < 4; i++) {
            float c = (float) Math.cos(i * Math.PI / 2), s = (float) Math.sin(i * Math.PI / 2);
            float tx = (RIGHT.x * c + UP.x * s) * r, ty = (RIGHT.y * c + UP.y * s) * r, tz = (RIGHT.z * c + UP.z * s) * r;
            float nx = (RIGHT.x * -s + UP.x * c) * w, ny = (RIGHT.y * -s + UP.y * c) * w, nz = (RIGHT.z * -s + UP.z * c) * w;
            put(x - nx, y - ny, z - nz, on);
            put(x + tx, y + ty, z + tz, off);
            if (!lightLayer) {
                put(x + tx, y + ty, z + tz, off);
            }
            put(x + nx, y + ny, z + nz, on);
        }
    }

    /** Flat outline {a, b, ...} spanned by two axes, lighter in the middle by "core". */
    private static void shape(float[] ab, float x, float y, float z, float r, int col, float alpha, org.joml.Vector3f a, org.joml.Vector3f b, float core) {
        int al = (int) (255 * alpha) << 24;
        int rim = col & 0xFFFFFF | al;
        int mid = CubeDraw.mix(col, 0xFFFFFFFF, core) & 0xFFFFFF | al;
        for (int i = 0; i < ab.length; i += 2) {
            int j = (i + 2) % ab.length;
            float u0 = ab[i] * r, v0 = ab[i + 1] * r, u1 = ab[j] * r, v1 = ab[j + 1] * r;
            put(x, y, z, mid);
            put(x, y, z, mid);
            put(x + a.x * u0 + b.x * v0, y + a.y * u0 + b.y * v0, z + a.z * u0 + b.z * v0, rim);
            put(x + a.x * u1 + b.x * v1, y + a.y * u1 + b.y * v1, z + a.z * u1 + b.z * v1, rim);
        }
    }

    private static void flakeArm(float x, float y, float z, float r, float ang, int col, float alpha) {
        int c = col & 0xFFFFFF | (int) (255 * alpha) << 24;
        bar(x, y, z, 0, 0, ang, -r * 0.5f, r * 0.5f, r * 0.045f, c);
        for (int s = -1; s <= 1; s += 2) {
            for (int k = -1; k <= 1; k += 2) {
                float u = (float) Math.cos(ang) * r * 0.27f * s, v = (float) Math.sin(ang) * r * 0.27f * s;
                bar(x, y, z, u, v, ang + (s < 0 ? (float) Math.PI : 0) + k * 0.9f, 0, r * 0.18f, r * 0.035f, c);
            }
        }
    }

    /** Thin bar in the camera plane from (u, v), at an angle, between two distances. */
    private static void bar(float x, float y, float z, float u, float v, float ang, float from, float to, float w, int c) {
        float cs = (float) Math.cos(ang), sn = (float) Math.sin(ang);
        float[] us = {u + cs * from - sn * w, u + cs * to - sn * w, u + cs * to + sn * w, u + cs * from + sn * w};
        float[] vs = {v + sn * from + cs * w, v + sn * to + cs * w, v + sn * to - cs * w, v + sn * from - cs * w};
        for (int i = 0; i < 4; i++) {
            put(x + RIGHT.x * us[i] + UP.x * vs[i], y + RIGHT.y * us[i] + UP.y * vs[i], z + RIGHT.z * us[i] + UP.z * vs[i], c);
        }
    }
}
