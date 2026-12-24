package dev.aero.client.ui;

import dev.aero.client.AeroClient;
import dev.aero.client.clip.Clips;
import dev.aero.client.clip.Library;
import dev.aero.client.clip.Player;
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
import org.lwjgl.system.MemoryUtil;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The clip library: all clips as cards; one opened plays, gets cut, renamed and shared; and which programs are heard. */
public class ClipScreen extends Screen {
    private static final long SECOND = 10_000_000L;
    private static final Identifier FRAME = Identifier.of("aero", "clip_frame");
    private static final int GAP = 8;

    private enum Side { GRID, CLIP, SOUND }

    /** A button of this frame; the list is made new with every picture, so what is seen is what is clicked. */
    private record Spot(String label, int x, int y, int w, int h, Runnable run) {}

    private final Screen parent;
    private final List<Spot> spots = new ArrayList<>();
    private Side side = Side.GRID;
    private List<Path> files = List.of();
    private final Map<Path, Library.Clip> clips = new HashMap<>();
    private final Map<Path, Identifier> thumbs = new HashMap<>();
    private int seen = -1;
    private int thumbCount;
    private int scroll;
    private int contentH;
    private String note = "";
    private boolean noteBad;
    private long noteAt;

    private Library.Clip open;
    private Player player;
    private NativeImageBackedTexture frame;
    private boolean shown;
    private long from;
    private long to;
    /** 1 = start handle, 2 = end handle, 3 = playhead, 4 = volume. */
    private int drag;
    private boolean resume;
    private String rename;
    private boolean sure;
    private volatile double busy = -1;
    private int barX;
    private int barW;
    private int volX;

    private List<String> programs;

    public ClipScreen(Screen parent) {
        super(Text.literal("Clips"));
        this.parent = parent;
    }

