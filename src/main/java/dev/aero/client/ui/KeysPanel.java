package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.Keys;
import dev.aero.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Keys page of the menu: every Aero key in one list, with a warning on keys that do two things. */
final class KeysPanel {
    private static final int ROW_H = 30;
    private static final int GAP = 12;
    private static final int BUTTON_W = 78;
    private static final int RED = 0xFFFF6B6B;
    private static final int YELLOW = 0xFFFFC94D;

    /** live: the key does something right now (its module is on). */
    record Entry(String id, String title, int key, boolean live, boolean mouse, IntConsumer set) {}

    private String waiting;
    private int scroll;
    /** Page rectangle, set by render. */
    private int x;
    private int y;
    private int w;
    private int h;

    static List<Entry> settings() {
        List<Entry> out = new ArrayList<>();
        out.add(new Entry("menu", "Menu key", AeroClient.menuKeyCode(), true, true, AeroClient::setMenuKey));
        for (Module m : AeroClient.MODULES.all) {
            for (Module.Setting st : m.settings) {
                if (st.kind == Module.Setting.Kind.KEY) {
                    String title = st.name.contains(m.name) ? st.name : m.name + ": " + st.name;
                    boolean chat = m.name.equals("Chat"); // its keys work whether or not timestamps are on
                    out.add(new Entry(m.name + "/" + st.name, title, st.intGet.get(), chat || m.enabled(), !st.keyboardOnly, st.intSet::set));
                }
            }
        }
        return out;
    }

    static List<Entry> toggles() {
        List<Entry> out = new ArrayList<>();
        for (Module m : AeroClient.MODULES.all) {
            boolean emotes = m.name.equals("Emotes");
            if (m.style().toggleKey >= 0 || emotes) {
                out.add(new Entry(m.name, emotes ? "Emotes: Hold key" : m.name + " on / off", m.style().toggleKey, !emotes || m.enabled(),
                        true, k -> m.style().toggleKey = k));
            }
        }
        return out;
    }

    /** Names of the other live Aero keys on the same key, or null. */
    static String aeroClash(Entry e, List<Entry> all) {
        if (e.key() < 0 || !e.live()) {
            return null;
        }
        String names = null;
        for (Entry o : all) {
            if (o != e && o.live() && o.key() == e.key() && !o.id().equals("Chat/Translate my message") // only works while typing
                    && !e.id().equals("Chat/Translate my message")) {
                names = names == null ? o.title() : names + ", " + o.title();
            }
        }
        return names;
    }

    /** The Minecraft or other mod's key on the same key, or null. */
    static String gameClash(Entry e) {
        if (e.key() < 0 || !e.live() || e.id().equals("Chat/Translate my message")) {
            return null;
        }
        for (var b : MinecraftClient.getInstance().options.allKeys) {
            if (b != AeroClient.menuKey() && !b.isUnbound() && Keys.of(b) == e.key()) {
                return Text.translatable(b.getId()).getString();
            }
        }
        return null;
    }

    private static TextRenderer tr() {
        return MinecraftClient.getInstance().textRenderer;
    }

    void render(DrawContext g, int mx, int my, int px, int py, int pw, int ph) {
        x = px;
        y = py;
        w = pw - 10;
        h = ph;
        List<Entry> settings = settings();
        List<Entry> toggles = toggles();
        List<Entry> all = new ArrayList<>(settings);
        all.addAll(toggles);
        long clashes = all.stream().filter(e -> aeroClash(e, all) != null || gameClash(e) != null).count();
        g.drawText(tr(), waiting != null ? "Press a key or a mouse side button. Backspace clears it, Esc cancels."
                : clashes == 0 ? "Click a key to change it. No key does two things." : "Click a key to change it.", x + 2, y + 2, UiDraw.MUTED, false);
        if (clashes > 0 && waiting == null) {
            g.drawText(tr(), clashes + (clashes == 1 ? " key does" : " keys do") + " two things", x + 8 + tr().getWidth("Click a key to change it."), y + 2, YELLOW, false);
        }
        int content = rows(settings.size()) * ROW_H + rows(toggles.size()) * ROW_H + 18 * 2 + 8 + 16;
        scroll = Math.max(0, Math.min(scroll, content - (h - TOP)));
        boolean over = inside(mx, my, x, y + TOP, w, h - TOP);
        g.enableScissor(x, y + TOP, x + w, y + h);
        try {
            int ty = y + TOP - scroll;
            SettingsPanel.sectionHeader(g, tr(), x, ty, w, "Aero keys");
            draw(g, settings, all, ty + 18, over ? mx : -1, my);
            ty += 18 + rows(settings.size()) * ROW_H + 8;
            SettingsPanel.sectionHeader(g, tr(), x, ty, w, "Switch modules on and off");
            draw(g, toggles, all, ty + 18, over ? mx : -1, my);
            ty += 18 + rows(toggles.size()) * ROW_H;
            g.drawText(tr(), "To add one, open a module and set its Toggle key.", x + 4, ty + 4, UiDraw.MUTED, false);
        } finally {
            g.disableScissor();
        }
        UiDraw.scrollbar(g, x + w + 6, y + TOP, h - TOP, scroll, content, h - TOP);
    }

