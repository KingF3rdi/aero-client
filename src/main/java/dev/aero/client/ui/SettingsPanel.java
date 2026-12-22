package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.ModUpdater;
import dev.aero.client.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Settings page (General, Notifications, About) and the Design page (theme, accent, background) of the menu.
 * Drawing and clicking go through the same walk over the page, so a control is hit exactly where it is drawn.
 */
final class SettingsPanel {
    private static final int TEXT = UiDraw.TEXT;
    private static final int MUTED = UiDraw.MUTED;
    private static final String[] SIZES = {"Small", "Normal", "Large"};
    private static final int ROW_H = 30;

    private final boolean design;
    private float scroll;
    private float scrollTarget;
    private int contentH;
    private boolean waitingKey;
    private boolean draggingGlass;
    private int glassX;
    private int glassW;
    /** Page rectangle, set by render. */
    private int x0;
    private int y0;
    private int w0;
    private int h0;

    // walk state: g == null means "hit test the click at (cx, cy)" instead of drawing
    private DrawContext g;
    private int mx;
    private int my;
    private int cx;
    private int cy;
    private boolean handled;

    SettingsPanel(boolean design) {
        this.design = design;
    }

    private static TextRenderer tr() {
        return MinecraftClient.getInstance().textRenderer;
    }

    /** k: how far eased values move this frame (0..1). */
    void render(DrawContext context, int mouseX, int mouseY, int x, int y, int w, int h, float k) {
        x0 = x;
        y0 = y;
        w0 = w;
        h0 = h;
        scrollTarget = Math.max(0, Math.min(scrollTarget, contentH - h));
        scroll += (scrollTarget - scroll) * k;
        g = context;
        boolean over = inside(mouseX, mouseY, x, y, w, h);
        mx = over ? mouseX : -1;
        my = over ? mouseY : -1;
        context.enableScissor(x, y, x + w, y + h);
        try {
            walk();
        } finally {
            context.disableScissor();
            g = null;
        }
        UiDraw.scrollbar(context, x + w - 4, y, h, Math.round(scroll), contentH, h);
    }

    private void walk() {
        ClientConfig c = AeroClient.CONFIG;
        if (c == null) {
            return;
        }
        int top = y0 - Math.round(scroll);
        contentH = (design ? designPage(c, x0, top, w0 - 10) : settingsPage(c, x0, top, w0 - 10)) - top + 6;
    }

    // ---- pages -------------------------------------------------------------------------------------------

    private int settingsPage(ClientConfig c, int x, int top, int w) {
        int gap = 12;
        int col = (w - gap) / 2;
        int y = header(x, top, col, "General");
        y = row(x, y, col, "Menu key", "Opens this menu, next to Right Shift", 76, (rx, ry) -> {
            KeyBinding key = AeroClient.menuKey();
            String label = waitingKey ? "Press a key" : key == null ? "-" : key.getBoundKeyLocalizedText().getString();
            if (button(rx - 72, ry, 72, label, waitingKey)) {
                waitingKey = true;
            }
        });
        y = row(x, y, col, "Menu size", "How much of the screen it fills", 130, (rx, ry) -> {
            for (int i = 0; i < SIZES.length; i++) {
                if (button(rx - 126 + i * 43, ry, 40, SIZES[i], SIZES[i].equalsIgnoreCase(c.menuSize))) {
                    c.menuSize = SIZES[i];
                    c.save();
                }
            }
        });
        y = toggle(x, y, col, "Other players' cosmetics", "Capes, wings and hats of Aero users",
                () -> c.showOthersCosmetics, v -> c.showOthersCosmetics = v);
        y = toggle(x, y, col, "Aero title screen", "Off: the vanilla title screen", () -> c.aeroTitleScreen, v -> c.aeroTitleScreen = v);
        y = toggle(x, y, col, "Vanilla game menu", "Esc menu and options look like Minecraft", () -> c.vanillaGameMenu, v -> c.vanillaGameMenu = v);
        y = header(x, y + 8, col, "Notifications");
        y = toggle(x, y, col, "Friend comes online", "A small message in the corner", () -> c.notifyFriendOnline, v -> c.notifyFriendOnline = v);
        y = toggle(x, y, col, "Play a sound", "Together with that message", () -> c.notifySound, v -> c.notifySound = v);

        int x2 = x + col + gap;
        int y2 = header(x2, top, col, "About");
        y2 = row(x2, y2, col, "Aero Client " + AeroClient.VERSION, "Updates install on exit", 124, (rx, ry) -> {
            if (button(rx - 120, ry, 120, ModUpdater.label(), ModUpdater.state() == ModUpdater.State.AVAILABLE)) {
                ModUpdater.click();
            }
        });
        y2 = header(x2, y2 + 8, col, "What's new");
        for (String line : AeroTitleScreen.changelog()) {
            String body = line.startsWith("•") ? line.substring(1).trim() : line;
            boolean first = true;
            for (var part : tr().wrapLines(Text.literal(body), col - 16)) {
                if (g != null) {
                    if (first) {
                        UiDraw.roundRect(g, x2 + 4, y2 + 3, 3, 3, 1, UiDraw.accent());
                    }
                    g.drawText(tr(), part, x2 + 13, y2, UiDraw.SOFT, false);
                }
                first = false;
                y2 += 10;
            }
            y2 += 4;
        }
        return Math.max(y, y2);
    }

