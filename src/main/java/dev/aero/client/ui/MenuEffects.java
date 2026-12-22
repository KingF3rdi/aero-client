package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.config.ClientConfig;
import net.minecraft.client.gui.DrawContext;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Moving effects behind the menu's glass, each with its own switch on the Design page. All small particles go
 * into one FillBatch, so any mix of effects stays a handful of GUI elements.
 */
public final class MenuEffects {
    public record Effect(String name, String desc, Function<ClientConfig, Boolean> get, BiConsumer<ClientConfig, Boolean> set) {}

    public static final Effect[] EFFECTS = {
            new Effect("Rain", "Streaks and clouds in your accent", c -> c.menuRain, (c, v) -> c.menuRain = v),
            new Effect("Snow", "Slow flakes drifting down", c -> c.menuSnow, (c, v) -> c.menuSnow = v),
            new Effect("Stars", "Twinkling, with shooting stars", c -> c.menuStars, (c, v) -> c.menuStars = v),
            new Effect("Northern lights", "Soft glowing bands across the sky", c -> c.menuAurora, (c, v) -> c.menuAurora = v),
            new Effect("Embers", "Orange sparks rising from below", c -> c.menuEmbers, (c, v) -> c.menuEmbers = v),
            new Effect("Petals", "Pink cherry petals in the wind", c -> c.menuPetals, (c, v) -> c.menuPetals = v),
            new Effect("Fireflies", "Soft lights that wander and fade", c -> c.menuFireflies, (c, v) -> c.menuFireflies = v),
            new Effect("Bubbles", "Rise and sway like underwater", c -> c.menuBubbles, (c, v) -> c.menuBubbles = v),
            new Effect("Code", "Falling symbols in your accent", c -> c.menuCode, (c, v) -> c.menuCode = v),
    };

    /** Particles are placed in half menu units, close to one screen pixel on a 1080p window. */
    private static final int SUB = 2;
    private static final float TAU = (float) (Math.PI * 2);

    private MenuEffects() {}

    /** Title screen: the same effects over the whole screen, sized like in the menu at any GUI scale. */
    public static void drawTitle(DrawContext c, int w, int h) {
        if (AeroClient.CONFIG == null || !AeroClient.CONFIG.menuEffectsTitle || h <= 0) {
            return;
        }
        float f = h / 450f;
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(f, f);
        draw(c, -1, -1, Math.round(w / f) + 2, 452); // one unit over the edge: draw() leaves the window's rim free
        c.getMatrices().popMatrix();
    }

    static void draw(DrawContext c, int x, int y, int w, int h) {
        ClientConfig cfg = AeroClient.CONFIG;
        if (!cfg.menuEffects) {
            return;
        }
        float t = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f;
        int accent = UiDraw.accent() & 0xFFFFFF;
        int tint = mix(0xFFFFFF, accent, 0.35f);
        int sw = w * SUB;
        int sh = h * SUB;
        c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(1f / SUB, 1f / SUB);
        try {
            if (cfg.menuAurora) {
                aurora(c, sw, sh, t, accent);
            }
            if (cfg.menuRain) {
                clouds(c, sw, sh, t, tint);
            }
            FillBatch b = new FillBatch(c);
            if (cfg.menuStars) {
                stars(b, sw, sh, t, tint);
            }
            if (cfg.menuCode) {
                code(b, sw, sh, t, accent);
            }
            if (cfg.menuRain) {
                rain(b, sw, sh, t, tint);
            }
            if (cfg.menuSnow) {
                snow(b, sw, sh, t);
            }
            if (cfg.menuPetals) {
                petals(b, sw, sh, t);
            }
            if (cfg.menuEmbers) {
                embers(b, sw, sh, t);
            }
            if (cfg.menuBubbles) {
                bubbles(b, sw, sh, t, tint);
            }
            if (cfg.menuFireflies) {
                fireflies(c, b, sw, sh, t);
            }
            b.flush();
        } finally {
            c.getMatrices().popMatrix();
            c.disableScissor();
        }
    }

