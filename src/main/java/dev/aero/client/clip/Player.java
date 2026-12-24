package dev.aero.client.clip;

import com.sun.jna.Pointer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

/** Plays one clip: hands out pictures at the right time and plays the sound itself. */
public final class Player implements AutoCloseable {
    final Path file;
    public final int w;
    public final int h;
    private final AtomicReference<int[]> picture = new AtomicReference<>();
    private volatile long wanted;
    private volatile long at;
    private volatile long from;
    private volatile long until;
    private volatile boolean playing;
    private volatile boolean closed;
    private volatile float volume;
    private volatile String error;

    Player(Path file, long length, int w, int h, float volume) {
        this.file = file;
        this.w = w;
        this.h = h;
        this.until = length;
        this.volume = volume;
        Thread t = new Thread(this::run, "Aero clip player");
        t.setDaemon(true);
        t.start();
    }

    /** The newest picture (0xAABBGGRR), once. */
    public int[] take() {
        return picture.getAndSet(null);
    }

    public long at() {
        long to = wanted;
        return to >= 0 ? to : at;
    }

    public boolean playing() {
        return playing;
    }

    public String error() {
        return error;
    }

    public void range(long from, long until) {
        this.from = from;
        this.until = until;
    }

    public void seek(long to) {
        wanted = Math.max(0, to);
    }

    public void play(boolean on) {
        if (on && (at() < from || at() >= until - Media.SECOND / 20)) {
            seek(from);
        }
        playing = on;
    }

    public void volume(float v) {
        volume = v;
    }

    @Override
    public void close() {
        closed = true;
    }

    private void run() {
        SourceDataLine line = null;
        Media.Reader sound = null;
        Pointer next = null;
        try {
            Media.start();
            try (Media.Reader video = new Media.Reader(file.toString(), null)) {
                video.only(Media.Reader.VIDEO);
                video.pictures(Media.RGB32, w, h);
                sound = new Media.Reader(file.toString(), null);
                if (sound.has(Media.Reader.SOUND)) {
                    try {
                        sound.only(Media.Reader.SOUND);
                        sound.pcm();
                        line = AudioSystem.getSourceDataLine(new AudioFormat(Media.RATE, 16, 2, true, false));
                        line.open(line.getFormat(), Media.RATE * 4 / 5);
                    } catch (Exception e) {
                        line = null; // no speakers: the pictures still play
                    }
                }
                byte[][] left = {new byte[0]};
                boolean running = false;
                long base = 0;
                long since = 0;
                long heard = 0;
                boolean ended = false;
                while (!closed) {
                    long to = wanted;
                    if (to >= 0) {
                        // The picture that is on screen at that moment is the last one that starts before it.
                        video.seek(to);
                        Win.release(next);
                        next = null;
                        ended = false;
                        Pointer show = null;
                        for (Pointer s; (s = video.next(Media.Reader.VIDEO)) != null; ) {
                            if (video.time > to && show != null) {
                                next = s;
                                break;
                            }
                            Win.release(show);
                            show = s;
                            if (wanted != to) {
                                break; // still dragging: go to the newer spot
                            }
                        }
                        if (show != null) {
                            picture.set(Cutter.pixels(show, w, h));
                            Win.release(show);
                        }
                        at = to;
                        if (wanted == to) {
                            wanted = -1;
                        }
                        if (line != null) {
                            line.stop();
                            line.flush();
                            sound.seek(to);
                            left[0] = new byte[0];
                        }
                        running = false;
                        continue;
                    }
                    if (!playing) {
                        if (running) {
                            running = false;
                            wanted = at; // the sound has read ahead, so it starts again from here
                        }
                        Thread.sleep(8);
                        continue;
                    }
                    if (!running) {
                        running = true;
                        base = at;
                        since = System.nanoTime();
                        if (line != null) {
                            heard = line.getLongFramePosition();
                            line.start();
                        }
                    }
                    if (line != null) {
                        volume(line);
                        feed(sound, line, left, base);
                    }
                    long now = base + (System.nanoTime() - since) / 100;
                    if (line != null) {
                        // the sound leads; the clock only fills in while it starts or has run out
                        long played = base + (line.getLongFramePosition() - heard) * Media.SECOND / Media.RATE;
                        if (Math.abs(played - now) < Media.SECOND) {
                            since += (now - played) * 5;
                            now = base + (System.nanoTime() - since) / 100;
                        }
                    }
                    at = Math.max(at, now);
                    if (at >= until) {
                        at = until;
                        playing = false;
                        continue;
                    }
                    if (next == null && !ended) {
                        next = video.next(Media.Reader.VIDEO);
                        ended = next == null;
                    }
                    if (next != null && timeOf(next) <= at) {
                        if (timeOf(next) > at - Media.SECOND / 10) { // too late: skip it
                            picture.set(Cutter.pixels(next, w, h));
                        }
                        Win.release(next);
                        next = null;
                    } else {
                        Thread.sleep(2);
                    }
                }
            }
        } catch (Throwable e) {
            error = Recorder.message(e);
            playing = false;
        } finally {
            Win.release(next);
            if (sound != null) {
                sound.close();
            }
            if (line != null) {
                line.close();
            }
        }
    }

    private static long timeOf(Pointer sample) {
        com.sun.jna.ptr.LongByReference t = new com.sun.jna.ptr.LongByReference();
        Win.call(sample, 35, t);
        return t.getValue();
    }

    private void volume(SourceDataLine line) {
        if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl c = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
            c.setValue(Math.clamp((float) (20 * Math.log10(Math.max(0.0001, volume))), c.getMinimum(), 0f));
        }
    }

    /** Fills the sound card's buffer without waiting for it. left holds what did not fit yet. */
    private static void feed(Media.Reader sound, SourceDataLine line, byte[][] left, long base) {
        while (line.available() > 0) {
            if (left[0].length == 0) {
                Pointer s = sound.next(Media.Reader.SOUND);
                if (s == null) {
                    return;
                }
                long skip = Math.max(0, base - sound.time) * Media.RATE / Media.SECOND * 4;
                Media.read(s, b -> {
                    b.position((int) Math.min(b.remaining(), skip));
                    left[0] = new byte[b.remaining()];
                    b.get(left[0]);
                });
                Win.release(s);
                continue;
            }
            int n = Math.min(line.available(), left[0].length) / 4 * 4;
            if (n == 0) {
                return;
            }
            line.write(left[0], 0, n);
            left[0] = java.util.Arrays.copyOfRange(left[0], n, left[0].length);
        }
    }
}
