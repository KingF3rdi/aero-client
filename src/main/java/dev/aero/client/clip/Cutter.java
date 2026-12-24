package dev.aero.client.clip;

import com.sun.jna.Pointer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.DoubleConsumer;

/** Makes new clips out of a clip: exact cuts, and small versions for sending. */
final class Cutter {
    private Cutter() {}

    record Info(int w, int h, int fps, long duration, boolean sound) {}

    static Info info(Path file) {
        try (Media.Reader r = new Media.Reader(file.toString(), null)) {
            Pointer t = r.nativeType(Media.Reader.VIDEO);
            try {
                int[] size = Media.size(t);
                long rate = Media.getLong(t, Media.FRAME_RATE, 60L << 32 | 1);
                int fps = Math.round((rate >>> 32) / (float) Math.max(1, (int) rate));
                return new Info(size[0], size[1], Math.clamp(fps, 1, 240), r.duration(), r.has(Media.Reader.SOUND));
            } finally {
                Win.release(t);
            }
        }
    }

    /** The part between two moments. limit: the file may not get bigger than this many bytes (0 = same quality as before). */
    static void cut(Path from, long start, long end, Path to, long limit, DoubleConsumer progress) throws IOException {
        Info i = info(from);
        end = Math.min(end, i.duration);
        double seconds = Math.max(0.1, (end - start) / (double) Media.SECOND);
        int bits = (int) Math.max(2_000_000, Files.size(from) * 8 / Math.max(1, i.duration / (double) Media.SECOND) * 1.1);
        Path part = to.resolveSibling(to.getFileName() + ".part");
        try {
            if (limit == 0) {
                write(from, start, end, part, i, width(i.w), i.h & ~1, i.fps, bits, false, progress);
            } else {
                double room = limit * 0.92;
                for (int attempt = 0; ; attempt++) {
                    int video = (int) Math.clamp((long) (room * 8 / seconds) - 128_000, 250_000, 12_000_000);
                    int h = Math.min(i.h, video > 6_000_000 ? 1080 : video > 2_200_000 ? 720 : video > 900_000 ? 540 : 360);
                    int w = width(i.w * (h / (float) i.h));
                    write(from, start, end, part, i, w, h & ~1, Math.min(30, i.fps), video, true, progress);
                    long size = Files.size(part);
                    if (size <= limit) {
                        break;
                    }
                    if (attempt == 2) {
                        throw new IOException("This clip is too long to get that small");
                    }
                    room *= limit * 0.92 / size;
                }
            }
            Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** Encoders only get the colors right in widths of whole 16-pixel blocks. */
    static int width(float w) {
        return Math.max(1, Math.round(w / 16f)) * 16;
    }

    private static void write(Path from, long start, long end, Path to, Info i, int w, int h, int fps, int bits, boolean small, DoubleConsumer progress) {
        Media.Writer out = new Media.Writer(to.toString(), null);
        boolean closed = false;
        Media.Reader sound = null;
        try (Media.Reader video = new Media.Reader(from.toString(), null)) {
            video.only(Media.Reader.VIDEO);
            video.pictures(Media.NV12, w, h);
            int vs = out.addVideo(Media.NV12, w, h, fps, bits);
            int as = -1;
            if (i.sound) {
                sound = new Media.Reader(from.toString(), null);
                sound.only(Media.Reader.SOUND);
                sound.pcm();
                as = out.addSound(small);
            }
            out.begin();
            video.seek(start);
            if (sound != null) {
                sound.seek(start);
            }
            long step = Media.SECOND / fps;
            long due = 0;
            boolean more = sound != null;
            for (Pointer s; (s = video.next(Media.Reader.VIDEO)) != null; ) {
                long at = video.time - start;
                if (video.time >= end) {
                    Win.release(s);
                    break;
                }
                // half a picture of slack: the clocks of the game and the video never match exactly
                if (video.time < start - step / 2 || at < due - step / 2) {
                    Win.release(s);
                    continue;
                }
                due = Math.max(due + step, at);
                s = crop(s, w, h);
                Media.shift(s, video.time, -start - Math.min(0, at));
                out.write(vs, s);
                while (more && sound.time - start <= at) {
                    more = copySound(sound, out, as, start, end);
                }
                progress.accept(at / (double) (end - start));
            }
            while (more) {
                more = copySound(sound, out, as, start, end);
            }
            closed = true;
            out.finish();
        } finally {
            if (sound != null) {
                sound.close();
            }
            if (!closed) {
                out.drop();
            }
        }
    }

    /** Compressed pictures are made of 16 x 16 blocks, so 1080 lines are unpacked as 1088: this takes the extra ones off.
     * The reported size does not mention them, only the amount of data does. */
    private static Pointer crop(Pointer sample, int w, int h) {
        int fullH = h + 15 & ~15;
        ByteBuffer out = ByteBuffer.allocateDirect(w * h * 3 / 2);
        Media.read(sample, b -> {
            if (fullH == h || b.remaining() != w * fullH * 3 / 2) {
                return;
            }
            out.put(b.slice(0, w * h)).put(b.slice(w * fullH, w * h / 2));
        });
        if (out.position() == 0) {
            return sample;
        }
        Win.release(sample);
        return Media.sample(out.flip(), 0, Media.SECOND / 60);
    }

    /** One packet of sound, cut to the sample at both ends. False when there is no more. */
    private static boolean copySound(Media.Reader in, Media.Writer out, int stream, long start, long end) {
        Pointer s = in.next(Media.Reader.SOUND);
        if (s == null || in.time >= end) {
            Win.release(s);
            return false;
        }
        try {
            Media.read(s, b -> {
                int first = (int) Math.max(0, (start - in.time) * Media.RATE / Media.SECOND) * 4;
                int last = (int) Math.min(b.remaining(), (end - in.time) * Media.RATE / Media.SECOND * 4);
                if (first < last) {
                    ByteBuffer piece = b.slice(first, last - first);
                    out.write(stream, Media.sample(piece, Math.max(0, in.time - start), (last - first) / 4 * Media.SECOND / Media.RATE));
                }
            });
        } finally {
            Win.release(s);
        }
        return true;
    }

    /** One picture as 0xAABBGGRR pixels, the way NativeImage stores them. */
    static int[] picture(Path file, long at, int w, int h) {
        try (Media.Reader r = new Media.Reader(file.toString(), null)) {
            r.only(Media.Reader.VIDEO);
            r.pictures(Media.RGB32, w, h);
            r.seek(at);
            Pointer s = r.next(Media.Reader.VIDEO);
            if (s == null) {
                return null;
            }
            try {
                return pixels(s, w, h);
            } finally {
                Win.release(s);
            }
        }
    }

    static int[] pixels(Pointer sample, int w, int h) {
        int[] out = new int[w * h];
        Media.read(sample, b -> b.order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(out, 0, Math.min(out.length, b.remaining() / 4)));
        for (int i = 0; i < out.length; i++) {
            int p = out[i];
            out[i] = 0xFF000000 | (p & 0xFF) << 16 | p & 0xFF00 | p >> 16 & 0xFF;
        }
        return out;
    }
}
