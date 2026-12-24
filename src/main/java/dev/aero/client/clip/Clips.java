package dev.aero.client.clip;

import dev.aero.client.AeroClient;
import dev.aero.client.Keys;
import dev.aero.client.config.ClientConfig;
import dev.aero.client.ui.BrowserScreen;
import dev.aero.client.ui.ClipScreen;
import dev.aero.client.ui.Menus;
import dev.aero.client.ui.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Clips: keeps the last seconds of the game in memory and writes them to a file at the press of a key. */
public final class Clips {
    /** Setup the running recorder was made for; another one means a new recorder. */
    private record Setup(int w, int h, int fps, int seconds) {}

    private static Recorder recorder;
    private static Screen2Video camera;
    private static Setup setup;
    private static Setup asked;
    private static long askedAt;
    private static long due;
    private static boolean clipHeld;
    private static boolean libraryHeld;
    private static long lastSave;
    /** Why it does not work here; cleared by switching the module off and on. */
    public static volatile String error = "";
    public static volatile String soundError = "";
    /** Goes up with every saved clip, so an open library looks again. */
    public static volatile int saved;

    private static volatile Set<String> apps = Set.of();
    private static volatile String mode = "Game";
    private static Thread listener;

    private Clips() {}

    public static Path dir() {
        return MinecraftClient.getInstance().runDirectory.toPath().toAbsolutePath().normalize().resolve("clips");
    }

    /** Every frame, right after the picture is finished. */
    public static void frame(MinecraftClient mc) {
        ClientConfig c = AeroClient.CONFIG;
        if (c == null || mc.getWindow() == null) {
            return;
        }
        keys(mc, c);
        if (!c.clips) {
            error = "";
            stop();
            return;
        }
        if (!error.isEmpty()) {
            return;
        }
        if (!Win.WINDOWS) {
            fail("Clips only work on Windows");
            return;
        }
        apps = c.clipApps == null ? Set.of() : Set.copyOf(c.clipApps);
        mode = c.clipSound;
        if (mc.world == null || mc.getWindow().hasZeroWidthOrHeight()) {
            return;
        }
        try {
            var screen = mc.getFramebuffer();
            int h = Math.min(screen.textureHeight, switch (c.clipQuality) {
                case "720p" -> 720;
                case "1440p" -> 1440;
                default -> Integer.getInteger("aero.clipHeight", 1080); // the launch film is upright
            }) & ~1;
            int w = Cutter.width(screen.textureWidth * (h / (float) screen.textureHeight));
            Setup want = new Setup(w, h, "30".equals(c.clipFps) ? 30 : 60, Math.clamp(c.clipSeconds, 15, 60));
            if (!want.equals(setup)) {
                if (!want.equals(asked)) {
                    asked = want;
                    askedAt = System.nanoTime();
                }
                // wait while the window is dragged or a slider is moved
                if (w < 64 || h < 64 || setup != null && System.nanoTime() - askedAt < 1_000_000_000L) {
                    return;
                }
                stop();
                recorder = new Recorder(w, h, want.fps, Integer.getInteger("aero.clipBits", (int) Math.min(50_000_000L, (long) w * h * want.fps / 8)), want.seconds);
                camera = new Screen2Video(recorder);
                setup = want;
                listen(recorder);
            }
            if (recorder.error != null) {
                fail(recorder.error);
                return;
            }
            long now = Sound.now();
            long step = Media.SECOND / setup.fps;
            if (now >= due) {
                due = now - due > step ? now + step : due + step;
                camera.grab(screen, now);
            }
        } catch (Throwable e) {
            fail(Recorder.message(e));
        }
    }

    private static void fail(String why) {
        error = why;
        stop();
        Notifications.say("Clips stopped: " + why, false);
    }

    public static void stop() {
        if (camera != null) {
            camera.close();
            camera = null;
        }
        if (recorder != null) {
            recorder.close();
            recorder = null;
        }
        setup = null;
    }

