package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.Browser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** A web page inside the game: address bar on top, the page below, mouse and keys go to the page. */
public class BrowserScreen extends Screen {
    private static final Identifier PAGE = Identifier.of("aero", "browser_page");
    private static NativeImageBackedTexture page;

    private final Screen parent;
    private String draft;
    private boolean addressFocus;
    private boolean addressSelected;
    private int held;
    private boolean started;
    private int lastX = -1;
    private int lastY = -1;

    public BrowserScreen(Screen parent) {
        super(Text.literal("Browser"));
        this.parent = parent;
    }

    private int px() {
        return 14;
    }

    private int py() {
        return 40;
    }

    private int pw() {
        return width - 28;
    }

    private int ph() {
        return height - 54;
    }

    @Override
    protected void init() {
        super.init();
        int s = client.getWindow().getScaleFactor();
        Browser.resize(pw() * s, ph() * s);
        if (!started) { // init also runs on every window resize
            started = true;
            Browser.start(AeroClient.CONFIG.browserHome);
        }
    }

    @Override
    public void removed() {
        if (AeroClient.CONFIG.browserKeep) {
            Browser.pause();
            return;
        }
        Browser.stopSoon();
        if (page != null) {
            client.getTextureManager().destroyTexture(PAGE);
            page = null;
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void takeFrame() {
        NativeImage img = Browser.takeFrame();
        if (img == null) {
            return;
        }
        if (page != null && page.getImage() != null && page.getImage().getWidth() == img.getWidth()
                && page.getImage().getHeight() == img.getHeight()) {
            page.setImage(img);
            page.upload();
        } else {
            page = new NativeImageBackedTexture(() -> "aero browser", img);
            client.getTextureManager().registerTexture(PAGE, page);
        }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        takeFrame();
        UiDraw.window(g, 6, 6, width - 12, height - 12);
        button(g, mouseX, mouseY, 14, "<");
        button(g, mouseX, mouseY, 38, ">");
        button(g, mouseX, mouseY, 62, "Reload", 46);
        button(g, mouseX, mouseY, width - 34, "x");
        int ax = 112;
        int aw = width - 34 - 6 - ax;
        UiDraw.field(g, ax, 14, aw, 20, addressFocus);
        String shown = addressFocus ? draft : Browser.url;
        boolean cursor = addressFocus && !addressSelected && System.currentTimeMillis() / 500 % 2 == 0;
        String cut = addressFocus ? tail(shown, aw - 20) : textRenderer.trimToWidth(shown, aw - 16);
        if (addressSelected) {
            g.fill(ax + 7, 18, ax + 9 + textRenderer.getWidth(cut), 30, UiDraw.withAlpha(UiDraw.accent(), 0x88));
        }
        g.drawText(textRenderer, Text.literal(cut + (cursor ? "|" : "")), ax + 8, 20, addressFocus ? UiDraw.TEXT : UiDraw.MUTED, false);

        String status = Browser.status;
        if (page != null && status.isEmpty()) {
            g.drawTexture(RenderPipelines.GUI_TEXTURED, PAGE, px(), py(), 0f, 0f, pw(), ph(), pw(), ph());
        } else {
            g.fill(px(), py(), px() + pw(), py() + ph(), 0xFF101218);
            g.drawCenteredTextWithShadow(textRenderer, status.isEmpty() ? "Loading…" : status, width / 2, height / 2, UiDraw.TEXT);
        }
        int x = pageX(mouseX());
        int y = pageY(mouseY());
        if ((x != lastX || y != lastY) && (held != 0 || inPage(mouseX, mouseY))) {
            lastX = x;
            lastY = y;
            Browser.mouse("mouseMoved", x, y, -1, held, 0, 0);
        }
    }

    /** The end of the text that still fits. */
    private String tail(String s, int w) {
        while (!s.isEmpty() && textRenderer.getWidth(s) > w) {
            s = s.substring(1);
        }
        return s;
    }

    private void button(DrawContext g, int mx, int my, int x, String label) {
        button(g, mx, my, x, label, 20);
    }

    private void button(DrawContext g, int mx, int my, int x, String label, int w) {
        boolean hover = over(mx, my, x, w);
        UiDraw.pill(g, x, 14, w, 20, hover);
        g.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label) + 1) / 2, 20, hover ? UiDraw.TEXT : UiDraw.MUTED, false);
    }

    private static boolean over(double mx, double my, int x, int w) {
        return mx >= x && mx < x + w && my >= 14 && my < 34;
    }

    private boolean inPage(double mx, double my) {
        return mx >= px() && my >= py() && mx < px() + pw() && my < py() + ph();
    }

    /** The mouse with its full precision; render() only gets whole GUI pixels. */
    private double mouseX() {
        return client.mouse.getX() * width / Math.max(1, client.getWindow().getWidth());
    }

    private double mouseY() {
        return client.mouse.getY() * height / Math.max(1, client.getWindow().getHeight());
    }

    private int pageX(double mx) {
        return (int) Math.round((mx - px()) * client.getWindow().getScaleFactor());
    }

    private int pageY(double my) {
        return (int) Math.round((my - py()) * client.getWindow().getScaleFactor());
    }

    // ---- input ---------------------------------------------------------------------------------------------

    private static int mods(int glfw) {
        return ((glfw & GLFW.GLFW_MOD_ALT) != 0 ? 1 : 0) | ((glfw & GLFW.GLFW_MOD_CONTROL) != 0 ? 2 : 0)
                | ((glfw & GLFW.GLFW_MOD_SUPER) != 0 ? 4 : 0) | ((glfw & GLFW.GLFW_MOD_SHIFT) != 0 ? 8 : 0);
    }

    private static int bit(int button) {
        return button == 0 ? 1 : button == 1 ? 2 : button == 2 ? 4 : 0;
    }

    private void focusAddress() {
        addressFocus = true;
        addressSelected = true;
        draft = Browser.url.equals("about:blank") ? "" : Browser.url;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        addressFocus = false;
        if (over(mx, my, 14, 20) || click.button() == GLFW.GLFW_MOUSE_BUTTON_4) {
            Browser.back();
        } else if (over(mx, my, 38, 20) || click.button() == GLFW.GLFW_MOUSE_BUTTON_5) {
            Browser.forward();
        } else if (over(mx, my, 62, 46)) {
            Browser.reload();
        } else if (over(mx, my, width - 34, 20)) {
            close();
        } else if (over(mx, my, 112, width - 152)) {
            focusAddress();
        } else if (inPage(mx, my) && click.button() <= 2) {
            held |= bit(click.button());
            Browser.mouse("mousePressed", pageX(mx), pageY(my), click.button(), held, doubled ? 2 : 1, mods(click.modifiers()));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if ((held & bit(click.button())) != 0) {
            held &= ~bit(click.button());
            Browser.mouse("mouseReleased", pageX(click.x()), pageY(click.y()), click.button(), held, 1, mods(click.modifiers()));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (inPage(mx, my)) {
            Browser.wheel(pageX(mx), pageY(my), -dx * 100, -dy * 100);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (in.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (addressFocus) {
                addressFocus = false;
            } else {
                close();
            }
            return true;
        }
        if (in.hasCtrl() && in.key() == GLFW.GLFW_KEY_L) {
            focusAddress();
            return true;
        }
        if (addressFocus) {
            addressKey(in);
            return true;
        }
        if (in.key() == GLFW.GLFW_KEY_F5) {
            Browser.reload();
        } else if (in.isPaste()) {
            Browser.text(client.keyboard.getClipboard(), false);
        } else if (in.isCopy() || in.isCut()) {
            boolean cut = in.isCut();
            Browser.run("(function(){var a=document.activeElement;return a&&a.selectionStart!=null&&a.value!=null"
                    + "?a.value.substring(a.selectionStart,a.selectionEnd):String(getSelection())})()", s -> {
                if (!s.isEmpty()) {
                    MinecraftClient.getInstance().execute(() -> MinecraftClient.getInstance().keyboard.setClipboard(s));
                    if (cut) {
                        Browser.key(true, 46, "Delete", 0, "delete");
                    }
                }
            });
        } else {
            sendKey(in, true);
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyInput in) {
        if (!addressFocus) {
            sendKey(in, false);
        }
        return true;
    }

    private void addressKey(KeyInput in) {
        if (in.isEnter()) {
            addressFocus = false;
            Browser.go(draft);
        } else if (in.key() == GLFW.GLFW_KEY_BACKSPACE) {
            draft = addressSelected || draft.isEmpty() ? "" : draft.substring(0, draft.length() - 1);
            addressSelected = false;
        } else if (in.isSelectAll()) {
            addressSelected = true;
        } else if (in.isCopy()) {
            client.keyboard.setClipboard(draft);
        } else if (in.isPaste()) {
            draft = (addressSelected ? "" : draft) + client.keyboard.getClipboard().replaceAll("\\s*\\R\\s*", " ").trim();
            addressSelected = false;
        }
    }

    @Override
    public boolean charTyped(CharInput in) {
        if (!in.isValidChar()) {
            return false;
        }
        if (addressFocus) {
            draft = (addressSelected ? "" : draft) + in.asString();
            addressSelected = false;
        } else {
            Browser.text(in.asString(), true);
        }
        return true;
    }

    private static void sendKey(KeyInput in, boolean down) {
        int k = in.key();
        int vk;
        String name;
        if (k >= GLFW.GLFW_KEY_A && k <= GLFW.GLFW_KEY_Z || k >= GLFW.GLFW_KEY_0 && k <= GLFW.GLFW_KEY_9) {
            vk = k;
            name = String.valueOf((char) k).toLowerCase(java.util.Locale.ROOT);
        } else if (k >= GLFW.GLFW_KEY_F1 && k <= GLFW.GLFW_KEY_F12) {
            vk = 112 + k - GLFW.GLFW_KEY_F1;
            name = "F" + (k - GLFW.GLFW_KEY_F1 + 1);
        } else {
            Object[] m = switch (k) {
                case GLFW.GLFW_KEY_BACKSPACE -> new Object[]{8, "Backspace"};
                case GLFW.GLFW_KEY_TAB -> new Object[]{9, "Tab"};
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> new Object[]{13, "Enter"};
                case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> new Object[]{16, "Shift"};
                case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> new Object[]{17, "Control"};
                case GLFW.GLFW_KEY_SPACE -> new Object[]{32, " "};
                case GLFW.GLFW_KEY_PAGE_UP -> new Object[]{33, "PageUp"};
                case GLFW.GLFW_KEY_PAGE_DOWN -> new Object[]{34, "PageDown"};
                case GLFW.GLFW_KEY_END -> new Object[]{35, "End"};
                case GLFW.GLFW_KEY_HOME -> new Object[]{36, "Home"};
                case GLFW.GLFW_KEY_LEFT -> new Object[]{37, "ArrowLeft"};
                case GLFW.GLFW_KEY_UP -> new Object[]{38, "ArrowUp"};
                case GLFW.GLFW_KEY_RIGHT -> new Object[]{39, "ArrowRight"};
                case GLFW.GLFW_KEY_DOWN -> new Object[]{40, "ArrowDown"};
                case GLFW.GLFW_KEY_DELETE -> new Object[]{46, "Delete"};
                default -> null;
            };
            if (m == null) {
                return; // printable keys arrive as text anyway
            }
            vk = (Integer) m[0];
            name = (String) m[1];
        }
        Browser.key(down, vk, name, mods(in.modifiers()), in.isSelectAll() ? "selectAll" : null);
    }
}
