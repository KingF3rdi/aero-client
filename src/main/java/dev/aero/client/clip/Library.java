package dev.aero.client.clip;

import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFWNativeWin32;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.DoubleConsumer;
import java.util.stream.Stream;

/** What the clip library does with the files. Everything slow runs on one worker thread. */
public final class Library {
    public static final int THUMB_W = 320;
    public static final int THUMB_H = 180;
    /** What Discord takes from everybody. */
    private static final long SMALL = 10_000_000L;

    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(() -> {
            try {
                Media.start();
            } catch (Throwable ignored) {
                // every job says itself what is wrong
            }
            r.run();
        }, "Aero clip library");
        t.setDaemon(true);
        return t;
    });

    private Library() {}

    /** seconds 0 = could not be read. picture is THUMB_W x THUMB_H, 0xAABBGGRR. */
    public record Clip(Path file, String name, long bytes, long modified, long length, int w, int h, int[] picture) {}

    public interface Answer<T> {
        /** On the render thread; wrong is null when it worked. */
        void take(T value, String wrong);
    }

    private interface Job<T> {
        T run() throws Exception;
    }

    private static <T> void work(Job<T> job, Answer<T> answer) {
        WORK.execute(() -> {
            T value = null;
            String wrong = null;
            try {
                value = job.run();
            } catch (Throwable e) {
                wrong = Recorder.message(e);
            }
            T v = value;
            String w = wrong;
            MinecraftClient.getInstance().execute(() -> answer.take(v, w));
        });
    }

    /** The clips, newest first, without looking into them. */
    public static List<Path> list() {
        Path dir = Clips.dir();
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> out = new ArrayList<>(s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")).toList());
            out.sort(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed());
            return out;
        } catch (IOException e) {
            return List.of();
        }
    }

    public static void read(Path file, Answer<Clip> answer) {
        work(() -> {
            String name = file.getFileName().toString();
            name = name.substring(0, name.length() - 4);
            long bytes = Files.size(file);
            long modified = Files.getLastModifiedTime(file).toMillis();
            try {
                Cutter.Info i = Cutter.info(file);
                return new Clip(file, name, bytes, modified, i.duration(), i.w(), i.h(), Cutter.picture(file, i.duration() / 3, THUMB_W, THUMB_H));
            } catch (Throwable e) {
                return new Clip(file, name, bytes, modified, 0, 0, 0, null);
            }
        }, answer);
    }

    /** Cuts a part out into a new clip; small makes it fit where only 10 MB are allowed. */
    public static void cut(Clip c, long from, long to, boolean small, DoubleConsumer progress, Answer<Path> answer) {
        work(() -> {
            Path out = Clips.free(c.name + (small ? " small" : " cut"));
            Cutter.cut(c.file, from, to, out, small ? SMALL : 0, progress);
            return out;
        }, answer);
    }

    public static void rename(Clip c, String name, Answer<Path> answer) {
        work(() -> {
            String clean = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "").replaceAll("[. ]+$", "").trim();
            if (clean.isEmpty()) {
                throw new IOException("That name doesn't work");
            }
            return clean.equals(c.name) ? c.file : Files.move(c.file, Clips.free(clean));
        }, answer);
    }

    /** Into the recycle bin, not gone for good. */
    public static void delete(Clip c, Answer<Boolean> answer) {
        work(() -> {
            com.sun.jna.platform.FileUtils.getInstance().moveToTrash(c.file.toFile());
            return true;
        }, answer);
    }

    public static Player play(Clip c, int w, int h) {
        return new Player(c.file, c.length, w, h, dev.aero.client.AeroClient.CONFIG.clipVolume);
    }

    public static void show(Path file) {
        try {
            if (file == null) {
                Files.createDirectories(Clips.dir());
                new ProcessBuilder("explorer.exe", Clips.dir().toString()).start();
            } else {
                new ProcessBuilder("explorer.exe", "/select," + file).start();
            }
        } catch (IOException ignored) {
        }
    }

    /** Puts the file itself on the clipboard: Ctrl+V sends it in Discord or drops it in a folder. */
    public static boolean copy(Path file) {
        NativeLibrary user = NativeLibrary.getInstance("user32");
        NativeLibrary kernel = NativeLibrary.getInstance("kernel32");
        byte[] name = (file.toAbsolutePath() + "\0\0").getBytes(StandardCharsets.UTF_16LE);
        Pointer window = new Pointer(GLFWNativeWin32.glfwGetWin32Window(MinecraftClient.getInstance().getWindow().getHandle()));
        if (user.getFunction("OpenClipboard").invokeInt(new Object[]{window}) == 0) {
            return false;
        }
        try {
            user.getFunction("EmptyClipboard").invokeInt(new Object[0]);
            Pointer memory = kernel.getFunction("GlobalAlloc").invokePointer(new Object[]{0x42, 20L + name.length});
            Function lock = kernel.getFunction("GlobalLock");
            Pointer to = lock.invokePointer(new Object[]{memory});
            to.setInt(0, 20); // the names start after this header
            to.setInt(16, 1); // two bytes per letter
            to.write(20, name, 0, name.length);
            kernel.getFunction("GlobalUnlock").invokeInt(new Object[]{memory});
            return user.getFunction("SetClipboardData").invokePointer(new Object[]{15, memory}) != null;
        } finally {
            user.getFunction("CloseClipboard").invokeInt(new Object[0]);
        }
    }
}