    private static void clouds(DrawContext c, int w, int h, float t, int tint) {
        for (int i = 0; i < 7; i++) {
            float drift = (rnd(i, 1) + t * (0.004f + 0.004f * rnd(i, 2))) % 1f;
            float bw = SUB * (160 + 160 * rnd(i, 3));
            glow(c, drift * (w + bw) - bw, h * 0.55f * rnd(i, 4), bw, h * (0.4f + 0.3f * rnd(i, 5)), UiDraw.withAlpha(tint, 0x16));
        }
    }

    private static void rain(FillBatch b, int w, int h, float t, int tint) {
        for (int i = 0; i < 110; i++) {
            int len = 14 + Math.round(18 * rnd(i, 6));
            float fall = rnd(i, 7) + t * (0.45f + 0.5f * rnd(i, 8));
            int cycle = (int) fall;
            int sy = Math.round((fall - cycle) * (h + len)) - len;
            int sx = Math.round(rnd(i + 31 * cycle, 9) * (w + 20)) - 20 + sy / 9;
            int alpha = 0x20 + Math.round(0x58 * rnd(i, 10));
            for (int k = 0; k < 4; k++) { // fades in towards the drop's head
                b.fill(sx + k, sy + len * k / 4, sx + k + 1, sy + len * (k + 1) / 4, UiDraw.withAlpha(tint, alpha * (k + 1) / 4));
            }
        }
        for (int i = 0; i < 46; i++) { // splashes
            float life = rnd(i, 11) + t * (0.35f + 0.4f * rnd(i, 12));
            int cycle = (int) life;
            int px = Math.round(rnd(i + 17 * cycle, 13) * w);
            int py = Math.round(rnd(i + 17 * cycle, 14) * h);
            b.fill(px, py, px + 2, py + 2, UiDraw.withAlpha(tint, Math.round(0x90 * (1f - (life - cycle)))));
        }
    }

    private static void snow(FillBatch b, int w, int h, float t) {
        for (int i = 0; i < 130; i++) {
            float near = rnd(i, 20); // near flakes are bigger, brighter and faster
            float fall = rnd(i, 21) + t * (0.03f + 0.06f * near);
            int cycle = (int) fall;
            int s = 2 + Math.round(3 * near * near);
            int py = Math.round((fall - cycle) * (h + s)) - s;
            int px = Math.round(rnd(i + 31 * cycle, 22) * w + 14 * sin(t * (0.3f + 0.5f * rnd(i, 23)) + i));
            dot(b, px, py, s, UiDraw.withAlpha(0xF2F7FF, 0x38 + Math.round(0x78 * near)));
        }
    }

    private static void stars(FillBatch b, int w, int h, float t, int tint) {
        for (int i = 0; i < 150; i++) {
            float tw = 0.55f + 0.45f * sin(t * (0.6f + 1.4f * rnd(i, 30)) + i);
            int px = Math.round(rnd(i, 31) * w);
            int py = Math.round(rnd(i, 32) * h);
            int col = UiDraw.withAlpha(rnd(i, 33) < 0.3f ? tint : 0xFFFFFF, Math.round((0x50 + 0x90 * rnd(i, 34)) * tw));
            if (i % 12 == 0) { // a few big ones with rays
                b.fill(px - 4, py, px + 6, py + 2, col);
                b.fill(px, py - 4, px + 2, py, col);
                b.fill(px, py + 2, px + 2, py + 6, col);
            } else {
                int s = i % 3 == 0 ? 3 : 2;
                b.fill(px, py, px + s, py + s, col);
            }
        }
        for (int i = 0; i < 2; i++) { // shooting stars: a short flight, then a long break
            float life = rnd(i, 35) + t * (0.11f + 0.04f * i);
            int cycle = (int) life;
            float p = (life - cycle) / 0.12f;
            if (p < 1f) {
                float hx = w * (0.1f + 0.7f * rnd(i + 17 * cycle, 36)) + 320 * p;
                float hy = h * 0.5f * rnd(i + 17 * cycle, 37) + 130 * p;
                for (int k = 0; k < 40; k++) {
                    int px = Math.round(hx - k * 2);
                    int py = Math.round(hy - k * 2 * 130f / 320f);
                    b.fill(px, py, px + 2, py + 2, UiDraw.withAlpha(0xFFFFFF, Math.round(0xD0 * sin(p * TAU / 2) * (1f - k / 40f))));
                }
            }
        }
    }