    private static void keys(MinecraftClient mc, ClientConfig c) {
        Screen s = mc.currentScreen;
        // everywhere but where a key press writes something or sets a key
        boolean typing = s instanceof ChatScreen || Menus.isClickGui(s) || s instanceof ClipScreen || s instanceof BrowserScreen
                || s != null && (s.getFocused() instanceof TextFieldWidget || s.getClass().getName().contains("Edit")
                || s instanceof net.minecraft.client.gui.screen.option.KeybindsScreen);
        boolean clip = !typing && Keys.down(mc, c.clipKey);
        if (clip && !clipHeld) {
            save();
        }
        clipHeld = clip;
        boolean library = !typing && Keys.down(mc, c.clipLibraryKey);
        if (library && !libraryHeld && c.clips) {
            mc.setScreen(new ClipScreen(s));
        }
        libraryHeld = library;
    }

    public static void save() {
        ClientConfig c = AeroClient.CONFIG;
        long now = System.nanoTime();
        if (recorder == null) {
            Notifications.say(c.clips ? error.isEmpty() ? "Nothing recorded yet" : "Clips stopped: " + error : "Clips is off, switch it on in the menu", false);
            return;
        }
        if (lastSave != 0 && now - lastSave < 1_500_000_000L) {
            return;
        }
        lastSave = now;
        Path to = free(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss")));
        recorder.save(setup.seconds, to, wrong -> MinecraftClient.getInstance().execute(() -> {
            if (wrong == null) {
                saved++;
                Notifications.say("Clip saved", true);
            } else {
                Notifications.say("Clip not saved: " + wrong, false);
            }
        }));
    }

    /** A file name nobody uses yet. */
    public static Path free(String name) {
        Path p = dir().resolve(name + ".mp4");
        for (int i = 2; Files.exists(p); i++) {
            p = dir().resolve(name + " (" + i + ").mp4");
        }
        return p;
    }

    // ---- sound ------------------------------------------------------------------------------------

    /** Keeps listening to the programs that are switched on, also when they start later. */
    private static void listen(Recorder r) {
        Thread t = new Thread(() -> {
            long own = ProcessHandle.current().pid();
            while (recorder == r) {
                try {
                    Map<Long, String> want;
                    if ("None".equals(mode)) {
                        want = Map.of();
                    } else if ("Whole PC".equals(mode)) {
                        want = Map.of(0L, "");
                    } else {
                        want = Sound.running(apps);
                        want.put(own, "");
                    }
                    for (Sound.Tap tap : r.taps) {
                        if (!want.containsKey(tap.pid)) {
                            tap.stop();
                            r.taps.remove(tap);
                        }
                    }
                    String wrong = "";
                    for (long pid : want.keySet()) {
                        if (r.taps.stream().noneMatch(x -> x.pid == pid)) {
                            r.taps.add(new Sound.Tap(pid));
                        }
                    }
                    for (Sound.Tap tap : r.taps) {
                        wrong = tap.error == null ? wrong : tap.error;
                    }
                    soundError = wrong;
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    break;
                } catch (Throwable e) {
                    soundError = Recorder.message(e);
                    break;
                }
            }
            r.taps.forEach(Sound.Tap::stop);
        }, "Aero clip programs");
        t.setDaemon(true);
        t.start();
    }

    public static boolean app(String exe) {
        List<String> on = AeroClient.CONFIG.clipApps;
        return on != null && on.contains(exe);
    }

    public static void app(String exe, boolean on) {
        ClientConfig c = AeroClient.CONFIG;
        List<String> next = new ArrayList<>(c.clipApps == null ? List.of() : c.clipApps);
        next.remove(exe);
        if (on) {
            next.add(exe);
        }
        c.clipApps = next;
    }

    /** Spotify and Discord, what is switched on, and what plays right now. Slow: not on the render thread. */
    public static List<String> programs() {
        Set<String> all = new java.util.LinkedHashSet<>(List.of("spotify.exe", "discord.exe"));
        all.addAll(apps);
        if (Win.WINDOWS) {
            all.addAll(Sound.playing());
        }
        return List.copyOf(all);
    }

    /** "apple music.exe" as "Apple music". */
    public static String title(String exe) {
        String s = exe.endsWith(".exe") ? exe.substring(0, exe.length() - 4) : exe;
        return s.isEmpty() ? exe : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
