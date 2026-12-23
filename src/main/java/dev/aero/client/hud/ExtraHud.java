package dev.aero.client.hud;

import dev.aero.client.AeroClient;
import dev.aero.client.Extras;
import dev.aero.client.FightRecap;
import dev.aero.client.config.ClientConfig;
import dev.aero.client.ui.FillBatch;
import dev.aero.client.ui.UiDraw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** The HUD modules added after OverlayHud: each one is a Widget with a movable position (HUD editor). */
public final class ExtraHud {
    private static final int TEXT = 0xFFF4F1FA;
    private static final int MUTED = 0xFFB8B0C8;
    private static final int CARD = 0x9912101A;

    static final int LYRICS_W = 240;
    static final int RECAP_W = 156;

    private ExtraHud() {}

    /** defX / defY: used until the element is dragged; from the screen's middle (x) and top (y >= 0) or bottom (y < 0). */
    public enum Widget {
        TARGET("Target HUD", 24, -110, c -> c.targetHud, (c, v) -> c.targetHud = v),
        COOLDOWN("Cooldown HUD", 98, -52, c -> c.cooldownHud, (c, v) -> c.cooldownHud = v),
        REACH("Reach Display", 24, -75, c -> c.reachHud, (c, v) -> c.reachHud = v),
        STREAK("Killstreak", 24, -58, c -> c.killstreakHud, (c, v) -> c.killstreakHud = v),
        DIRECTION("Direction HUD", -80, 6, c -> c.directionHud, (c, v) -> c.directionHud = v),
        ITEMS("Item Counter", -150, -22, c -> c.itemCounter, (c, v) -> c.itemCounter = v),
        FRAMES("Frame Monitor", -200, 30, c -> c.frameMonitor, (c, v) -> c.frameMonitor = v),
        RECAP("Fight Recap", -RECAP_W / 2, 40, c -> c.fightRecap, (c, v) -> c.fightRecap = v),
        LYRICS("Lyrics", -LYRICS_W / 2, -92, c -> c.lyrics, (c, v) -> c.lyrics = v);

        public final String label;
        private final int defX;
        private final int defY;
        private final Function<ClientConfig, Boolean> on;
        private final BiConsumer<ClientConfig, Boolean> set;

        Widget(String label, int defX, int defY, Function<ClientConfig, Boolean> on, BiConsumer<ClientConfig, Boolean> set) {
            this.label = label;
            this.defX = defX;
            this.defY = defY;
            this.on = on;
            this.set = set;
        }

        public boolean on(ClientConfig c) {
            return on.apply(c);
        }

        public void set(ClientConfig c, boolean v) {
            set.accept(c, v);
        }

        public int x(ClientConfig c, int sw) {
            int[] p = c.hudPos.get(name());
            return p != null && p.length == 2 ? p[0] : Math.max(2, sw / 2 + defX);
        }

        public int y(ClientConfig c, int sh) {
            int[] p = c.hudPos.get(name());
            return p != null && p.length == 2 ? p[1] : defY >= 0 ? defY : sh + defY;
        }
    }

    static void render(DrawContext g, MinecraftClient mc, ClientConfig c, int sw, int sh) {
        frame(c);
        if (c.lowHealth) {
            lowHealth(g, mc, c, sw, sh);
        }
        for (Widget w : Widget.values()) {
            if (!w.on(c)) {
                continue;
            }
            int x = w.x(c, sw);
            int y = w.y(c, sh);
            switch (w) {
                case TARGET -> target(g, mc, c, x, y);
                case COOLDOWN -> cooldowns(g, mc, x, y);
                case REACH -> {
                    if (Extras.lastReach > 0 && System.currentTimeMillis() - Extras.lastReachAt < 5000) {
                        OverlayHud.hudLine(g, mc, c, x, y, String.format(Locale.ROOT, "%.2f blocks", Extras.lastReach));
                    }
                }
                case STREAK -> {
                    if (Extras.streak > 0) {
                        OverlayHud.hudLine(g, mc, c, x, y, Extras.streak + (Extras.streak == 1 ? " kill" : " kills"));
                    }
                }
                case DIRECTION -> direction(g, mc, x, y);
                case ITEMS -> items(g, mc, x, y);
                case FRAMES -> frames(g, mc, x, y);
                case LYRICS -> lyrics(g, mc, c, x, y);
                case RECAP -> recap(g, mc, x, y);
            }
        }
        if (c.afkScreen && mc.currentScreen == null) {
            long idle = Extras.idleMs();
            if (idle >= c.afkMinutes * 60_000L) {
                g.fill(0, 0, sw, sh, 0xA0000000);
                long s = idle / 1000;
                g.drawCenteredTextWithShadow(mc.textRenderer, "AFK", sw / 2, sh / 2 - 12, UiDraw.accent());
                g.drawCenteredTextWithShadow(mc.textRenderer, s / 60 + ":" + String.format("%02d", s % 60), sw / 2, sh / 2 + 2, TEXT);
            }
        }
    }