    private static final int TOP = 18;

    private static int rows(int n) {
        return (n + 1) / 2;
    }

    private int col() {
        return (w - GAP) / 2;
    }

    private void draw(DrawContext g, List<Entry> list, List<Entry> all, int top, int mx, int my) {
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            int ex = x + i % 2 * (col() + GAP);
            int ey = top + i / 2 * ROW_H;
            if (ey > y + h || ey + ROW_H < y) {
                continue;
            }
            UiDraw.row(g, ex, ey, col(), ROW_H - 3, inside(mx, my, ex, ey, col(), ROW_H - 3), 0f);
            String clash = aeroClash(e, all);
            String game = clash == null ? gameClash(e) : null;
            String desc = clash != null ? "Also: " + clash : game != null ? "Also in Minecraft: " + game
                    : e.key() < 0 ? "No key set" : e.live() ? "Ready" : "The module is off";
            int textW = col() - BUTTON_W - 26;
            g.drawText(tr(), fit(e.title(), textW), ex + 9, ey + 5, UiDraw.TEXT, false);
            g.drawText(tr(), fit(desc, textW), ex + 9, ey + 15, clash != null ? RED : game != null ? YELLOW : UiDraw.MUTED, false);
            int bx = ex + col() - BUTTON_W - 8;
            boolean wait = e.id().equals(waiting);
            UiDraw.row(g, bx, ey + 5, BUTTON_W, 17, inside(mx, my, bx, ey + 5, BUTTON_W, 17), wait ? 1f : 0f);
            String label = fit(wait ? "Press a key" : Keys.label(e.key()), BUTTON_W - 6);
            g.drawText(tr(), label, bx + (BUTTON_W - tr().getWidth(label)) / 2, ey + 10, e.key() < 0 && !wait ? UiDraw.MUTED : UiDraw.TEXT, false);
        }
    }

    void click(int mx, int my) {
        waiting = null;
        if (!inside(mx, my, x, y + TOP, w, h - TOP)) {
            return;
        }
        List<Entry> settings = settings();
        int top = y + TOP - scroll + 18;
        Entry e = at(settings, top, mx, my);
        if (e == null) {
            e = at(toggles(), top + rows(settings.size()) * ROW_H + 8 + 18, mx, my);
        }
        waiting = e == null ? null : e.id();
    }

    private Entry at(List<Entry> list, int top, int mx, int my) {
        for (int i = 0; i < list.size(); i++) {
            if (inside(mx, my, x + i % 2 * (col() + GAP), top + i / 2 * ROW_H, col(), ROW_H - 3)) {
                return list.get(i);
            }
        }
        return null;
    }

    void wait(String id) {
        waiting = id;
    }

    /** Takes the next key or mouse button (in Aero's numbers) for the key being set. */
    boolean key(int key) {
        if (waiting == null) {
            return false;
        }
        List<Entry> all = settings();
        all.addAll(toggles());
        for (Entry e : all) {
            if (e.id().equals(waiting) && key != GLFW.GLFW_KEY_ESCAPE) {
                if (Keys.isMouse(key) && !e.mouse()) {
                    return true; // keeps waiting for a keyboard key
                }
                e.set().accept(key == GLFW.GLFW_KEY_BACKSPACE ? -1 : key);
                AeroClient.CONFIG.save();
            }
        }
        waiting = null;
        return true;
    }

    void scroll(double amount) {
        scroll -= (int) (amount * ROW_H); // clamped when drawn
    }

    void closed() {
        waiting = null;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private static String fit(String s, int maxW) {
        return tr().getWidth(s) <= maxW ? s : tr().trimToWidth(s, Math.max(0, maxW - tr().getWidth("…"))) + "…";
    }
}