    private int designPage(ClientConfig c, int x, int y, int w) {
        y = header(x, y, w, "Theme");
        int gap = 8;
        int cols = 5;
        int cardW = (w - gap * (cols - 1)) / cols;
        int cardH = 56;
        for (int i = 0; i < Themes.THEMES.length; i++) {
            Themes.Theme t = Themes.THEMES[i];
            int tx = x + i % cols * (cardW + gap);
            int ty = y + i / cols * (cardH + 20);
            boolean on = t == Themes.current();
            if (g != null) {
                g.drawText(tr(), t.name(), tx + (cardW - tr().getWidth(t.name())) / 2, ty + cardH + 5, on ? TEXT : MUTED, false);
            }
            if (themeCard(tx, ty, cardW, cardH, t, on)) {
                c.uiTheme = t.name();
                c.uiAccent = t.accent();
                c.uiAccent2 = 0;
                c.save();
            }
        }
        y += (Themes.THEMES.length + cols - 1) / cols * (cardH + 20);

        y = header(x, y + 4, w, "Background effects");
        y = toggle(x, y, w, "Effects", "Off: a calm background, your choice below is kept", () -> c.menuEffects, v -> c.menuEffects = v);
        int half = (w - gap) / 2;
        for (int i = 0; i < MenuEffects.EFFECTS.length; i++) {
            MenuEffects.Effect e = MenuEffects.EFFECTS[i];
            toggle(x + i % 2 * (half + gap), y + i / 2 * ROW_H, half, e.name(), e.desc(), () -> e.get().apply(c), v -> {
                e.set().accept(c, v);
                c.menuEffects |= v; // picking one is asking to see it
            });
        }
        int n = MenuEffects.EFFECTS.length;
        toggle(x + n % 2 * (half + gap), y + n / 2 * ROW_H, half, "On the title screen", "Shows your effects there too",
                () -> c.menuEffectsTitle, v -> c.menuEffectsTitle = v);
        y += (n + 2) / 2 * ROW_H;

        y = header(x, y + 4, w, "Accent");
        y = swatches(x + 2, y + 2, Themes.SOLID, c);
        y = swatches(x + 2, y, Themes.GRADIENT, c);

        y = header(x, y + 4, w, "Buttons");
        y = row(x, y, w, "Button style", "Smooth: rounder, finer corners, switches and sliders", 130, (rx, ry) -> {
            for (int i = 0; i < 2; i++) {
                String style = i == 0 ? "Pixel" : "Smooth";
                if (button(rx - 122 + i * 62, ry, 60, style, style.equals(c.buttonStyle))) {
                    c.buttonStyle = style;
                    c.save();
                }
            }
        });

        y = header(x, y + 4, w, "Window");
        int gy = y;
        y = row(x, y, w, "Glass", "Lower shows more of the game behind the menu", 240, (rx, ry) -> {
            glassX = rx - 230;
            glassW = 190;
            if (g != null) {
                UiDraw.slider(g, glassX, ry + 6, glassW, c.menuGlass / 100f);
                String pct = Math.round(c.menuGlass) + "%";
                g.drawText(tr(), pct, rx - tr().getWidth(pct), ry + 5, MUTED, false);
            }
            if (hit(glassX - 4, gy, glassW + 8, ROW_H - 3)) {
                draggingGlass = true;
                drag(cx);
            }
        });
        return y;
    }

