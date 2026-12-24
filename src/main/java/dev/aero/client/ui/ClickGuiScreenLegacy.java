package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.Keys;
import dev.aero.client.ModUpdater;
import dev.aero.client.auth.AccountManager;
import dev.aero.client.auth.SavedAccount;
import dev.aero.client.auth.SkinPreview;
import dev.aero.client.cosmetic.CosmeticPreview;
import dev.aero.client.cosmetic.Cosmetics;
import dev.aero.client.module.Category;
import dev.aero.client.module.Module;
import dev.aero.client.social.FriendStore;
import dev.aero.client.social.Shards;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The client menu: one window with a sidebar that never goes away. Modules is a list (filter chips and search on
 * top) next to the settings of the picked module; Design, Settings, Friends, Wardrobe, Store and Profiles are pages
 * in the same window. The window scales with the game window.
 */
public class ClickGuiScreenLegacy extends Screen {
    private static final int TEXT = UiDraw.TEXT;
    private static final int MUTED = UiDraw.MUTED;

    /** Window size in menu units; the matrix scale maps it onto any game window. */
    private static final int PW = 760;
    private static final int PH = 430;
    private static final int SIDEBAR = 112;
    private static final int TOP = 38;
    private static final int FOOTER = 28;
    private static final int LIST_W = 206;
    private static final int ROW_H = 30;
    private static final int HEAD_H = 20;
    private static final int NAV_H = 27;

    private static final int MODULES = 0;
    private static final int WARDROBE = 1;
    private static final int FRIENDS = 2;
    private static final int DESIGN = 3;
    private static final int SETTINGS = 4;
    private static final int PROFILES = 5;
    private static final int KEYS = 6;
    /** Sidebar entry that opens the HUD layout screen instead of a page. */
    private static final int HUD_EDITOR = -1;
    private static final int CLIPS = -2;

    /** store: the wardrobe page's Store / Rewards / Badges side. */
    private record Nav(String label, String icon, int page, boolean store) {}

    private static final Nav[] NAV = {
            new Nav("Modules", "grid", MODULES, false),
            new Nav("HUD Editor", "hud", HUD_EDITOR, false),
            new Nav("Design", "sliders", DESIGN, false),
            new Nav("Settings", "gear", SETTINGS, false),
            new Nav("Keys", "key", KEYS, false),
            new Nav("Friends", "friends", FRIENDS, false),
            new Nav("Wardrobe", "wardrobe", WARDROBE, false),
            new Nav("Store", "store", WARDROBE, true),
            new Nav("Profiles", "layers", PROFILES, false),
            new Nav("Clips", "film", CLIPS, false),
    };
    private static final String[] STORE_TABS = {"Store", "Rewards", "Badges"};

    private static final int ALL = 0;
    private static final int ACTIVE = 1;
    private static final int FAVORITES = 2;
    private static final List<String> FILTERS = new ArrayList<>(List.of("All", "Active", "Favorites"));

    static {
        for (Category c : Category.values()) {
            FILTERS.add(c.title);
        }
    }

    private static final int[] PRESETS = {0xFF5555, 0xFF9F43, 0xFFD93D, 0x55FF55, 0x4FD8FF, 0x4F8EFF, 0xB06BFF, 0xFFFFFF};

    // where the menu was closed, so it opens there again
    private static int lastPage;
    private static int lastStoreTab;
    private static int lastFilter;
    private static String lastSelected;

    private final Screen parent;
    private final boolean pauseGame;
    private final WardrobePanel wardrobe = new WardrobePanel();
    private final ShopPanel shop = new ShopPanel();
    private final SettingsPanel settingsPage = new SettingsPanel(false);
    private final SettingsPanel designPage = new SettingsPanel(true);
    private final KeysPanel keysPage = new KeysPanel();
    private ProfilesPanel profiles;

    private int page = lastPage;
    /** 0 = the wardrobe itself, 1..3 = Store, Rewards, Badges. */
    private int storeTab = lastStoreTab;
    private int filter = lastFilter;
    private String search = "";
    private boolean searchFocus;

    /** A module, or a category header when module is null; y is its offset in the scrolled list. */
    private record Row(Module module, Category header, int y) {}

    private final List<Row> rows = new ArrayList<>();
    private int listContentH;
    private int listScroll;
    private float listShown;
    private Module selected;
    private int paneContentH;
    private int paneScroll;
    private float paneShown;

    private int friendSel = -1;
    private String friendDraft = "";
    private boolean friendFocus;
    private int friendScroll;

    private float s = 1f;
    private int ox;
    private int oy;
    private final long openedAt = System.nanoTime();
    private long lastFrame;
    /** How far eased values move this frame, 0..1. */
    private float easeK = 1f;
    private final Map<String, Float> eased = new HashMap<>();

    // settings of the selected module
    private final Map<String, Boolean> groupState = new HashMap<>();
    private final Map<String, String> settingsTab = new HashMap<>();
    private Module.Setting colorOpen;
    private Module.Setting hueDrag;
    private Module.Setting sliderDrag;
    private int dragX;
    private int dragW;
    private Module.Setting keyCapture;
    private Module capturingKeybind;
    /** When a key was last set: the letter it types arrives right after and must not land in the search. */
    private long keySetAt = System.nanoTime() - 1_000_000_000L;
    private Module.Setting focusedText;
    private String textDraft = "";

    // pane walk state: g == null means "hit test the click at (cx, cy)" instead of drawing
    private DrawContext g;
    private int mx;
    private int my;
    private int cx;
    private int cy;
    private boolean handled;

    public ClickGuiScreenLegacy(Screen parent, boolean pauseGame) {
        super(Text.literal("Aero Client"));
        this.parent = parent;
        this.pauseGame = pauseGame;
    }

    @Override
    protected void init() {
        super.init();
        rebuild();
        Shards.refresh(false);
    }

    @Override
    public void removed() {
        super.removed();
        commitText();
        lastPage = page;
        lastStoreTab = storeTab;
        lastFilter = filter;
        lastSelected = selected == null ? null : selected.name;
    }

    // ---- screenshot harness and title screen ----------------------------------------------------------

    public void debugSelectByName(String name) {
        debugFilter(ALL);
        for (Row r : rows) {
            if (r.module() != null && r.module().name.equals(name)) {
                select(r.module());
                filter = FILTERS.indexOf(r.module().category.title);
            }
        }
        rebuild();
        for (Row r : rows) {
            if (r.module() == selected) {
                listScroll = r.y() - 60;
            }
        }
    }

    public void debugFilter(int f) {
        page = MODULES;
        filter = f;
        search = "";
        listScroll = 0;
        rebuild();
    }

    public void debugSearch(String q) {
        page = MODULES;
        search = q;
        listScroll = 0;
        rebuild();
    }

    /** Page by number; on the wardrobe, sub is its tab, or 100 + n for the store side. */
    public void debugTab(int page, int sub) {
        this.page = page;
        if (page == WARDROBE) {
            storeTab = sub >= 100 ? sub - 100 : 0;
            wardrobe.debugTab(sub >= 100 ? 0 : sub);
        }
    }

    /** Starts setting a key on the Keys page, as a click on its button does. */
    public void debugKey(String id) {
        keysPage.wait(id);
    }

    public void debugWardrobeYaw(float y) {
        wardrobe.debugYaw(y);
    }

    // ---- module list -------------------------------------------------------------------------------------

