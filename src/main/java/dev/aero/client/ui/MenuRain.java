package dev.aero.client.ui;

import net.minecraft.client.gui.DrawContext;

/**
 * Rain behind the menu's glass: slow clouds, slanted streaks and small splashes. Streaks and splashes go into
 * one FillBatch, so the whole effect is a handful of GUI elements no matter how much it rains.
 */
final class MenuRain {
    private static final int STREAKS = 110;
    private static final int SPLASHES = 46;
    /** Drawn at half menu units, close to one screen pixel on a 1080p window. */
    private static final int SUB = 2;

    private MenuRain() {}

    static void draw(DrawContext c, int x, int y, int w, int h) {
        float t = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f;
        int tint = mix(0xFFFFFF, UiDraw.accent() & 0xFFFFFF, 0.35f);
        c.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        try {
            for (int i = 0; i < 7; i++) {
                float drift = (rnd(i, 1) + t * (0.004f + 0.004f * rnd(i, 2))) % 1f;
                int bw = 160 + Math.round(160 * rnd(i, 3));
                int bx = x + Math.round(drift * (w + bw)) - bw;
                int by = y + Math.round(h * 0.55f * rnd(i, 4));
                int bh = Math.round(h * (0.4f + 0.3f * rnd(i, 5)));
                c.getMatrices().pushMatrix();
                c.getMatrices().translate(bx, by);
                c.getMatrices().scale(bw / 64f, bh / 64f);
                LineIcons.draw(c, "cloud", 0, 0, 64, UiDraw.withAlpha(tint, 0x16));
                c.getMatrices().popMatrix();
            }
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x, y);
            c.getMatrices().scale(1f / SUB, 1f / SUB);
            try {
                FillBatch b = new FillBatch(c);
                int sw = w * SUB;
                int sh = h * SUB;
                for (int i = 0; i < STREAKS; i++) {
                    int len = 14 + Math.round(18 * rnd(i, 6));
                    float fall = rnd(i, 7) + t * (0.45f + 0.5f * rnd(i, 8));
                    int cycle = (int) fall;
                    int sy = Math.round((fall - cycle) * (sh + len)) - len;
                    int sx = Math.round(rnd(i + 31 * cycle, 9) * (sw + 20)) - 20 + sy / 9;
                    int alpha = 0x20 + Math.round(0x58 * rnd(i, 10));
                    for (int k = 0; k < 4; k++) { // fades in towards the drop's head
                        b.fill(sx + k, sy + len * k / 4, sx + k + 1, sy + len * (k + 1) / 4, UiDraw.withAlpha(tint, alpha * (k + 1) / 4));
                    }
                }
                for (int i = 0; i < SPLASHES; i++) {
                    float life = rnd(i, 11) + t * (0.35f + 0.4f * rnd(i, 12));
                    int cycle = (int) life;
                    int alpha = Math.round(0x90 * (1f - (life - cycle)));
                    int px = Math.round(rnd(i + 17 * cycle, 13) * sw);
                    int py = Math.round(rnd(i + 17 * cycle, 14) * sh);
                    b.fill(px, py, px + 2, py + 2, UiDraw.withAlpha(tint, alpha));
                }
                b.flush();
            } finally {
                c.getMatrices().popMatrix();
            }
        } finally {
            c.disableScissor();
        }
    }

    /** Stable pseudo-random 0..1 for a drop and a property. */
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