    // ---- page pieces (each draws when g != null, otherwise tests the click) ---------------------------

    private interface Control {
        void at(int rightX, int controlY);
    }

    private boolean hit(int x, int y, int w, int h) {
        if (g == null && !handled && inside(cx, cy, x, y, w, h)) {
            handled = true;
            return true;
        }
        return false;
    }

    private int header(int x, int y, int w, String text) {
        if (g != null) {
            sectionHeader(g, tr(), x, y, w, text);
        }
        return y + 18;
    }

    /** "■ TITLE ————" line, shared with the module list. */
    static void sectionHeader(DrawContext c, TextRenderer tr, int x, int y, int w, String text) {
        String s = text.toUpperCase(java.util.Locale.ROOT);
        c.fill(x + 2, y + 6, x + 5, y + 9, UiDraw.accent());
        c.drawText(tr, s, x + 10, y + 4, MUTED, false);
        c.fill(x + 16 + tr.getWidth(s), y + 7, x + w - 2, y + 8, 0x14FFFFFF);
    }

    /** Name and description on the left, a control on the right that needs {@code reserve} units. */
    private int row(int x, int y, int w, String title, String desc, int reserve, Control control) {
        if (g != null) {
            UiDraw.row(g, x, y, w, ROW_H - 3, inside(mx, my, x, y, w, ROW_H - 3), 0f);
            g.drawText(tr(), fit(title, w - reserve - 18), x + 9, y + 5, TEXT, false);
            g.drawText(tr(), fit(desc, w - reserve - 18), x + 9, y + 15, MUTED, false);
        }
        control.at(x + w - 8, y + 5);
        return y + ROW_H;
    }

    private int toggle(int x, int y, int w, String title, String desc, Supplier<Boolean> get, Consumer<Boolean> set) {
        return row(x, y, w, title, desc, 32, (rx, ry) -> {
            boolean on = get.get();
            if (g != null) {
                UiDraw.toggle(g, rx - 28, ry, on);
            }
            if (hit(x, y, w, ROW_H - 3)) {
                set.accept(!on);
                AeroClient.CONFIG.save();
            }
        });
    }

    private boolean button(int x, int y, int w, String text, boolean on) {
        if (g != null) {
            UiDraw.row(g, x, y, w, 17, inside(mx, my, x, y, w, 17), on ? 1f : 0f);
            String t = fit(text, w - 6);
            g.drawText(tr(), t, x + (w - tr().getWidth(t)) / 2, y + 5, TEXT, false);
        }
        return hit(x, y, w, 17);
    }