    /** Interface Color only holds settings; its switch does nothing. */
    private static boolean settingsOnly(Module m) {
        return "Interface Color".equals(m.name);
    }

    private static boolean favorite(Module m) {
        return AeroClient.CONFIG.favorites.contains(m.name);
    }

    private static void toggleFavorite(Module m) {
        if (!AeroClient.CONFIG.favorites.remove(m.name)) {
            AeroClient.CONFIG.favorites.add(m.name);
        }
        AeroClient.CONFIG.save();
    }

    private boolean matches(Module m, String q) {
        if (!q.isEmpty()) { // a search looks through everything, whatever chip is active
            if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
            for (Module.Setting st : m.settings) {
                if (st.name != null && st.name.toLowerCase(Locale.ROOT).contains(q)) {
                    return true;
                }
            }
            return false;
        }
        return switch (filter) {
            case ALL -> true;
            case ACTIVE -> m.enabled() && !settingsOnly(m);
            case FAVORITES -> favorite(m);
            default -> m.category.title.equals(FILTERS.get(filter));
        };
    }

    private void rebuild() {
        rows.clear();
        listContentH = 0;
        if (AeroClient.MODULES == null) {
            return;
        }
        // Loading a profile makes new Module objects, so the selection is found again by name.
        String keep = selected != null ? selected.name : lastSelected;
        Module found = null;
        boolean listed = false;
        Module first = null;
        List<Module> sorted = new ArrayList<>(AeroClient.MODULES.all);
        sorted.sort(Comparator.comparing((Module m) -> m.category));
        String q = search.toLowerCase(Locale.ROOT).trim();
        Category last = null;
        for (Module m : sorted) {
            if (m.name.equals(keep)) {
                found = m;
            }
            if (!matches(m, q)) {
                continue;
            }
            if (m.category != last) {
                last = m.category;
                rows.add(new Row(null, last, listContentH));
                listContentH += HEAD_H;
            }
            if (first == null) {
                first = m;
            }
            listed |= m == found;
            rows.add(new Row(m, null, listContentH));
            listContentH += ROW_H;
        }
        // The pane follows the list: with the old pick filtered out, the first match takes over.
        select(listed || first == null ? found : first);
    }

    private void select(Module m) {
        if (selected != m) {
            selected = m;
            paneScroll = 0;
            paneShown = 0;
            colorOpen = null;
        }
    }

    // ---- geometry ----------------------------------------------------------------------------------------

    private void layoutWindow() {
        s = Math.max(0.4f, Math.min(4f, Math.min(width * 0.82f / PW, height * 0.84f / PH)));
        var c = AeroClient.CONFIG;
        if (c != null && "Small".equalsIgnoreCase(c.menuSize)) {
            s *= 0.84f;
        } else if (c != null && "Large".equalsIgnoreCase(c.menuSize)) {
            s *= 1.14f;
        }
        ox = (Math.round(width / s) - PW) / 2;
        oy = (Math.round(height / s) - PH) / 2;
    }

    private int lm(double v) {
        return (int) Math.floor(v / s);
    }

    private int contentX() {
        return ox + SIDEBAR + 10;
    }

    private int contentY() {
        return oy + TOP + 4;
    }

    private int contentW() {
        return PW - SIDEBAR - 20;
    }

    private int contentH() {
        return PH - TOP - 14;
    }

    private int paneX() {
        return contentX() + LIST_W + 8;
    }

    private int paneW() {
        return contentW() - LIST_W - 8;
    }

    private int paneH() {
        return contentH() - FOOTER;
    }

    private int navY(int i) {
        return oy + 44 + i * NAV_H;
    }

    private int navIndex() {
        for (int i = 0; i < NAV.length; i++) {
            if (NAV[i].page() == page && (page != WARDROBE || NAV[i].store() == storeTab > 0)) {
                return i;
            }
        }
        return 0;
    }

    /** Filter chips, right-aligned next to the close button: {x, w} each. */
    private int[][] chips() {
        int text = 0;
        for (String f : FILTERS) {
            text += textRenderer.getWidth(f);
        }
        int n = FILTERS.size();
        int right = ox + PW - 32;
        int room = right - (contentX() + 134) - text - (n - 1) * 2;
        int pad = Math.max(2, Math.min(8, room / (2 * n)));
        int[][] out = new int[n][];
        int x = right - text - n * 2 * pad - (n - 1) * 2;
        for (int i = 0; i < n; i++) {
            int w = textRenderer.getWidth(FILTERS.get(i)) + 2 * pad;
            out[i] = new int[]{x, w};
            x += w + 2;
        }
        return out;
    }

    private static final String[] FOOT = {"Reset module", "HUD Editor", "Done"};

    /** Footer button i of the modules page: {x, w}. */
    private int[] footButton(int i) {
        int x = paneX() + paneW();
        int w = 0;
        for (int k = FOOT.length - 1; k >= i; k--) {
            w = textRenderer.getWidth(FOOT[k]) + (k == 2 ? 44 : 18);
            x -= w + (k == 2 ? 0 : 6);
        }
        return new int[]{x, w};
    }

    private int footY() {
        return contentY() + contentH() - 20;
    }

    private float ease(String key, float target) {
        Float v = eased.get(key);
        float n = v == null ? target : v + (target - v) * easeK;
        n = Math.abs(target - n) < 0.01f ? target : n;
        eased.put(key, n);
        return n;
    }