    private static void target(DrawContext g, MinecraftClient mc, ClientConfig c, int x, int y) {
        LivingEntity e = Extras.target();
        if (e == null || mc.player == null) {
            return;
        }
        boolean player = e instanceof AbstractClientPlayerEntity;
        String name = e.getName().getString();
        int left = player ? 32 : 8;
        int w = Math.max(120, left + mc.textRenderer.getWidth(name) + 8);
        UiDraw.roundRect(g, x, y, w, 32, 6, 0xC012101A);
        if (e instanceof AbstractClientPlayerEntity p) {
            PlayerSkinDrawer.draw(g, p.getSkin(), x + 5, y + 5, 22);
        }
        // never the target's health: that is an unfair advantage and counts as a cheat
        g.drawText(mc.textRenderer, name, x + left, y + 7, TEXT, true);
        g.drawText(mc.textRenderer, String.format(Locale.ROOT, "%.1f blocks away", mc.player.distanceTo(e)), x + left, y + 18, MUTED, true);
    }

    private static void recap(DrawContext g, MinecraftClient mc, int x, int y) {
        FightRecap.Result r = FightRecap.card(mc);
        if (r == null) {
            return;
        }
        UiDraw.fade = FightRecap.alpha();
        try {
            int color = r.result().equals("Won") ? 0xFF55D66B : r.result().equals("Lost") ? 0xFFFF5555 : UiDraw.accent();
            UiDraw.roundRect(g, x, y, RECAP_W, 96, 6, 0xD012101A);
            UiDraw.roundRect(g, x + 6, y + 27, RECAP_W - 12, 1, 0, 0x30FFFFFF);
            int left = 8;
            if (r.skin() != null) {
                PlayerSkinDrawer.draw(g, r.skin(), x + 6, y + 5, 18, UiDraw.fa(0xFFFFFFFF));
                left = 30;
            }
            g.drawText(mc.textRenderer, r.result(), x + left, y + 5, UiDraw.fa(color), true);
            g.drawText(mc.textRenderer, mc.textRenderer.trimToWidth("vs " + r.foe(), RECAP_W - left - 6), x + left, y + 15, UiDraw.fa(TEXT), true);
            String time = r.seconds() / 60 + ":" + String.format("%02d", r.seconds() % 60);
            g.drawText(mc.textRenderer, time, x + RECAP_W - 8 - mc.textRenderer.getWidth(time), y + 5, UiDraw.fa(MUTED), true);
            String[][] rows = {{"Hits you / them", r.hits() + " / " + r.taken()}, {"Longest combo", String.valueOf(r.combo())},
                    {"Average reach", r.reach() == 0 ? "-" : String.format(Locale.ROOT, "%.2f", r.reach())},
                    {"Totems you / them", r.ownPops() + " / " + r.foePops()}};
            for (int i = 0; i < rows.length; i++) {
                int ry = y + 34 + i * 15;
                g.drawText(mc.textRenderer, rows[i][0], x + 8, ry, UiDraw.fa(MUTED), true);
                g.drawText(mc.textRenderer, rows[i][1], x + RECAP_W - 8 - mc.textRenderer.getWidth(rows[i][1]), ry, UiDraw.fa(TEXT), true);
            }
        } finally {
            UiDraw.fade = 1f;
        }
    }

    private static void lyrics(DrawContext g, MinecraftClient mc, ClientConfig c, int x, int y) {
        MediaSession.Track t = MediaSession.track();
        if (t == null) {
            return;
        }
        List<Lyrics.Line> all = Lyrics.of(t);
        int i = Lyrics.indexAt(all, t.now() - c.lyricsOffset);
        if (i >= 0) {
            y = lyric(g, mc, all.get(i).text(), x, y, TEXT);
        }
        if (c.lyricsNext && i + 1 < all.size()) {
            lyric(g, mc, all.get(i + 1).text(), x, y + 2, 0xA0B8B0C8);
        }
    }

    private static int lyric(DrawContext g, MinecraftClient mc, String text, int x, int y, int color) {
        for (var line : mc.textRenderer.wrapLines(net.minecraft.text.Text.literal(text), LYRICS_W)) {
            g.drawText(mc.textRenderer, line, x + (LYRICS_W - mc.textRenderer.getWidth(line)) / 2, y, color, true);
            y += 10;
        }
        return y;
    }