    /** Small picture of the menu in the theme's colors. */
    private boolean themeCard(int x, int y, int w, int h, Themes.Theme t, boolean on) {
        if (g != null) {
            int acc = t.accent() | 0xFF000000;
            UiDraw.roundGradient(g, x, y, w, h, 6, t.base() | 0xFF000000, t.bottom() | 0xFF000000, false);
            UiDraw.roundGradient(g, x, y, w, h, 6, 0x14FFFFFF, 0x04FFFFFF, false);
            FillBatch b = new FillBatch(g);
            int side = Math.round(w * 0.24f);
            b.fill(x + side, y + 2, x + side + 1, y + h - 2, 0x1AFFFFFF);
            b.fill(x + 6, y + 6, x + side - 5, y + 8, acc);
            b.fill(x + 5, y + 13, x + side - 4, y + 18, UiDraw.withAlpha(acc, 0x60));
            for (int i = 0; i < 4; i++) {
                b.fill(x + 6, y + 22 + i * 7, x + side - 6 - i % 2 * 3, y + 24 + i * 7, 0x33FFFFFF);
            }
            int listX = x + side + 6;
            int listW = Math.round(w * 0.28f);
            for (int i = 0; i < 4; i++) {
                int ry = y + 8 + i * 11;
                b.fill(listX, ry, listX + listW, ry + 8, 0x18FFFFFF);
                b.fill(listX + listW - 9, ry + 2, listX + listW - 2, ry + 6, i % 3 == 1 ? 0x33FFFFFF : acc);
            }
            b.fill(listX + listW + 5, y + 8, x + w - 6, y + 13, 0x22FFFFFF);
            b.fill(listX + listW + 5, y + 16, x + w - 6, y + 21, 0x18FFFFFF);
            b.flush();
            UiDraw.roundBorder(g, x, y, w, h, 6, on ? acc : inside(mx, my, x, y, w, h) ? 0x66FFFFFF : 0x26FFFFFF);
        }
        return hit(x, y, w, h);
    }

    private int swatches(int x, int y, Themes.Accent[] list, ClientConfig c) {
        int size = 16;
        int step = 23;
        for (int i = 0; i < list.length; i++) {
            Themes.Accent a = list[i];
            int sx = x + i * step;
            boolean on = (c.uiAccent & 0xFFFFFF) == a.a() && (c.uiAccent2 & 0xFFFFFF) == a.b();
            boolean hover = inside(mx, my, sx, y, size, size);
            if (g != null) {
                int bottom = (a.b() == 0 ? a.a() : a.b()) | 0xFF000000;
                UiDraw.roundGradient(g, sx, y, size, size, 5, a.a() | 0xFF000000, bottom, false);
                if (on || hover) {
                    UiDraw.roundBorder(g, sx - 2, y - 2, size + 4, size + 4, 6, on ? 0xFFFFFFFF : 0x66FFFFFF);
                }
                if (hover || on && !inside(mx, my, x, y, list.length * step, size)) {
                    g.drawText(tr(), a.name(), x + list.length * step + 6, y + 4, hover ? TEXT : MUTED, false);
                }
            }
            if (hit(sx, y, size, size)) {
                c.uiAccent = a.a();
                c.uiAccent2 = a.b();
                c.save();
            }
        }
        return y + step;
    }

    private static boolean inside(int x, int y, int rx, int ry, int rw, int rh) {
        return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
    }

    private static String fit(String s, int maxW) {
        return tr().getWidth(s) <= maxW ? s : tr().trimToWidth(s, Math.max(0, maxW - tr().getWidth("…"))) + "…";
    }

    // ---- input -------------------------------------------------------------------------------------------

    void click(int x, int y) {
        waitingKey = false;
        if (!inside(x, y, x0, y0, w0, h0)) {
            return;
        }
        cx = x;
        cy = y;
        handled = false;
        walk();
    }

    boolean drag(int x) {
        ClientConfig c = AeroClient.CONFIG;
        if (!draggingGlass || c == null || glassW <= 0) {
            return false;
        }
        c.menuGlass = Math.round(Math.max(0f, Math.min(1f, (x - glassX) / (float) glassW)) * 100f);
        return true;
    }

    void release() {
        if (draggingGlass) {
            draggingGlass = false;
            AeroClient.CONFIG.save();
        }
    }

    void scroll(double amount) {
        scrollTarget -= (float) amount * 28; // clamped when drawn
    }

    /** Takes the next key press while the menu key is being rebound. */
    boolean key(int code) {
        if (!waitingKey) {
            return false;
        }
        waitingKey = false;
        KeyBinding key = AeroClient.menuKey();
        if (key != null && code != GLFW.GLFW_KEY_ESCAPE) {
            key.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(code));
            KeyBinding.updateKeysByCode();
            MinecraftClient.getInstance().options.write();
        }
        return true;
    }
}