    private static void aurora(DrawContext c, int w, int h, float t, int accent) {
        int second = UiDraw.accent2() & 0xFFFFFF;
        if (second == accent) { // solid accent: runs into the green of real northern lights
            second = mix(accent, 0x2BE8A5, 0.75f);
        }
        int n = 16;
        for (int band = 0; band < 2; band++) {
            for (int i = 0; i < n; i++) {
                float k = i / (float) (n - 1);
                float yc = h * (0.2f + 0.22f * band + 0.09f * sin(k * 5f + t * (0.25f + 0.1f * band)) + 0.03f * sin(k * 12f - t * 0.4f));
                float len = h * (0.42f + 0.12f * sin(k * 7f + t * 0.5f + band));
                float shine = 0.55f + 0.45f * sin(k * 9f + t * 0.6f + band * 2);
                float bw = w * 3.2f / n;
                glow(c, k * w - bw / 2, yc - len / 2, bw, len, UiDraw.withAlpha(mix(accent, second, band == 0 ? k * 0.6f : 1f - k * 0.6f), Math.round(0x44 * shine)));
            }
        }
    }

    private static void embers(FillBatch b, int w, int h, float t) {
        for (int i = 0; i < 90; i++) {
            float rise = rnd(i, 40) + t * (0.06f + 0.12f * rnd(i, 41));
            int cycle = (int) rise;
            float p = rise - cycle;
            float reach = 0.5f + 0.5f * rnd(i + 31 * cycle, 42); // some burn out half way up
            int px = Math.round(rnd(i + 31 * cycle, 43) * w + 26 * sin(t * (0.5f + rnd(i, 44)) + i));
            int s = p > 0.6f ? 3 : 3 + i % 3;
            float flicker = 0.75f + 0.25f * sin(t * 9f + i * 3);
            int col = mix(0xFFD27A, 0xFF4A1C, Math.min(1f, p * 1.3f));
            dot(b, px, Math.round(h - p * reach * h), s, UiDraw.withAlpha(col, Math.round(0xF0 * (1f - p * p) * flicker)));
        }
    }

    private static void petals(FillBatch b, int w, int h, float t) {
        for (int i = 0; i < 60; i++) {
            float fall = rnd(i, 50) + t * (0.035f + 0.045f * rnd(i, 51));
            int cycle = (int) fall;
            float p = fall - cycle;
            int py = Math.round(p * (h + 12)) - 12;
            int px = Math.round(rnd(i + 31 * cycle, 52) * (w + 160) - 160 + p * 160 + 20 * sin(t * (0.6f + 0.6f * rnd(i, 53)) + i));
            int a = 0x60 + Math.round(0x60 * rnd(i, 54));
            int light = UiDraw.withAlpha(0xFFC9DE, a);
            int dark = UiDraw.withAlpha(0xF58DB6, a);
            switch ((int) (t * (1f + rnd(i, 55)) + i) & 3) { // tumbling: flat, tilted, on edge, tilted back
                case 0 -> {
                    b.fill(px, py + 2, px + 11, py + 6, light);
                    b.fill(px + 3, py + 6, px + 9, py + 8, dark);
                }
                case 1 -> {
                    b.fill(px, py, px + 6, py + 5, light);
                    b.fill(px + 3, py + 5, px + 9, py + 8, dark);
                }
                case 2 -> b.fill(px + 3, py, px + 6, py + 9, dark);
                default -> {
                    b.fill(px + 3, py, px + 9, py + 5, light);
                    b.fill(px, py + 5, px + 6, py + 8, dark);
                }
            }
        }
    }

    private static void fireflies(DrawContext c, FillBatch b, int w, int h, float t) {
        for (int i = 0; i < 26; i++) {
            float px = w * (rnd(i, 60) + 0.07f * sin(t * (0.10f + 0.15f * rnd(i, 61)) + i) + 0.02f * sin(t * 0.7f + i * 2));
            float py = h * (rnd(i, 62) + 0.09f * sin(t * (0.12f + 0.15f * rnd(i, 63)) + i * 3));
            float on = Math.max(0f, sin(t * (0.5f + 0.6f * rnd(i, 64)) + i * 5));
            glow(c, px - 22, py - 22, 44, 44, UiDraw.withAlpha(0xD8F06A, Math.round(0x58 * on)));
            dot(b, Math.round(px) - 1, Math.round(py) - 1, 3, UiDraw.withAlpha(0xF6FFB8, Math.round(0xE0 * on)));
        }
    }

