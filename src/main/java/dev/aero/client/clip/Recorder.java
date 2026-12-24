package dev.aero.client.clip;

import com.sun.jna.Pointer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Keeps the last minute compressed in memory: short MP4 pieces, one after the other. A clip is those pieces put
 * together without compressing them again, plus the sound of the same moments. Nothing touches the disk before that.
 */
final class Recorder {
    private static final long PIECE = 10 * Media.SECOND;
    private static final int WAITING = 20;

    /** An MP4 in memory; start and end are moments of the 100 ns clock. */
    private static final class Piece {
        final Media.MemoryFile file = new Media.MemoryFile();
        final Media.Writer writer;
        final int stream;
        long start = -1;
        long end;
        boolean done;

        Piece(int w, int h, int fps, int bits) {
            writer = new Media.Writer(null, file.open());
            stream = writer.addVideo(Media.NV12, w, h, fps, bits);
            writer.begin();
        }
    }

    private record Frame(ByteBuffer picture, long time, Consumer<Piece> cut) {}

    final int w;
    final int h;
    final int fps;
    private final int bits;
    private final long keep;
    private final BlockingQueue<Frame> queue = new ArrayBlockingQueue<>(WAITING + 4);
    private final ConcurrentLinkedQueue<ByteBuffer> pool = new ConcurrentLinkedQueue<>();
    private final ExecutorService opener = worker("Aero clip open");
    private final ExecutorService saver = worker("Aero clip save");
    /** Finished pieces, oldest first; only the saver thread touches the list. */
    private final List<Piece> pieces = new ArrayList<>();
    final List<Sound.Tap> taps = new CopyOnWriteArrayList<>();
    private volatile boolean stop;
    volatile String error;
    volatile int dropped;

    Recorder(int w, int h, int fps, int bits, int keepSeconds) {
        this.w = w;
        this.h = h;
        this.fps = fps;
        this.bits = bits;
        this.keep = (keepSeconds + 2) * Media.SECOND;
        Thread t = new Thread(this::run, "Aero clip video");
        t.setDaemon(true);
        t.start();
    }