    private static void cooldowns(DrawContext g, MinecraftClient mc, int x, int y) {
        var cd = mc.player.getItemCooldownManager();
        List<Object> seen = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ItemStack st = i == 9 ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(i);
            if (st.isEmpty()) {
                continue;
            }
            float p = cd.getCooldownProgress(st, 0f);
            if (p <= 0f || seen.contains(cd.getGroup(st))) {
                continue;
            }
            seen.add(cd.getGroup(st));
            // progress falls by 1/duration per tick, which gives the ticks left without touching private fields
            float perTick = p - cd.getCooldownProgress(st, 1f);
            UiDraw.roundRect(g, x, y, 22, 28, 5, CARD);
            g.drawItem(st, x + 3, y + 2);
            String s = perTick <= 0f ? "" : String.format(Locale.ROOT, "%.1f", p / perTick / 20f);
            g.drawText(mc.textRenderer, s, x + 11 - mc.textRenderer.getWidth(s) / 2, y + 19, TEXT, true);
            x += 25;
        }
    }

    private static void lowHealth(DrawContext g, MinecraftClient mc, ClientConfig c, int sw, int sh) {
        float hp = mc.player.getHealth();
        if (hp <= 0f || hp > c.lowHealthAt * 2f || mc.player.isCreative() || mc.player.isSpectator()) {
            return;
        }
        float a = 0.55f;
        if (c.lowHealthPulse) {
            a = 0.35f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 180.0);
        }
        int on = UiDraw.withAlpha(c.lowHealthColor, Math.round(255 * a));
        int off = UiDraw.withAlpha(c.lowHealthColor, 0);
        int d = sh / 5;
        g.fillGradient(0, 0, sw, d, on, off);
        g.fillGradient(0, sh - d, sw, sh, off, on);
    }

    private static final String[] DIRS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    /** Compass strip, 160 wide, showing 180 degrees around the view direction. */
    private static void direction(DrawContext g, MinecraftClient mc, int x, int y) {
        float yaw = net.minecraft.util.math.MathHelper.wrapDegrees(mc.gameRenderer.getCamera().getYaw());
        UiDraw.roundRect(g, x, y, 160, 16, 5, CARD);
        for (int i = 0; i < 24; i++) {
            float off = net.minecraft.util.math.MathHelper.wrapDegrees(i * 15 - yaw);
            if (Math.abs(off) > 82) {
                continue;
            }
            int px = x + 80 + Math.round(off * 160 / 180f);
            if (i % 3 == 0) {
                String s = DIRS[i / 3];
                g.drawText(mc.textRenderer, s, px - mc.textRenderer.getWidth(s) / 2, y + 4, i % 6 == 0 ? TEXT : MUTED, true);
            } else {
                g.fill(px, y + 6, px + 1, y + 10, 0x60FFFFFF);
            }
        }
        g.fill(x + 80, y + 14, x + 81, y + 18, UiDraw.accent());
    }

    /** How many of the held item (or block) are left in the whole inventory. */
    private static void items(DrawContext g, MinecraftClient mc, int x, int y) {
        ItemStack held = mc.player.getMainHandStack();
        if (held.isEmpty() || held.getMaxCount() == 1) {
            return;
        }
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.getStack(i).isOf(held.getItem())) {
                n += inv.getStack(i).getCount();
            }
        }
        String s = String.valueOf(n);
        UiDraw.roundRect(g, x, y, 26 + mc.textRenderer.getWidth(s), 18, 5, CARD);
        g.drawItem(held.copyWithCount(1), x + 1, y + 1);
        g.drawText(mc.textRenderer, s, x + 20, y + 5, TEXT, true);
    }

    private static final float[] MS = new float[600];
    private static int msAt;
    private static long lastFrame;
    private static String frameText = "";
    private static long frameTextAt;

    private static void frame(ClientConfig c) {
        if (!c.frameMonitor) {
            lastFrame = 0;
            return;
        }
        long now = System.nanoTime();
        if (lastFrame != 0) {
            MS[msAt] = (now - lastFrame) / 1_000_000f;
            msAt = (msAt + 1) % MS.length;
        }
        lastFrame = now;
    }

    /** Frame times of the last 120 frames, with the average and the slowest 1% of the last 600. */
    private static void frames(DrawContext g, MinecraftClient mc, int x, int y) {
        long now = System.currentTimeMillis();
        if (now - frameTextAt > 500) {
            frameTextAt = now;
            float[] s = MS.clone();
            java.util.Arrays.sort(s);
            float sum = 0;
            int n = 0;
            for (float f : s) {
                if (f > 0) {
                    sum += f;
                    n++;
                }
            }
            float low = s[s.length - 1 - Math.max(1, n) / 100];
            frameText = n == 0 ? "" : Math.round(1000f * n / sum) + " FPS   1% low " + Math.round(1000f / low);
        }
        UiDraw.roundRect(g, x, y, 128, 44, 5, CARD);
        g.drawText(mc.textRenderer, frameText, x + 5, y + 4, TEXT, true);
        float top = 0.1f;
        for (int i = 1; i <= 120; i++) {
            top = Math.max(top, MS[Math.floorMod(msAt - i, MS.length)]);
        }
        FillBatch b = new FillBatch(g);
        for (int i = 1; i <= 120; i++) {
            float f = MS[Math.floorMod(msAt - i, MS.length)];
            int h = Math.round(24 * f / top);
            int px = x + 124 - i;
            b.fill(px, y + 40 - h, px + 1, y + 40, f > 33 ? 0xFFFF5555 : f > 16.7f ? 0xFFFFB03A : UiDraw.accent());
        }
        b.flush();
    }
}