    private static void bubbles(FillBatch b, int w, int h, float t, int tint) {
        for (int i = 0; i < 48; i++) {
            float rise = rnd(i, 70) + t * (0.04f + 0.06f * rnd(i, 71));
            int cycle = (int) rise;
            int s = 7 + Math.round(15 * rnd(i, 72) * rnd(i, 73));
            int px = Math.round(rnd(i + 31 * cycle, 74) * w + 12 * sin(t * (0.6f + 0.6f * rnd(i, 75)) + i));
            int py = Math.round(h - (rise - cycle) * (h + s));
            int rim = UiDraw.withAlpha(tint, 0x68);
            int e = Math.max(2, s / 4);
            b.fill(px + e, py, px + s - e, py + 1, rim);
            b.fill(px + e, py + s - 1, px + s - e, py + s, rim);
            b.fill(px, py + e, px + 1, py + s - e, rim);
            b.fill(px + s - 1, py + e, px + s, py + s - e, rim);
            for (int k = 1; k < e; k++) { // corners
                b.fill(px + k, py + e - k, px + k + 1, py + e - k + 1, rim);
                b.fill(px + s - 1 - k, py + e - k, px + s - k, py + e - k + 1, rim);
                b.fill(px + k, py + s - 1 - e + k, px + k + 1, py + s - e + k, rim);
                b.fill(px + s - 1 - k, py + s - 1 - e + k, px + s - k, py + s - e + k, rim);
            }
            b.fill(px + e, py + e, px + e + 2, py + e + 2, UiDraw.withAlpha(0xFFFFFF, 0x90));
        }
    }

    private static void code(FillBatch b, int w, int h, float t, int accent) {
        int cell = 14;
        int rows = h / cell + 1;
        int cols = w / 26;
        for (int i = 0; i < cols; i++) {
            int len = 7 + Math.round(9 * rnd(i, 80));
            float fall = rnd(i, 81) + t * (0.07f + 0.12f * rnd(i, 82));
            int cycle = (int) fall;
            int head = (int) ((fall - cycle) * (rows + len));
            int px = i * 26 + 6;
            for (int k = 0; k < len; k++) {
                int row = head - k;
                if (row < 0 || row >= rows) {
                    continue;
                }
                // a 3x5 dot pattern per cell; now and then a symbol changes
                int bits = (int) (rnd(i * 131 + row + 977 * (int) (t * 0.8f + rnd(i * 7 + row, 83)), 84) * 0x7FFF) | 0x0410;
                int col = k == 0 ? UiDraw.withAlpha(mix(accent, 0xFFFFFF, 0.7f), 0xA0) : UiDraw.withAlpha(accent, 0x70 * (len - k) / len);
                for (int bit = 0; bit < 15; bit++) {
                    if ((bits >> bit & 1) != 0) {
                        int gx = px + bit % 3 * 2;
                        int gy = row * cell + bit / 3 * 2;
                        b.fill(gx, gy, gx + 2, gy + 2, col);
                    }
                }
            }
        }
    }

    /** Small round-ish dot: a square with its corners cut from 3 units up. */
    private static void dot(FillBatch b, int x, int y, int s, int color) {
        if (s < 3) {
            b.fill(x, y, x + s, y + s, color);
            return;
        }
        b.fill(x + 1, y, x + s - 1, y + 1, color);
        b.fill(x, y + 1, x + s, y + s - 1, color);
        b.fill(x + 1, y + s - 1, x + s - 1, y + s, color);
    }

    /** Soft round light stretched over a rectangle. */
    private static void glow(DrawContext c, float x, float y, float w, float h, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(w / 64f, h / 64f);
        LineIcons.draw(c, "cloud", 0, 0, 64, color);
        c.getMatrices().popMatrix();
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    /** Stable pseudo-random 0..1 for a particle and a property. */
    private static float rnd(int i, int salt) {
        int n = i * 374761393 + salt * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0xFFFF) / 65536f;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