    // ---- render ------------------------------------------------------------------------------------------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        UiDraw.menuOpen = true;
        try {
            layoutWindow(); // the world blur comes from Screen.renderBackground; a second applyBlur throws every frame
            context.fill(0, 0, width, height, 0x59000000);
            if (AeroClient.MODULES == null) {
                return;
            }
            long now = System.nanoTime();
            easeK = lastFrame == 0 ? 1f : 1f - (float) Math.exp(-Math.min(0.1f, (now - lastFrame) / 1e9f) * 18f);
            lastFrame = now;
            float open = Math.min(1f, (now - openedAt) / 1.6e8f);
            float grow = 1f - 0.04f * (1f - open) * (1f - open);
            var m = context.getMatrices();
            m.pushMatrix();
            m.translate(width / 2f, height / 2f);
            m.scale(grow, grow);
            m.translate(-width / 2f, -height / 2f);
            m.scale(s, s);
            try {
                drawWindow(context, lm(mouseX), lm(mouseY));
            } finally {
                m.popMatrix();
            }
        } catch (Throwable t) {
            context.drawText(textRenderer, Text.literal("Menu draw failed: " + t), 16, 16, 0xFFFF5555, true);
        } finally {
            UiDraw.menuOpen = false;
        }
    }

    private void drawWindow(DrawContext c, int mx, int my) {
        UiDraw.window(c, ox, oy, PW, PH);
        MenuEffects.draw(c, ox, oy, PW, PH);
        drawSidebar(c, mx, my);
        drawHeader(c, mx, my);
        int x = contentX();
        int y = contentY();
        switch (page) {
            case WARDROBE -> {
                if (storeTab == 0) {
                    wardrobe.render(c, mx, my, ox + SIDEBAR - 2, y - 4, PW - SIDEBAR + 2, contentH() + 12);
                } else {
                    shop.render(c, mx, my, x, y, contentW(), contentH() - 8, storeTab);
                }
            }
            case FRIENDS -> drawFriends(c, mx, my);
            case DESIGN -> designPage.render(c, mx, my, x, y, contentW(), contentH(), easeK);
            case SETTINGS -> settingsPage.render(c, mx, my, x, y, contentW(), contentH(), easeK);
            case PROFILES -> profilesPage().render(c, mx, my, x, y, contentW(), contentH());
            case KEYS -> keysPage.render(c, mx, my, x, y, contentW(), contentH());
            default -> {
                drawList(c, mx, my);
                drawPane(c, mx, my);
                drawFooter(c, mx, my);
            }
        }
    }

    private ProfilesPanel profilesPage() {
        if (profiles == null) {
            profiles = new ProfilesPanel();
        }
        return profiles;
    }

    private void drawSidebar(DrawContext c, int mx, int my) {
        UiDraw.roundRect(c, ox + 1, oy + 1, SIDEBAR - 1, PH - 2, 8, 0x33000000);
        c.fill(ox + SIDEBAR, oy + 1, ox + SIDEBAR + 1, oy + PH - 1, 0x1AFFFFFF);
        UiDraw.aeroMark(c, ox + 25, oy + 14, 15, UiDraw.accent());
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(ox + 45, oy + 15.5f);
        c.getMatrices().scale(1.6f, 1.6f);
        c.drawText(textRenderer, Text.literal("Aero").formatted(Formatting.BOLD), 0, 0, UiDraw.accent(), false);
        c.getMatrices().popMatrix();

        int cur = navIndex();
        int pillY = oy + Math.round(ease("nav", navY(cur) - oy)); // the highlight slides to the picked page
        UiDraw.row(c, ox + 8, pillY, SIDEBAR - 16, NAV_H - 4, false, 1f);
        for (int i = 0; i < NAV.length; i++) {
            int y = navY(i);
            boolean on = i == cur;
            boolean hover = inside(mx, my, ox + 8, y, SIDEBAR - 16, NAV_H - 4);
            if (hover && !on) {
                UiDraw.roundRect(c, ox + 8, y, SIDEBAR - 16, NAV_H - 4, 9, UiDraw.HOVER);
            }
            LineIcons.draw(c, NAV[i].icon(), ox + 15, y + 6, 11, on ? UiDraw.accent() : hover ? TEXT : MUTED);
            Text label = on ? Text.literal(NAV[i].label()).formatted(Formatting.BOLD) : Text.literal(NAV[i].label());
            c.drawText(textRenderer, label, ox + 32, y + 8, on || hover ? TEXT : MUTED, false);
        }

        ModUpdater.State update = ModUpdater.state();
        if (update == ModUpdater.State.IDLE) {
            ModUpdater.check();
        }
        int fy = oy + PH - 32;
        c.fill(ox + 12, fy - 6, ox + SIDEBAR - 12, fy - 5, 0x1AFFFFFF);
        UiDraw.aeroMark(c, ox + 13, fy, 8, UiDraw.accent());
        c.drawText(textRenderer, "Aero Client", ox + 25, fy, UiDraw.SOFT, false);
        boolean current = update == ModUpdater.State.DEV || update == ModUpdater.State.UPTODATE;
        c.drawText(textRenderer, fit(current ? "v" + AeroClient.VERSION : ModUpdater.label(), SIDEBAR - 20), ox + 13, fy + 12,
                update == ModUpdater.State.AVAILABLE ? UiDraw.accent() : MUTED, false);
    }

    private void drawHeader(DrawContext c, int mx, int my) {
        int y = oy + 10;
        int closeX = ox + PW - 27;
        boolean closeH = inside(mx, my, closeX, y + 1, 18, 18);
        if (closeH) {
            UiDraw.roundRect(c, closeX, y + 1, 18, 18, 6, 0xFFD9534F);
        }
        c.drawText(textRenderer, "×", closeX + 6, y + 6, closeH ? 0xFFFFFFFF : MUTED, false);

        if (page == MODULES) {
            int x = contentX();
            UiDraw.field(c, x, y, 126, 20, searchFocus);
            LineIcons.draw(c, "search", x + 6, y + 5, 10, searchFocus ? UiDraw.accent() : MUTED);
            String q = search.isEmpty() && !searchFocus ? "Search everything..."
                    : search + (searchFocus && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : "");
            c.drawText(textRenderer, fitLeft(q, 102), x + 20, y + 6, search.isEmpty() ? MUTED : TEXT, false);
            int[][] chips = chips();
            for (int i = 0; i < chips.length; i++) {
                boolean on = i == filter && search.isBlank();
                boolean hover = inside(mx, my, chips[i][0], y + 1, chips[i][1], 18);
                if (on || hover) {
                    UiDraw.row(c, chips[i][0], y + 1, chips[i][1], 18, hover, on ? 1f : 0f);
                }
                String f = FILTERS.get(i);
                c.drawText(textRenderer, f, chips[i][0] + (chips[i][1] - textRenderer.getWidth(f)) / 2, y + 6, on || hover ? TEXT : MUTED, false);
            }
            return;
        }

        c.drawText(textRenderer, Text.literal(NAV[navIndex()].label()).formatted(Formatting.BOLD), contentX() + 2, y + 6, TEXT, false);
        if (page != WARDROBE) {
            return;
        }
        if (storeTab > 0) {
            for (int i = 0; i < STORE_TABS.length; i++) {
                int x = storeTabX(i);
                boolean on = storeTab == i + 1;
                UiDraw.row(c, x, y + 1, 58, 18, inside(mx, my, x, y + 1, 58, 18), on ? 1f : 0f);
                c.drawText(textRenderer, STORE_TABS[i], x + (58 - textRenderer.getWidth(STORE_TABS[i])) / 2, y + 6, on ? TEXT : MUTED, false);
            }
        }
        int chipW = shardChipW();
        int chipX = closeX - 8 - chipW;
        UiDraw.row(c, chipX, y + 1, chipW, 18, inside(mx, my, chipX, y + 1, chipW, 18), 0f);
        Shards.drawGem(c, chipX + 6, y + 4, 12);
        c.drawText(textRenderer, Shards.balanceLabel(), chipX + 21, y + 6, TEXT, false);
        String streak = Shards.streakLabel();
        c.drawText(textRenderer, streak, chipX - 10 - textRenderer.getWidth(streak), y + 6, MUTED, false);
    }

    private int storeTabX(int i) {
        return contentX() + 60 + i * 62;
    }

    private int shardChipW() {
        return textRenderer.getWidth(Shards.balanceLabel()) + 28;
    }

    private void drawList(DrawContext c, int mx, int my) {
        int x = contentX();
        int y0 = contentY();
        int h = contentH();
        int w = LIST_W - 8;
        listScroll = Math.max(0, Math.min(listScroll, listContentH - h));
        listShown += (listScroll - listShown) * easeK;
        Module hovered = moduleAt(mx, my);
        c.enableScissor(x, y0, x + LIST_W, y0 + h);
        try {
            if (rows.isEmpty()) {
                c.drawText(textRenderer, !search.isBlank() ? "Nothing found." : filter == FAVORITES
                        ? "Star a module to keep it here." : "Nothing is switched on.", x + 6, y0 + 8, MUTED, false);
            }
            for (Row r : rows) {
                int y = y0 + r.y() - Math.round(listShown);
                if (y + ROW_H < y0 || y > y0 + h) {
                    continue;
                }
                if (r.module() == null) {
                    SettingsPanel.sectionHeader(c, textRenderer, x, y, w, r.header().title + " modules");
                } else {
                    drawModule(c, r.module(), x, y, w, r.module() == hovered, mx);
                }
            }
        } finally {
            c.disableScissor();
        }
        UiDraw.scrollbar(c, x + LIST_W - 5, y0, h, Math.round(listShown), listContentH, h);
    }

    private void drawModule(DrawContext c, Module m, int x, int y, int w, boolean hover, int mx) {
        float on = settingsOnly(m) ? 0f : ease("on/" + m.name, m.enabled() ? 1f : 0f);
        UiDraw.row(c, x, y, w, ROW_H - 4, hover, m == selected ? 1f : on * 0.45f);
        UiDraw.roundRect(c, x + 4, y + 4, 18, 18, 5, 0x1CFFFFFF);
        ItemStack icon = ModuleIcons.of(m.name);
        if (icon.isEmpty()) {
            LineIcons.draw(c, categoryIcon(m.category), x + 8, y + 8, 10, UiDraw.accent());
        } else {
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x + 6, y + 6);
            c.getMatrices().scale(0.875f, 0.875f);
            c.drawItem(icon, 0, 0);
            c.getMatrices().popMatrix();
        }
        int right = x + w - 35;
        if (settingsOnly(m)) {
            c.drawText(textRenderer, "›", x + w - 14, y + 9, MUTED, false);
        } else {
            UiDraw.toggle(c, right, y + 5, on);
        }
        boolean fav = favorite(m);
        if (fav || hover) {
            right -= 14;
            boolean starH = hover && mx >= right - 3 && mx < right + 11;
            LineIcons.draw(c, fav ? "star_on" : "star", right, y + 8, 10, fav ? 0xFFFFC94D : starH ? TEXT : MUTED);
        }
        int key = m.style().toggleKey;
        if (key >= 0) {
            String k = Keys.label(key);
            right -= textRenderer.getWidth(k) + 6;
            c.drawText(textRenderer, k, right, y + 9, MUTED, false);
        }
        c.drawText(textRenderer, fit(m.name, right - 4 - (x + 28)), x + 28, y + 9, m.enabled() || hover ? TEXT : UiDraw.SOFT, false);
    }

    private static String categoryIcon(Category category) {
        return switch (category) {
            case PVP -> "pvp";
            case HUD -> "hud";
            case RENDER -> "visuals";
            case PLAYER -> "player";
            case MISC -> "misc";
            case PERFORMANCE -> "performance";
            case PREVIEW -> "preview";
        };
    }

    private void drawFooter(DrawContext c, int mx, int my) {
        int y = footY();
        c.fill(paneX(), y - 5, paneX() + paneW(), y - 4, 0x1AFFFFFF);
        c.drawText(textRenderer, "Changes apply instantly", paneX() + 2, y + 6, MUTED, false);
        for (int i = 0; i < FOOT.length; i++) {
            int[] r = footButton(i);
            boolean hover = inside(mx, my, r[0], y, r[1], 19);
            if (i == 2) {
                int a = hover ? 0xFF : 0xD0;
                UiDraw.roundGradient(c, r[0], y, r[1], 19, 6, UiDraw.withAlpha(UiDraw.accent(), a), UiDraw.withAlpha(UiDraw.accent2(), a), false);
            } else {
                UiDraw.row(c, r[0], y, r[1], 19, hover, 0f);
            }
            c.drawText(textRenderer, FOOT[i], r[0] + (r[1] - textRenderer.getWidth(FOOT[i])) / 2, y + 6, i == 2 ? 0xFFFFFFFF : UiDraw.SOFT, i == 2);
        }
    }

    // ---- settings pane: drawing and clicking share one walk ------------------------------------------------

    private void drawPane(DrawContext c, int mouseX, int mouseY) {
        int x = paneX();
        int y = contentY();
        int w = paneW();
        int h = paneH();
        UiDraw.roundRect(c, x, y, w, h, 6, 0x24000000);
        if (selected == null) {
            c.drawText(textRenderer, "Pick a module on the left.", x + 8, y + 10, MUTED, false);
            return;
        }
        paneScroll = Math.max(0, Math.min(paneScroll, paneContentH - h));
        paneShown += (paneScroll - paneShown) * easeK;
        boolean over = inside(mouseX, mouseY, x, y, w, h);
        mx = over ? mouseX : -1;
        my = over ? mouseY : -1;
        g = c;
        c.enableScissor(x, y, x + w, y + h);
        try {
            walkPane();
        } finally {
            c.disableScissor();
            g = null;
        }
        UiDraw.scrollbar(c, x + w - 5, y, h, Math.round(paneShown), paneContentH, h);
    }

    private boolean hit(int x, int y, int w, int h) {
        if (g == null && !handled && inside(cx, cy, x, y, w, h)) {
            handled = true;
            return true;
        }
        return false;
    }

    private static final int BAR_H = 20;
    private static final int BAR = 23;

    private void bar(int x, int y, int w, String label, int maxLabel) {
        if (g != null) {
            UiDraw.roundRect(g, x, y, w, BAR_H, UiDraw.smooth() ? 8 : 4, inside(mx, my, x, y, w, BAR_H) ? 0x26FFFFFF : 0x18FFFFFF);
            g.drawText(textRenderer, fit(label, maxLabel), x + 7, y + 6, TEXT, false);
        }
    }

    private void barToggle(int x, int y, int w, String key, boolean on) {
        if (g != null) {
            UiDraw.toggle(g, x + w - 34, y + 2, ease(key, on ? 1f : 0f));
        }
    }

    /** Button at the right end of a bar, bw wide. */
    private boolean barButton(int x, int y, int w, int bw, String label, boolean on) {
        int bx = x + w - bw - 4;
        if (g != null) {
            UiDraw.row(g, bx, y + 2, bw, 16, inside(mx, my, bx, y + 2, bw, 16), on ? 1f : 0f);
            String t = fit(label, bw - 6);
            g.drawText(textRenderer, t, bx + (bw - textRenderer.getWidth(t)) / 2, y + 6, TEXT, false);
        }
        return hit(bx, y, bw, BAR_H);
    }

    private void walkPane() {
        Module m = selected;
        int x = paneX() + 6;
        int w = paneW() - 18;
        int top = contentY() + 6 - Math.round(paneShown);
        int y = top;

        bar(x, y, w, m.name, w - 50);
        if (!settingsOnly(m)) {
            barToggle(x, y, w, "pane/" + m.name, m.enabled());
            if (hit(x, y, w, BAR_H)) {
                m.toggle();
                Notifications.toggled(m);
            }
        }
        y += BAR;
        for (var part : textRenderer.wrapLines(Text.literal(m.description), w - 14)) {
            if (g != null) {
                g.drawText(textRenderer, part, x + 7, y + 2, MUTED, false);
            }
            y += 10;
        }
        y += 6;

        boolean emotes = "Emotes".equals(m.name);
        bar(x, y, w, emotes ? "Hold key" : "Toggle key", w - 90);
        if (barButton(x, y, w, 76, capturingKeybind == m ? "Press a key" : "Key: " + Keys.label(m.style().toggleKey), capturingKeybind == m)) {
            capturingKeybind = m;
        }
        y += BAR;
        if (emotes) {
            bar(x, y, w, "Edit pose", w - 90);
            if (barButton(x, y, w, 52, "Open", false)) {
                debugTab(WARDROBE, 7);
            }
            y += BAR;
        }

        List<String> tabs = tabsFor(m);
        if (!tabs.isEmpty()) {
            String active = currentTab(m);
            int tw = (w - 4 * (tabs.size() - 1)) / tabs.size();
            for (int i = 0; i < tabs.size(); i++) {
                int tx = x + i * (tw + 4);
                String tab = tabs.get(i);
                boolean on = tab.equals(active);
                if (g != null) {
                    UiDraw.row(g, tx, y + 2, tw, 18, inside(mx, my, tx, y + 2, tw, 18), on ? 1f : 0f);
                    g.drawText(textRenderer, tab, tx + (tw - textRenderer.getWidth(tab)) / 2, y + 7, on ? TEXT : MUTED, false);
                }
                if (hit(tx, y + 2, tw, 18)) {
                    settingsTab.put(m.name, tab);
                }
            }
            y += BAR + 2;
        }

        for (Module.Setting st : m.settings) {
            if (handled) {
                return; // the click may have changed which settings are visible
            }
            if (settingVisible(st)) {
                int indent = st.nestUnder == null ? 0 : 12;
                y = walkSetting(m, st, x + indent, y, w - indent);
            }
        }
        paneContentH = y - top + 10;
    }

    private int walkSetting(Module m, Module.Setting st, int x, int y, int w) {
        boolean folds = st.group && hasChildren(m, st);
        String name = folds ? (groupExpanded(st) ? "- " : "+ ") + st.name : st.name;
        if (st.numeric) {
            int sw = Math.round(w * 0.4f);
            int sx = x + w - sw - 38;
            bar(x, y, w, name, sx - x - 14);
            if (g != null) {
                String val = numberLabel(st);
                g.drawText(textRenderer, val, x + w - 7 - textRenderer.getWidth(val), y + 6, UiDraw.SOFT, false);
                UiDraw.slider(g, sx, y + 7, sw, sliderPos(st));
            }
            if (hit(sx - 4, y, sw + 8, BAR_H)) {
                sliderDrag = st;
                dragX = sx;
                dragW = sw;
                applySlider(st, cx);
            }
            return y + BAR;
        }
        switch (st.kind) {
            case CHOICE -> {
                String cur = st.choiceGet.get() == null ? "" : st.choiceGet.get();
                int bw = Math.min(w / 2, Math.max(104, textRenderer.getWidth(cur) + 44));
                int bx = x + w - bw - 4;
                bar(x, y, w, name, w - bw - 18);
                if (g != null) {
                    UiDraw.row(g, bx, y + 2, 16, 16, inside(mx, my, bx, y, 16, BAR_H), 0f);
                    UiDraw.row(g, bx + bw - 16, y + 2, 16, 16, inside(mx, my, bx + bw - 16, y, 16, BAR_H), 0f);
                    g.drawText(textRenderer, "‹", bx + 6, y + 6, TEXT, false);
                    g.drawText(textRenderer, "›", bx + bw - 10, y + 6, TEXT, false);
                    String t = fit(cur, bw - 38);
                    g.drawText(textRenderer, t, bx + (bw - textRenderer.getWidth(t)) / 2, y + 6, TEXT, false);
                }
                boolean back = hit(bx, y, 16, BAR_H);
                if (back || hit(x, y, w, BAR_H)) {
                    st.cycle(back ? -1 : 1);
                    // Picking the "Drawn" crosshair opens the pixel editor right away, the separate "Draw own" row is easy to miss.
                    if ("Crosshair".equals(m.name) && "Style".equals(st.name) && "Drawn".equalsIgnoreCase(st.choiceGet.get())) {
                        client.setScreen(new DrawCrosshairScreen(this));
                    }
                }
            }
            case TEXT -> {
                int fw = Math.max(130, Math.min(220, w - textRenderer.getWidth(name) - 24));
                int fx = x + w - fw - 3;
                bar(x, y, w, name, w - fw - 16);
                if (g != null) {
                    boolean focused = st == focusedText;
                    UiDraw.field(g, fx, y + 2, fw, 16, focused);
                    String cur = st.choiceGet.get();
                    String shown = focused ? fitLeft(textDraft + "|", fw - 10) : fit(cur == null || cur.isBlank() ? "Empty" : cur, fw - 10);
                    g.drawText(textRenderer, shown, fx + 5, y + 6, focused ? TEXT : MUTED, false);
                }
                if (hit(x, y, w, BAR_H)) {
                    focusedText = st;
                    textDraft = st.choiceGet.get() == null ? "" : st.choiceGet.get();
                }
            }
            case KEY -> {
                bar(x, y, w, name, w - 90);
                if (barButton(x, y, w, 76, keyCapture == st ? "Press a key" : "Key: " + Keys.label(st.intGet.get()), keyCapture == st)) {
                    keyCapture = st;
                }
            }
            case COLOR -> {
                int rgb = st.intGet.get() & 0xFFFFFF;
                bar(x, y, w, name, w - 90);
                if (g != null) {
                    String hex = String.format("#%06X", rgb);
                    g.drawText(textRenderer, hex, x + w - 30 - textRenderer.getWidth(hex), y + 6, MUTED, false);
                    UiDraw.roundRect(g, x + w - 24, y + 4, 18, 12, 4, 0xFF000000 | rgb);
                    UiDraw.roundBorder(g, x + w - 24, y + 4, 18, 12, 4, 0x50FFFFFF);
                }
                if (hit(x, y, w, BAR_H)) {
                    colorOpen = colorOpen == st ? null : st;
                }
                if (colorOpen == st) {
                    walkColor(st, x + 7, y + BAR, w - 14, rgb);
                    y += 34;
                }
            }
            case ACTION -> {
                String lab = st.actionLabel == null ? "Open" : st.actionLabel;
                int bw = Math.max(52, textRenderer.getWidth(lab) + 16);
                bar(x, y, w, name, w - bw - 18);
                if (barButton(x, y, w, bw, lab, false) && st.action != null) {
                    st.action.run();
                }
                if (folds && hit(x, y, w, BAR_H)) {
                    toggleGroup(st);
                }
            }
            default -> {
                boolean on = st.boolGet.getAsBoolean();
                bar(x, y, w, name, w - 50);
                barToggle(x, y, w, "set/" + m.name + "/" + st.name, on);
                if (folds && hit(x, y, 18, BAR_H)) {
                    toggleGroup(st);
                }
                if (hit(x, y, w, BAR_H)) {
                    st.boolSet.accept(!on);
                }
            }
        }
        return y + BAR;
    }

    /** Hue bar and preset colors under an opened color setting. */
    private void walkColor(Module.Setting st, int x, int y, int w, int rgb) {
        if (g != null) {
            FillBatch b = new FillBatch(g);
            for (int i = 0; i < w; i += 2) {
                b.fill(x + i, y, Math.min(x + i + 2, x + w), y + 10, 0xFF000000 | java.awt.Color.HSBtoRGB(i / (float) w, 0.85f, 1f));
            }
            b.flush();
        }
        if (hit(x, y - 1, w, 12)) {
            hueDrag = st;
            dragX = x;
            dragW = w;
            applyHue(st, cx);
        }
        for (int i = 0; i < PRESETS.length; i++) {
            int px = x + i * 18;
            if (g != null) {
                UiDraw.roundRect(g, px, y + 15, 14, 14, 4, 0xFF000000 | PRESETS[i]);
                if (rgb == PRESETS[i]) {
                    UiDraw.roundBorder(g, px - 1, y + 14, 16, 16, 5, 0xFFFFFFFF);
                }
            }
            if (hit(px, y + 15, 14, 14)) {
                st.intSet.set(0xFF000000 | PRESETS[i]);
            }
        }
    }

    private static boolean hasChildren(Module m, Module.Setting parent) {
        for (Module.Setting st : m.settings) {
            if (parent.name.equals(st.nestUnder)) {
                return true;
            }
        }
        return false;
    }

    private boolean groupExpanded(Module.Setting st) {
        Boolean stored = groupState.get(selected.name + "/" + st.name);
        return stored != null ? stored : st.kind == Module.Setting.Kind.BOOL && st.boolGet.getAsBoolean();
    }

    private void toggleGroup(Module.Setting st) {
        groupState.put(selected.name + "/" + st.name, !groupExpanded(st));
    }

    private boolean settingVisible(Module.Setting st) {
        if (st.tab != null && !st.tab.equals(currentTab(selected))) {
            return false;
        }
        if (st.nestUnder == null || st.nestUnder.isBlank()) {
            return true;
        }
        for (Module.Setting p : selected.settings) {
            if (!st.nestUnder.equals(p.name)) {
                continue;
            }
            if (p.kind != Module.Setting.Kind.BOOL) {
                return groupExpanded(p);
            }
            boolean on = p.boolGet.getAsBoolean();
            // Options under a switch only show while it's on; the +/- can still fold them away.
            return st.showWhenOff ? !on : on && (!p.group || groupExpanded(p));
        }
        return false;
    }

    /** Distinct tab names for a module, in the order they first appear among its settings. */
    private static List<String> tabsFor(Module m) {
        List<String> tabs = new ArrayList<>();
        for (Module.Setting st : m.settings) {
            if (st.tab != null && !tabs.contains(st.tab)) {
                tabs.add(st.tab);
            }
        }
        return tabs;
    }

    private String currentTab(Module m) {
        List<String> tabs = tabsFor(m);
        String saved = settingsTab.get(m.name);
        return tabs.isEmpty() ? null : tabs.contains(saved) ? saved : tabs.get(0);
    }

    private static String numberLabel(Module.Setting st) {
        if (st.kind == Module.Setting.Kind.INT) {
            return String.valueOf(st.intGet.get());
        }
        double v = st.floatGet.getAsDouble();
        return Math.abs(v - Math.round(v)) < 0.005 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.2f", v);
    }

    private static float sliderPos(Module.Setting st) {
        double v = st.kind == Module.Setting.Kind.INT ? st.intGet.get() : st.floatGet.getAsDouble();
        return (float) ((v - st.fMin) / Math.max(0.0001, st.fMax - st.fMin));
    }

    private float dragPos(int x) {
        return Math.max(0f, Math.min(1f, (x - dragX) / (float) Math.max(1, dragW)));
    }

    private void applySlider(Module.Setting st, int x) {
        double v = st.fMin + dragPos(x) * (st.fMax - st.fMin);
        if (st.kind == Module.Setting.Kind.INT) {
            st.intSet.set((int) Math.round(v));
        } else {
            st.floatSet.accept(v);
        }
    }

    private void applyHue(Module.Setting st, int x) {
        st.intSet.set(0xFF000000 | java.awt.Color.HSBtoRGB(dragPos(x), 0.85f, 1f));
    }

    private void commitText() {
        if (focusedText != null) {
            focusedText.choiceSet.accept(textDraft);
            focusedText = null;
            AeroClient.CONFIG.save();
        }
    }

    /**
     * Generic reset: since Settings are plain getter/setter closures with no stored "original
     * default" to reach back to, this resets to a sensible neutral state (off / minimum / first
     * choice / empty) rather than literally replaying the shipped default value.
     */
    private static void resetModule(Module module) {
        Module fresh = new dev.aero.client.module.Modules(new dev.aero.client.config.ClientConfig()).all.stream()
                .filter(m -> m.name.equals(module.name)).findFirst().orElse(null);
        if (fresh == null) {
            return;
        }
        module.setEnabled(fresh.enabled());
        for (Module.Setting setting : module.settings) {
            Module.Setting def = fresh.settings.stream()
                    .filter(d -> d.kind == setting.kind && d.name.equals(setting.name) && java.util.Objects.equals(d.tab, setting.tab)
                            && java.util.Objects.equals(d.nestUnder, setting.nestUnder)).findFirst().orElse(null);
            if (def == null) {
                continue;
            }
            switch (setting.kind) {
                case BOOL -> setting.boolSet.accept(def.boolGet.getAsBoolean());
                case INT, COLOR, KEY -> setting.intSet.set(def.intGet.get());
                case FLOAT -> setting.floatSet.accept(def.floatGet.getAsDouble());
                case CHOICE, TEXT -> setting.choiceSet.accept(def.choiceGet.get());
                default -> {
                }
            }
        }
        module.style().toggleKey = -1;
    }

    // ---- friends -----------------------------------------------------------------------------------------

    private static final int FRIENDS_W = 170;
    private static final int FRIEND_W = 180;

    private int friendX() {
        return contentX() + contentW() - FRIEND_W;
    }

    private static String ownSkinKey() {
        SavedAccount acc = AccountManager.account;
        if (acc != null && acc.uuid != null) {
            return acc.uuid.toString().replace("-", "").toLowerCase();
        }
        return AccountManager.currentName().toLowerCase();
    }

    /** The friend's live PlayerEntity if they're currently in this world/server, else null. */
    private static net.minecraft.entity.player.PlayerEntity onlinePlayerEntity(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || name == null || name.isBlank()) {
            return null;
        }
        for (var p : mc.world.getPlayers()) {
            if (name.equalsIgnoreCase(p.getName().getString())) {
                return p;
            }
        }
        return null;
    }

    private void drawFriends(DrawContext c, int mx, int my) {
        int x = contentX();
        int y0 = contentY();
        int h = contentH();
        int w = FRIENDS_W;
        UiDraw.field(c, x, y0, w, 20, friendFocus);
        boolean empty = friendDraft.isEmpty() && !friendFocus;
        c.drawText(textRenderer, empty ? "Add a friend…" : fitLeft(friendDraft + (friendFocus ? "|" : ""), w - 16), x + 8, y0 + 6, empty ? MUTED : TEXT, false);
        SettingsPanel.sectionHeader(c, textRenderer, x, y0 + 24, w, "Friends " + FriendStore.size());

        int top = y0 + 44;
        friendScroll = Math.max(0, Math.min(friendScroll, FriendStore.size() * ROW_H - (h - 44)));
        c.enableScissor(x, top, x + w, y0 + h);
        try {
            if (FriendStore.size() == 0) {
                c.drawText(textRenderer, "No friends yet.", x + 4, top + 4, MUTED, false);
            }
            for (int i = 0; i < FriendStore.size(); i++) {
                int y = top + i * ROW_H - friendScroll;
                if (y + ROW_H < top || y > y0 + h) {
                    continue;
                }
                String n = FriendStore.get(i);
                SkinPreview.requestLookup(n);
                UiDraw.row(c, x, y, w, ROW_H - 4, my >= top && inside(mx, my, x, y, w, ROW_H - 4), friendSel == i ? 1f : 0f);
                if (SkinPreview.ready(n.toLowerCase())) {
                    SkinPreview.drawHead(c, n.toLowerCase(), x + 5, y + 5, 16);
                } else {
                    UiDraw.roundRect(c, x + 5, y + 5, 16, 16, 5, 0x33FFFFFF);
                }
                c.drawText(textRenderer, fit(n, w - 50), x + 28, y + 9, TEXT, false);
                UiDraw.roundRect(c, x + w - 14, y + 10, 6, 6, 3, FriendStore.online(n) ? 0xFF22C55E : 0x40FFFFFF);
            }
        } finally {
            c.disableScissor();
        }

        int midX = x + w + 12;
        SkinPreview.requestOwn();
        String ownKey = ownSkinKey();
        if (SkinPreview.ready(ownKey)) {
            SkinPreview.drawHead(c, ownKey, midX, y0, 28);
        } else {
            UiDraw.roundRect(c, midX, y0, 28, 28, 6, 0x33FFFFFF);
        }
        c.drawText(textRenderer, FriendStore.ownName(), midX + 36, y0 + 5, TEXT, false);
        c.drawText(textRenderer, "That's you", midX + 36, y0 + 17, MUTED, false);
        c.drawText(textRenderer, "Type a name and press Enter to add.", midX, y0 + 44, MUTED, false);
        c.drawText(textRenderer, "Delete removes the picked friend.", midX, y0 + 56, MUTED, false);

        int fx = friendX();
        UiDraw.roundRect(c, fx, y0, FRIEND_W, h, 6, 0x24000000);
        if (friendSel < 0 || friendSel >= FriendStore.size()) {
            c.drawText(textRenderer, "Nobody picked", fx + 12, y0 + 12, MUTED, false);
            return;
        }
        String picked = FriendStore.get(friendSel);
        c.drawText(textRenderer, fit(picked, FRIEND_W - 24), fx + 12, y0 + 12, TEXT, false);
        c.drawText(textRenderer, FriendStore.online(picked) ? "Online now" : "Offline", fx + 12, y0 + 24, MUTED, false);
        var live = onlinePlayerEntity(picked);
        if (live != null) { // in this world: the real player in 3D instead of the flat skin
            CosmeticPreview.spin(c, fx + FRIEND_W / 2, y0 + 220, 60, live);
        } else if (SkinPreview.ready(picked.toLowerCase())) {
            SkinPreview.drawBody(c, picked.toLowerCase(), fx + FRIEND_W / 2 - 40, y0 + 70, 5);
        }
        int by = y0 + h - 28;
        UiDraw.row(c, fx + 8, by, FRIEND_W - 16, 20, inside(mx, my, fx + 8, by, FRIEND_W - 16, 20), 0f);
        c.drawText(textRenderer, "Remove", fx + (FRIEND_W - textRenderer.getWidth("Remove")) / 2, by + 6, TEXT, false);
    }

    private void clickFriends(int mx, int my) {
        int x = contentX();
        int y0 = contentY();
        friendFocus = inside(mx, my, x, y0, FRIENDS_W, 20);
        int top = y0 + 44;
        if (inside(mx, my, x, top, FRIENDS_W, contentH() - 44)) {
            int i = (my - top + friendScroll) / ROW_H;
            if (i < FriendStore.size()) {
                friendSel = i;
            }
        } else if (inside(mx, my, friendX() + 8, y0 + contentH() - 28, FRIEND_W - 16, 20)) {
            removeFriend();
        }
    }

    private void removeFriend() {
        if (friendSel >= 0 && friendSel < FriendStore.size()) {
            FriendStore.remove(friendSel);
            friendSel = Math.min(friendSel, FriendStore.size() - 1);
        }
    }

    // ---- text helpers --------------------------------------------------------------------------------------

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private String fit(String text, int maxW) {
        return textRenderer.getWidth(text) <= maxW ? text
                : textRenderer.trimToWidth(text, Math.max(0, maxW - textRenderer.getWidth("…"))) + "…";
    }

    /** Keeps the end of a string visible (fields while typing). */
    private String fitLeft(String text, int maxW) {
        return textRenderer.getWidth(text) <= maxW ? text
                : "…" + textRenderer.trimToWidth(text, Math.max(0, maxW - textRenderer.getWidth("…")), true);
    }

    /** Text without its last character. */
    private static String chop(String t) {
        return t.isEmpty() ? t : t.substring(0, t.offsetByCodePoints(t.length(), -1));
    }

    // ---- input ---------------------------------------------------------------------------------------------

    public boolean handleClick(double rawX, double rawY, int button) {
        layoutWindow();
        int mx = lm(rawX);
        int my = lm(rawY);
        if (button == 1 && page == MODULES) { // right click stars a module
            Module m = moduleAt(mx, my);
            if (m != null) {
                toggleFavorite(m);
                return true;
            }
        }
        if (button >= 2) { // middle and side buttons can be set as keys; left and right work the menu
            return handleMouseKey(Keys.MOUSE + button);
        }
        if (button != 0) {
            return false;
        }
        commitText();
        keysPage.closed();
        keyCapture = null;
        capturingKeybind = null;
        searchFocus = false;
        friendFocus = false;

        if (inside(mx, my, ox + PW - 27, oy + 11, 18, 18)) {
            closeMenu();
            return true;
        }
        for (int i = 0; i < NAV.length; i++) {
            if (inside(mx, my, ox + 8, navY(i), SIDEBAR - 16, NAV_H - 4)) {
                open(NAV[i]);
                return true;
            }
        }
        if (inside(mx, my, ox + 8, oy + PH - 34, SIDEBAR - 16, 28)) {
            ModUpdater.click();
            return true;
        }
        switch (page) {
            case WARDROBE -> clickWardrobe(mx, my);
            case FRIENDS -> clickFriends(mx, my);
            case DESIGN -> designPage.click(mx, my);
            case SETTINGS -> settingsPage.click(mx, my);
            case PROFILES -> profilesPage().click(mx, my);
            case KEYS -> keysPage.click(mx, my);
            default -> clickModules(mx, my);
        }
        return true;
    }

    /** Whichever key is being set takes this mouse button. */
    private boolean handleMouseKey(int key) {
        if (keyCapture != null && keyCapture.keyboardOnly) {
            return true;
        }
        boolean waiting = keyCapture != null || capturingKeybind != null;
        return waiting ? handleKey(key) : page == SETTINGS ? settingsPage.key(key) : page == KEYS && keysPage.key(key);
    }

    private void open(Nav nav) {
        if (nav.page() == HUD_EDITOR) {
            client.setScreen(new HudLayoutScreen(this));
            return;
        }
        if (nav.page() == CLIPS) {
            client.setScreen(new ClipScreen(this));
            return;
        }
        page = nav.page();
        storeTab = nav.store() ? 1 : 0;
        if (nav.store()) {
            Shards.refresh(true);
        }
        rebuild();
    }

    private void clickWardrobe(int mx, int my) {
        int y = oy + 11;
        int chipW = shardChipW();
        if (inside(mx, my, ox + PW - 35 - chipW, y, chipW, 18)) {
            storeTab = 2;
            Shards.refresh(true);
            return;
        }
        if (storeTab == 0) {
            wardrobe.click(mx, my, ox + SIDEBAR - 2, contentY() - 4, PW - SIDEBAR + 2, contentH() + 12);
            return;
        }
        for (int i = 0; i < STORE_TABS.length; i++) {
            if (inside(mx, my, storeTabX(i), y, 58, 18)) {
                storeTab = i + 1;
                Shards.refresh(true);
                return;
            }
        }
        shop.click(mx, my, contentX(), contentY(), contentW(), contentH() - 8, storeTab);
        Cosmetics.Item buy = shop.takeBuyRequest();
        if (buy != null) {
            storeTab = 0;
            wardrobe.openBuy(buy);
        }
    }

    private Module moduleAt(int mx, int my) {
        if (!inside(mx, my, contentX(), contentY(), LIST_W - 8, contentH())) {
            return null;
        }
        int y = my - contentY() + Math.round(listShown);
        for (Row r : rows) {
            if (r.module() != null && y >= r.y() && y < r.y() + ROW_H - 4) {
                return r.module();
            }
        }
        return null;
    }

    private void clickModules(int mx, int my) {
        int hy = oy + 10;
        if (inside(mx, my, contentX(), hy, 126, 20)) {
            searchFocus = true;
            return;
        }
        int[][] chips = chips();
        for (int i = 0; i < chips.length; i++) {
            if (inside(mx, my, chips[i][0], hy + 1, chips[i][1], 18)) {
                debugFilter(i);
                listShown = 0;
                return;
            }
        }
        Module m = moduleAt(mx, my);
        if (m != null) {
            int toggleX = contentX() + LIST_W - 8 - 38;
            if (mx >= toggleX && !settingsOnly(m)) {
                m.toggle();
                AeroClient.CONFIG.save();
                Notifications.toggled(m);
            } else if (mx >= toggleX - 14 && mx < toggleX) {
                toggleFavorite(m);
            } else {
                select(m);
            }
            return;
        }
        for (int i = 0; i < FOOT.length; i++) {
            int[] r = footButton(i);
            if (inside(mx, my, r[0], footY(), r[1], 19)) {
                if (i == 0 && selected != null) {
                    resetModule(selected);
                    AeroClient.CONFIG.save();
                } else if (i == 1) {
                    client.setScreen(new HudLayoutScreen(this));
                } else if (i == 2) {
                    closeMenu();
                }
                return;
            }
        }
        if (selected != null && inside(mx, my, paneX(), contentY(), paneW(), paneH())) {
            cx = mx;
            cy = my;
            walkPane();
            if (handled) {
                handled = false; // the next draw walks the same rows
                AeroClient.CONFIG.save();
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return handleClick(click.x(), click.y(), click.button());
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        layoutWindow();
        int x = lm(click.x());
        if (page == WARDROBE && storeTab == 0) {
            return wardrobe.drag(deltaX / s);
        }
        if (page == DESIGN) {
            return designPage.drag(x);
        }
        if (hueDrag != null) {
            applyHue(hueDrag, x);
        } else if (sliderDrag != null) {
            applySlider(sliderDrag, x);
        }
        return hueDrag != null || sliderDrag != null;
    }

    @Override
    public boolean mouseReleased(Click click) {
        wardrobe.release();
        designPage.release();
        if (hueDrag != null || sliderDrag != null) {
            hueDrag = null;
            sliderDrag = null;
            AeroClient.CONFIG.save();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double rawX, double rawY, double horizontalAmount, double verticalAmount) {
        layoutWindow();
        int x = lm(rawX);
        int y = lm(rawY);
        int step = (int) Math.round(verticalAmount * ROW_H);
        switch (page) { // every position is clamped when drawn
            case WARDROBE -> {
                if (storeTab == 0) {
                    wardrobe.scroll(x, y, verticalAmount);
                } else {
                    shop.scroll(verticalAmount);
                }
            }
            case FRIENDS -> friendScroll -= step;
            case DESIGN -> designPage.scroll(verticalAmount);
            case SETTINGS -> settingsPage.scroll(verticalAmount);
            case PROFILES -> profilesPage().scroll(verticalAmount);
            case KEYS -> keysPage.scroll(verticalAmount);
            default -> {
                if (x >= paneX() - 4) {
                    paneScroll -= step;
                } else {
                    listScroll -= step;
                }
            }
        }
        return true;
    }

    public boolean handleKey(int key) {
        boolean esc = key == GLFW.GLFW_KEY_ESCAPE;
        boolean back = key == GLFW.GLFW_KEY_BACKSPACE;
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (keyCapture != null) {
            if (!esc) {
                keyCapture.intSet.set(back ? -1 : key);
                AeroClient.CONFIG.save();
            }
            keyCapture = null;
            keySetAt = System.nanoTime();
            return true;
        }
        if (capturingKeybind != null) {
            capturingKeybind.style().toggleKey = esc || back ? -1 : key;
            AeroClient.CONFIG.save();
            capturingKeybind = null;
            keySetAt = System.nanoTime();
            return true;
        }
        if (focusedText != null) {
            if (back) {
                textDraft = chop(textDraft);
            } else if (enter) {
                commitText();
            } else if (esc) {
                focusedText = null;
            }
            return true;
        }
        if (page == SETTINGS && settingsPage.key(key) || page == KEYS && keysPage.key(key) || page == PROFILES && profilesPage().key(key)) {
            return true;
        }
        boolean closet = page == WARDROBE && storeTab == 0;
        if (closet && wardrobe.searchFocus && (back || esc)) {
            if (back) {
                wardrobe.search = chop(wardrobe.search);
            } else {
                wardrobe.searchFocus = false;
            }
            return true;
        }
        if (closet && wardrobe.publishFocus && (back || enter || esc)) {
            if (back) {
                wardrobe.publishName = chop(wardrobe.publishName);
            } else if (enter) {
                wardrobe.submitPublish();
            } else {
                wardrobe.publishFocus = false;
            }
            return true;
        }
        if (page == FRIENDS && friendFocus && (back || enter || esc)) {
            if (back) {
                friendDraft = chop(friendDraft);
            } else if (esc) {
                friendFocus = false;
            } else if (FriendStore.add(friendDraft)) {
                friendDraft = "";
                friendSel = FriendStore.size() - 1;
            }
            return true;
        }
        if (page == FRIENDS && !friendFocus && key == GLFW.GLFW_KEY_DELETE) {
            removeFriend();
            return true;
        }
        if (page == MODULES && (searchFocus || !search.isEmpty()) && (back || esc)) {
            search = back ? chop(search) : "";
            searchFocus = back;
            listScroll = 0;
            rebuild();
            return true;
        }
        if (key == GLFW.GLFW_KEY_F && GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS) {
            page = MODULES;
            searchFocus = true;
            rebuild();
            return true;
        }
        if (esc) {
            closeMenu();
        }
        return esc;
    }

    public boolean handleChar(int cp) {
        if (cp < 32 || cp == 127 || keyCapture != null || capturingKeybind != null) {
            return false;
        }
        if (System.nanoTime() - keySetAt < 600_000_000L) {
            keySetAt = System.nanoTime(); // still held: its repeats follow
            return true;
        }
        String ch = Character.toString(cp);
        if (focusedText != null) {
            textDraft += ch;
            return true;
        }
        if (page == PROFILES) {
            return profilesPage().type(cp);
        }
        if (page == FRIENDS && friendFocus) {
            friendDraft += ch;
            return true;
        }
        if (page == WARDROBE && storeTab == 0) {
            if (wardrobe.publishFocus) {
                wardrobe.publishName += ch;
            } else { // typing in the wardrobe goes straight into its search
                wardrobe.searchFocus = true;
                wardrobe.search += ch;
            }
            return true;
        }
        if (page == MODULES && !(cp == ' ' && search.isEmpty())) { // start typing anywhere to search modules and settings
            searchFocus = true;
            debugSearch(search + ch);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return handleKey(input.key());
    }

    @Override
    public boolean charTyped(CharInput input) {
        return handleChar(input.codepoint());
    }

    private void closeMenu() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return pauseGame;
    }
}