    /** Straight to the page with the programs. */
    public ClipScreen sound() {
        side = Side.SOUND;
        return this;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        shut();
        thumbs.values().forEach(client.getTextureManager()::destroyTexture);
        thumbs.clear();
        clips.clear();
        seen = -1;
        AeroClient.CONFIG.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void say(String text, boolean bad) {
        note = text;
        noteBad = bad;
        noteAt = System.currentTimeMillis();
    }

    // ---- loading ----------------------------------------------------------------------------------

    private void refresh() {
        seen = Clips.saved;
        files = Library.list();
        for (Path p : files) {
            if (!clips.containsKey(p)) {
                clips.put(p, null);
                Library.read(p, (c, wrong) -> {
                    if (c == null || client.currentScreen != this) {
                        return;
                    }
                    clips.put(p, c);
                    if (c.picture() != null) {
                        Identifier id = Identifier.of("aero", "clip_thumb_" + thumbCount++);
                        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aero clip", image(c.picture(), Library.THUMB_W, Library.THUMB_H)));
                        thumbs.put(p, id);
                    }
                });
            }
        }
    }

    private static NativeImage image(int[] px, int w, int h) {
        NativeImage i = new NativeImage(w, h, false);
        MemoryUtil.memIntBuffer(i.imageId(), px.length).put(px);
        return i;
    }

    private void show(Library.Clip c) {
        if (c.length() <= 0) {
            say("This file can't be played", true);
            return;
        }
        shut();
        side = Side.CLIP;
        open = c;
        from = 0;
        to = c.length();
        int h = Math.min(720, Math.min(c.h(), client.getWindow().getFramebufferHeight()));
        player = Library.play(c, Math.round(c.w() * (h / (float) c.h()) / 4f) * 4, h & ~1);
        player.play(true);
    }

    private void shut() {
        if (player != null) {
            player.close();
            player = null;
        }
        if (frame != null) {
            client.getTextureManager().destroyTexture(FRAME);
            frame = null;
        }
        shown = false;
        open = null;
        rename = null;
        sure = false;
        drag = 0;
    }

    private void back() {
        if (side == Side.GRID || side == Side.SOUND && parent != null && open == null && files.isEmpty()) {
            close();
            return;
        }
        shut();
        side = Side.GRID;
    }

    // ---- drawing ----------------------------------------------------------------------------------

    @Override
    public void render(DrawContext g, int mx, int my, float delta) {
        if (seen != Clips.saved) {
            refresh();
        }
        spots.clear();
        UiDraw.window(g, 6, 6, width - 12, height - 12);
        int x = 16;
        if (side != Side.GRID) {
            x += button(g, mx, my, x, 14, "<", this::back) + 6;
        }
        String title = side == Side.GRID ? "Clips" : side == Side.SOUND ? "What clips hear" : open.name();
        int right = width - 16 - 20;
        button(g, mx, my, right, 14, 20, "x", UiDraw.MUTED, this::close);
        if (side == Side.GRID) {
            right -= 6 + width("Folder");
            button(g, mx, my, right, 14, "Folder", () -> Library.show(null));
            right -= 6 + width("Sound");
            button(g, mx, my, right, 14, "Sound", () -> {
                side = Side.SOUND;
                programs = null;
            });
        }
        g.drawText(textRenderer, textRenderer.trimToWidth(title, Math.max(20, right - x - 12)), x + 2, 20, UiDraw.TEXT, false);
        switch (side) {
            case GRID -> grid(g, mx, my);
            case CLIP -> clip(g, mx, my);
            case SOUND -> programs(g, mx, my);
        }
        if (!note.isEmpty() && System.currentTimeMillis() - noteAt < 3500) {
            int w = textRenderer.getWidth(note) + 20;
            int nx = (width - w) / 2;
            UiDraw.roundRect(g, nx, 40, w, 20, 10, 0xF00B0C10);
            UiDraw.roundBorder(g, nx, 40, w, 20, 10, noteBad ? 0xFFEF4444 : 0xFF22C55E);
            g.drawText(textRenderer, note, nx + 10, 46, UiDraw.TEXT, false);
        }
    }

    private int width(String label) {
        return textRenderer.getWidth(label) + 16;
    }

    private int button(DrawContext g, int mx, int my, int x, int y, String label, Runnable run) {
        return button(g, mx, my, x, y, width(label), label, UiDraw.MUTED, run);
    }

    private int button(DrawContext g, int mx, int my, int x, int y, int w, String label, int color, Runnable run) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 20;
        UiDraw.pill(g, x, y, w, 20, hover);
        g.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label) + 1) / 2, y + 6, hover ? UiDraw.TEXT : color, false);
        spots.add(new Spot(label, x, y, w, 20, run));
        return w;
    }

    private void center(DrawContext g, String text, int y, int color) {
        g.drawText(textRenderer, text, (width - textRenderer.getWidth(text)) / 2, y, color, false);
    }

    private void grid(DrawContext g, int mx, int my) {
        var c = AeroClient.CONFIG;
        if (files.isEmpty()) {
            String key = dev.aero.client.Keys.label(c.clipKey);
            center(g, "No clips yet", height / 2 - 12, UiDraw.TEXT);
            center(g, !Clips.error.isEmpty() ? Clips.error : c.clips ? "Press " + key + " in the game to save the last " + c.clipSeconds + " seconds"
                    : "Switch on the module Clips, then press " + key + " in the game", height / 2 + 2, UiDraw.MUTED);
            return;
        }
        int left = 16;
        int top = 42;
        int bottom = height - 14;
        int full = width - 32 - 6;
        int cols = Math.max(1, (full + GAP) / (150 + GAP));
        int cw = (full - (cols - 1) * GAP) / cols;
        int th = cw * 9 / 16;
        int ch = th + 30;
        contentH = (files.size() + cols - 1) / cols * (ch + GAP) - GAP;
        scroll = Math.clamp(scroll, 0, Math.max(0, contentH - (bottom - top)));
        g.enableScissor(left - 2, top, width - 12, bottom);
        for (int i = 0; i < files.size(); i++) {
            int x = left + i % cols * (cw + GAP);
            int y = top + i / cols * (ch + GAP) - scroll;
            if (y > bottom || y + ch < top) {
                continue;
            }
            Path p = files.get(i);
            Library.Clip clip = clips.get(p);
            boolean hover = my >= top && my < bottom && mx >= x && mx < x + cw && my >= y && my < y + ch;
            UiDraw.roundRect(g, x, y, cw, ch, 8, hover ? UiDraw.HOVER_FILL : UiDraw.LIFT);
            Identifier id = thumbs.get(p);
            if (id != null) {
                g.drawTexture(RenderPipelines.GUI_TEXTURED, id, x + 2, y + 2, 0f, 0f, cw - 4, th - 2, cw - 4, th - 2);
            } else {
                g.fill(x + 2, y + 2, x + cw - 2, y + th, 0x60000000);
            }
            if (clip == null) {
                g.drawText(textRenderer, "...", x + 8, y + th + 5, UiDraw.MUTED, false);
                continue;
            }
            if (clip.length() > 0) {
                String time = time(clip.length());
                int tw = textRenderer.getWidth(time) + 8;
                UiDraw.roundRect(g, x + cw - tw - 5, y + th - 16, tw, 13, 5, 0xC0000000);
                g.drawText(textRenderer, time, x + cw - tw - 1, y + th - 13, 0xFFFFFFFF, false);
            }
            g.drawText(textRenderer, textRenderer.trimToWidth(clip.name(), cw - 12), x + 6, y + th + 5, UiDraw.TEXT, false);
            String under = size(clip.bytes()) + "  " + new SimpleDateFormat("dd.MM. HH:mm").format(new Date(clip.modified()));
            g.drawText(textRenderer, textRenderer.trimToWidth(under, cw - 12), x + 6, y + th + 17, UiDraw.MUTED, false);
            int cy = Math.max(y, top);
            spots.add(new Spot(clip.name(), x, cy, cw, Math.min(y + ch, bottom) - cy, () -> show(clip)));
        }
        g.disableScissor();
        UiDraw.scrollbar(g, width - 14, top, bottom - top, scroll, contentH, bottom - top);
    }

    private void clip(DrawContext g, int mx, int my) {
        int[] px = player.take();
        if (px != null) {
            if (frame == null) {
                frame = new NativeImageBackedTexture(() -> "aero clip", image(px, player.w, player.h));
                client.getTextureManager().registerTexture(FRAME, frame);
            } else {
                MemoryUtil.memIntBuffer(frame.getImage().imageId(), px.length).put(px);
                frame.upload();
            }
            shown = true;
        }
        int bottom = height - 16;
        int row2 = bottom - 20;
        int row1 = row2 - 26;
        int bar = row1 - 22;
        int top = 40;
        int room = bar - 8 - top;
        int vw = Math.min(width - 32, room * player.w / player.h);
        int vh = vw * player.h / player.w;
        int vx = (width - vw) / 2;
        int vy = top + (room - vh) / 2;
        g.fill(vx, vy, vx + vw, vy + vh, 0xFF000000);
        if (shown) {
            g.drawTexture(RenderPipelines.GUI_TEXTURED, FRAME, vx, vy, 0f, 0f, vw, vh, vw, vh);
        }
        if (player.error() != null) {
            center(g, player.error(), vy + vh / 2, 0xFFFF8080);
        }
        spots.add(new Spot("video", vx, vy, vw, vh, () -> player.play(!player.playing())));

        // the bar: what stays is bright, what gets cut off is dark
        barX = 24;
        barW = width - 48;
        int a = at(from);
        int b = at(to);
        UiDraw.roundRect(g, barX, bar + 3, barW, 8, 4, 0x55000000);
        UiDraw.roundRect(g, a, bar + 3, Math.max(4, b - a), 8, 4, UiDraw.withAlpha(UiDraw.accent(), 0x99));
        handle(g, a, bar, mx, my, 1);
        handle(g, b, bar, mx, my, 2);
        int head = at(Math.clamp(player.at(), 0, open.length()));
        g.fill(head - 1, bar - 1, head + 1, bar + 15, 0xFFFFFFFF);

        int x = 16;
        x += button(g, mx, my, x, row1, 46, player.playing() ? "Pause" : "Play", UiDraw.TEXT, () -> player.play(!player.playing())) + 6;
        String time = time(player.at()) + " / " + time(open.length());
        g.drawText(textRenderer, time, x + 2, row1 + 6, UiDraw.SOFT, false);
        x += textRenderer.getWidth("00:00 / 00:00") + 14;
        g.drawText(textRenderer, "Volume", x, row1 + 6, UiDraw.MUTED, false);
        volX = x + textRenderer.getWidth("Volume") + 8;
        UiDraw.slider(g, volX, row1 + 7, 60, AeroClient.CONFIG.clipVolume);
        boolean part = from > 0 || to < open.length();
        String keeps = part ? "Keeps " + tenths(to - from) + " s" : "Drag the ends of the bar to cut";
        g.drawText(textRenderer, keeps, width - 18 - textRenderer.getWidth(keeps), row1 + 6, part ? UiDraw.TEXT : UiDraw.MUTED, false);

        x = 16;
        if (busy >= 0) {
            int w = width - 32;
            UiDraw.roundRect(g, x, row2 + 7, w, 6, 3, 0x55000000);
            UiDraw.roundRect(g, x, row2 + 7, Math.max(6, (int) (w * Math.min(1, busy))), 6, 3, UiDraw.accent());
            return;
        }
        if (rename != null) {
            UiDraw.field(g, x, row2, width - 32 - 116, 20, true);
            String s = rename;
            while (!s.isEmpty() && textRenderer.getWidth(s) > width - 32 - 116 - 20) {
                s = s.substring(1);
            }
            g.drawText(textRenderer, s + (System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), x + 8, row2 + 6, UiDraw.TEXT, false);
            button(g, mx, my, width - 126, row2, 52, "Save", UiDraw.TEXT, this::renamed);
            button(g, mx, my, width - 68, row2, 52, "Cancel", UiDraw.MUTED, () -> rename = null);
            return;
        }
        x += button(g, mx, my, x, row2, width("Save cut"), "Save cut", part ? UiDraw.TEXT : 0xFF5A606B, () -> {
            if (part) {
                make(false);
            } else {
                say("Drag the ends of the bar first", true);
            }
        }) + 6;
        x += button(g, mx, my, x, row2, "Copy", () -> {
            boolean ok = Library.copy(open.file());
            say(ok ? "Copied, paste it with Ctrl+V" : "The clipboard is busy, try again", !ok);
        }) + 6;
        x += button(g, mx, my, x, row2, "Copy under 10 MB", () -> make(true)) + 6;
        x += button(g, mx, my, x, row2, "Show file", () -> Library.show(open.file())) + 6;
        x += button(g, mx, my, x, row2, "Rename", () -> {
            rename = open.name();
            sure = false;
        }) + 6;
        String delete = sure ? "Really delete?" : "Delete";
        button(g, mx, my, x, row2, width(delete), delete, sure ? 0xFFFF7070 : UiDraw.MUTED, () -> {
            if (!sure) {
                sure = true;
                return;
            }
            Library.Clip gone = open;
            back();
            Library.delete(gone, (v, wrong) -> {
                say(wrong == null ? "Moved to the recycle bin" : "Not deleted: " + wrong, wrong != null);
                refresh();
            });
        });
    }

    private void handle(DrawContext g, int x, int bar, int mx, int my, int which) {
        boolean hot = drag == which || drag == 0 && Math.abs(mx - x) < 6 && my >= bar - 3 && my < bar + 18;
        UiDraw.roundRect(g, x - 3, bar - 2, 6, 18, 3, hot ? 0xFFFFFFFF : UiDraw.accent());
    }

    private int at(long time) {
        return barX + (int) (barW * time / Math.max(1, open.length()));
    }

    private void programs(DrawContext g, int mx, int my) {
        if (programs == null) {
            programs = List.of("spotify.exe", "discord.exe");
            Thread t = new Thread(() -> {
                List<String> all = Clips.programs();
                client.execute(() -> programs = all);
            }, "Aero clip programs list");
            t.setDaemon(true);
            t.start();
        }
        var c = AeroClient.CONFIG;
        int x = 24;
        int y = 46;
        g.drawText(textRenderer, "Clips always hear the game. Choose what else they hear:", x, y, UiDraw.SOFT, false);
        y += 16;
        int w = width - 48;
        for (String m : new String[]{"Whole PC", "None"}) {
            boolean on = m.equals(c.clipSound);
            y = row(g, mx, my, x, y, w, m.equals("None") ? "No sound at all" : "The whole PC", on, false, () -> c.clipSound = on ? "Game" : m);
        }
        y += 6;
        boolean whole = !"Game".equals(c.clipSound);
        for (String p : programs) {
            if (y + 22 > height - 32) {
                break;
            }
            boolean on = Clips.app(p);
            y = row(g, mx, my, x, y, w, Clips.title(p), on, whole, () -> Clips.app(p, !on));
        }
        String hint = !Clips.soundError.isEmpty() ? "Sound: " + Clips.soundError
                : "More programs show up here while they play. Your microphone is never recorded.";
        g.drawText(textRenderer, textRenderer.trimToWidth(hint, w), x, height - 26, UiDraw.MUTED, false);
    }

    private int row(DrawContext g, int mx, int my, int x, int y, int w, String label, boolean on, boolean dim, Runnable run) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 20;
        UiDraw.roundRect(g, x, y, w, 20, 7, hover ? UiDraw.HOVER_FILL : UiDraw.LIFT);
        g.drawText(textRenderer, label, x + 10, y + 6, dim ? 0xFF6A707B : UiDraw.TEXT, false);
        UiDraw.toggle(g, x + w - 34, y + 3, on && !dim);
        spots.add(new Spot(label, x, y, w, 20, run));
        return y + 23;
    }

    private static String time(long t) {
        long s = t / SECOND;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private static String tenths(long t) {
        return String.format(Locale.ROOT, "%.1f", t / (double) SECOND);
    }

    private static String size(long bytes) {
        return bytes < 1_000_000 ? bytes / 1000 + " KB" : String.format(Locale.ROOT, bytes < 10_000_000 ? "%.1f MB" : "%.0f MB", bytes / 1e6);
    }

    // ---- actions ----------------------------------------------------------------------------------

    private void make(boolean small) {
        Library.Clip c = open;
        player.play(false);
        busy = 0;
        Library.cut(c, from, to, small, p -> busy = p, (file, wrong) -> {
            busy = -1;
            if (wrong != null) {
                say("Didn't work: " + wrong, true);
                return;
            }
            Clips.saved++;
            boolean copied = small && Library.copy(file);
            say(copied ? "Small clip copied, paste it with Ctrl+V" : "Saved as " + file.getFileName(), false);
        });
    }

    private void renamed() {
        String name = rename;
        Library.Clip c = open;
        rename = null;
        if (name == null || name.isBlank()) {
            return;
        }
        shut(); // Windows does not rename a file that is being played
        side = Side.GRID;
        // the player lets go of the file within a moment
        java.util.concurrent.CompletableFuture.delayedExecutor(250, java.util.concurrent.TimeUnit.MILLISECONDS).execute(() ->
                Library.rename(c, name, (file, wrong) -> {
                    say(wrong == null ? "Renamed" : "Not renamed: " + wrong, wrong != null);
                    refresh();
                }));
    }

    // ---- input ------------------------------------------------------------------------------------

    private long timeAt(double mx) {
        return Math.clamp((long) ((mx - barX) / Math.max(1, barW) * open.length()), 0, open.length());
    }

    private void dragged(double mx) {
        long t = timeAt(mx);
        long least = Math.min(SECOND / 2, open.length());
        if (drag == 1) {
            from = Math.clamp(t, 0, to - least);
            player.seek(from);
        } else if (drag == 2) {
            to = Math.clamp(t, from + least, open.length());
            player.seek(Math.max(from, to - SECOND / 20));
        } else if (drag == 3) {
            player.seek(t);
        } else if (drag == 4) {
            AeroClient.CONFIG.clipVolume = (float) Math.clamp((mx - volX) / 60, 0, 1);
            player.volume(AeroClient.CONFIG.clipVolume);
        }
        player.range(from, to);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        if (side == Side.CLIP && busy < 0) {
            int row1 = height - 16 - 46;
            int bar = row1 - 22;
            if (my >= bar - 4 && my < bar + 18 && mx > barX - 8 && mx < barX + barW + 8) {
                double a = Math.abs(mx - at(from));
                double b = Math.abs(mx - at(to));
                drag = Math.min(a, b) > 6 ? 3 : a < b ? 1 : 2;
            } else if (my >= row1 && my < row1 + 20 && mx >= volX - 4 && mx < volX + 66) {
                drag = 4;
            }
            if (drag != 0) {
                resume = player.playing() && drag != 4;
                if (resume) {
                    player.play(false);
                }
                dragged(mx);
                return true;
            }
        }
        boolean wasSure = sure;
        for (Spot s : List.copyOf(spots)) {
            if (mx >= s.x && mx < s.x + s.w && my >= s.y && my < s.y + s.h) {
                s.run.run();
                break;
            }
        }
        if (wasSure) {
            sure = false;
        }
        return true;
    }

    /** For the test run: the middle of the button with this label (or "bar50" for half of the bar), in GUI pixels. */
    public int[] debugSpot(String label) {
        for (Spot s : spots) {
            if (s.label.equals(label)) {
                return new int[]{s.x + s.w / 2, s.y + s.h / 2};
            }
        }
        return label.startsWith("bar") ? new int[]{barX + barW * Integer.parseInt(label.substring(3)) / 100, height - 16 - 46 - 22 + 7} : null;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag != 0 && open != null) {
            dragged(click.x());
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag != 0 && resume && player != null) {
            player.play(true);
        }
        drag = 0;
        resume = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (side == Side.GRID) {
            scroll -= (int) (dy * 30);
        } else if (side == Side.CLIP) {
            player.seek(Math.clamp(player.at() + (long) (dy * SECOND), 0, open.length()));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        int k = in.key();
        if (rename != null) {
            if (k == GLFW.GLFW_KEY_ESCAPE) {
                rename = null;
            } else if (in.isEnter()) {
                renamed();
            } else if (k == GLFW.GLFW_KEY_BACKSPACE && !rename.isEmpty()) {
                rename = rename.substring(0, rename.offsetByCodePoints(rename.length(), -1));
            } else if (in.isPaste()) {
                rename += client.keyboard.getClipboard().replaceAll("\\R", " ");
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_ESCAPE) {
            back();
        } else if (side == Side.CLIP) {
            switch (k) {
                case GLFW.GLFW_KEY_SPACE -> player.play(!player.playing());
                case GLFW.GLFW_KEY_LEFT -> player.seek(Math.max(0, player.at() - 2 * SECOND));
                case GLFW.GLFW_KEY_RIGHT -> player.seek(Math.min(open.length(), player.at() + 2 * SECOND));
                default -> { }
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput in) {
        if (rename != null && in.isValidChar() && rename.length() < 80) {
            rename += in.asString();
        }
        return true;
    }
}