    private static ExecutorService worker(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(() -> {
                Media.start();
                r.run();
            }, name);
            t.setDaemon(true);
            return t;
        });
    }

    /** An empty picture to fill, or null while the encoder is behind (the picture is left out then). */
    ByteBuffer empty() {
        if (queue.size() >= WAITING) {
            dropped++;
            return null;
        }
        ByteBuffer b = pool.poll();
        return b != null ? b.clear() : ByteBuffer.allocateDirect(w * h * 3 / 2);
    }

    void add(ByteBuffer picture, long time) {
        if (stop || !queue.offer(new Frame(picture, time, null))) {
            pool.offer(picture);
        }
    }

    private void run() {
        Piece now = null;
        Future<Piece> next = null;
        try {
            Media.start();
            next = opener.submit(() -> new Piece(w, h, fps, bits));
            while (!stop) {
                Frame f = queue.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
                if (f == null) {
                    continue;
                }
                if (now != null && now.start >= 0 && (f.cut != null || f.time - now.start >= PIECE)) {
                    Piece full = now;
                    saver.execute(() -> finish(full));
                    now = null;
                }
                if (f.cut != null) {
                    f.cut.accept(null);
                    continue;
                }
                if (now == null) {
                    now = next.get();
                    next = opener.submit(() -> new Piece(w, h, fps, bits));
                }
                if (now.start < 0) {
                    now.start = f.time;
                }
                if (f.time > now.end) {
                    now.writer.write(now.stream, Media.sample(f.picture, f.time - now.start, Media.SECOND / fps));
                    now.end = f.time;
                }
                pool.offer(f.picture);
            }
        } catch (Throwable e) {
            error = message(e);
        } finally {
            stop = true;
            taps.forEach(Sound.Tap::stop);
            Piece open = now;
            Future<Piece> spare = next;
            opener.shutdown();
            saver.execute(() -> {
                if (open != null) {
                    drop(open);
                }
                try {
                    if (spare != null) {
                        drop(spare.get());
                    }
                } catch (Exception ignored) {
                }
                pieces.forEach(p -> p.file.free());
                pieces.clear();
            });
            saver.shutdown();
        }
    }

    private static void drop(Piece p) {
        p.writer.drop();
        p.file.free();
    }

    static String message(Throwable e) {
        Throwable t = e instanceof java.util.concurrent.ExecutionException && e.getCause() != null ? e.getCause() : e;
        return t.getMessage() == null ? t.toString() : t.getMessage();
    }

    private void finish(Piece p) {
        try {
            p.writer.finish();
            pieces.add(p);
        } catch (Throwable e) {
            p.file.free();
        }
        while (!pieces.isEmpty() && pieces.getFirst().end < p.end - keep) {
            pieces.removeFirst().file.free();
        }
    }

    void close() {
        stop = true;
    }

    /** Writes the last seconds to a file and says when it is done (null) or what went wrong. */
    void save(int seconds, Path to, Consumer<String> result) {
        long until = Sound.now();
        boolean ok = !stop && queue.offer(new Frame(null, until, x -> saver.execute(() -> {
            String wrong = null;
            Path part = to.resolveSibling(to.getFileName() + ".part");
            try {
                Files.createDirectories(to.getParent());
                join(until - seconds * Media.SECOND, part);
                Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
            } catch (Throwable e) {
                wrong = message(e);
                try {
                    Files.deleteIfExists(part);
                } catch (java.io.IOException ignored) {
                }
            }
            result.accept(wrong);
        })));
        if (!ok) {
            result.accept(error != null ? error : "The recorder is busy");
        }
    }

    private void join(long from, Path to) {
        List<Piece> use = pieces.stream().filter(p -> p.end > from).toList();
        if (use.isEmpty()) {
            throw new IllegalStateException("Nothing recorded yet");
        }
        Media.Writer out = new Media.Writer(to.toString(), null);
        boolean closed = false;
        try {
            int video = -1;
            int sound = -1;
            long zero = 0;
            long heard = 0;
            long last = 0;
            for (Piece p : use) {
                try (Media.Reader in = new Media.Reader(null, p.file.open())) {
                    Pointer type = in.nativeType(Media.Reader.VIDEO);
                    try {
                        in.type(Media.Reader.VIDEO, type);
                        if (video < 0) {
                            video = out.addCopy(type);
                            sound = taps.isEmpty() ? -1 : out.addSound(false);
                            out.begin();
                            if (from > p.start) {
                                in.seek(from - p.start); // lands on the full picture before it
                            }
                        }
                    } finally {
                        Win.release(type);
                    }
                    for (Pointer s; (s = in.next(Media.Reader.VIDEO)) != null; ) {
                        long at = p.start + in.time;
                        if (zero == 0) {
                            zero = at;
                        }
                        last = Math.max(last, at - zero);
                        Media.shift(s, in.time, p.start - zero);
                        out.write(video, s);
                        heard = sound(out, sound, zero, heard, last);
                    }
                }
            }
            sound(out, sound, zero, heard, last + Media.SECOND / 4);
            closed = true;
            out.finish();
        } finally {
            if (!closed) {
                out.drop();
            }
        }
    }

    /** Adds the sound up to this moment of the clip, a quarter of a second at a time, so both stay side by side. */
    private long sound(Media.Writer out, int stream, long zero, long heard, long until) {
        int step = Media.RATE / 4;
        while (stream >= 0 && heard + Media.SECOND / 4 <= until) {
            short[] pcm = Sound.mix(taps, zero + heard, step);
            ByteBuffer b = ByteBuffer.allocateDirect(pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            b.asShortBuffer().put(pcm);
            out.write(stream, Media.sample(b, heard, Media.SECOND / 4));
            heard += Media.SECOND / 4;
        }
        return heard;
    }
}
