package dev.aero.client.clip;

import com.sun.jna.Callback;
import com.sun.jna.CallbackReference;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Listens to what single programs play (Windows 10 2004 or newer), never to the microphone. Every program has its own
 * ring of the last minute, so a clip mixes exactly the programs that are switched on.
 */
final class Sound {
    private static final int FRAMES = Media.RATE * 80;

    private Sound() {}

    /** The sound of one program with everything it started, or of the whole PC (pid 0). */
    static final class Tap {
        final long pid;
        private final short[] ring = new short[FRAMES * 2];
        private long next = Long.MIN_VALUE;
        private volatile boolean stop;
        volatile String error;

        Tap(long pid) {
            this.pid = pid;
            Thread t = new Thread(this::run, "Aero clip sound " + pid);
            t.setDaemon(true);
            t.setPriority(Thread.MAX_PRIORITY);
            t.start();
        }

        void stop() {
            stop = true;
        }

        private void run() {
            Pointer client = null;
            Pointer capture = null;
            try {
                Win.enter();
                client = activate(pid);
                Memory format = new Memory(18);
                format.setShort(0, (short) 1);
                format.setShort(2, (short) 2);
                format.setInt(4, Media.RATE);
                format.setInt(8, Media.RATE * 4);
                format.setShort(12, (short) 4);
                format.setShort(14, (short) 16);
                format.setShort(16, (short) 0);
                // loopback, and let Windows convert to this format
                Win.must("Initialize", client, 3, 0, 0x00020000 | 0x80000000 | 0x08000000, 2_000_000L, 0L, format, Pointer.NULL);
                capture = Win.get("GetService", client, 14, CAPTURE);
                Win.must("Start", client, 10);
                IntByReference count = new IntByReference();
                IntByReference flags = new IntByReference();
                PointerByReference data = new PointerByReference();
                LongByReference device = new LongByReference();
                LongByReference time = new LongByReference();
                while (!stop) {
                    while (Win.call(capture, 5, count) >= 0 && count.getValue() > 0) {
                        Win.must("GetBuffer", capture, 3, data, count, flags, device, time);
                        int n = count.getValue();
                        // bit 1: silent, bit 2: the time is not known
                        put((flags.getValue() & 2) != 0 ? null : data.getValue().getShortArray(0, n * 2), n,
                                (flags.getValue() & 4) != 0 ? next : time.getValue() * Media.RATE / Media.SECOND);
                        Win.call(capture, 4, n);
                    }
                    Thread.sleep(10);
                }
                Win.call(client, 11);
            } catch (InterruptedException ignored) {
            } catch (Throwable e) {
                error = String.valueOf(e.getMessage());
            } finally {
                Win.release(capture);
                Win.release(client);
            }
        }

        private synchronized void put(short[] pcm, int n, long at) {
            // The clock wobbles a little from packet to packet; only a real gap may move the sound.
            if (next == Long.MIN_VALUE) {
                next = at;
            } else if (Math.abs(at - next) > Media.RATE / 25) {
                for (long i = Math.max(next, at - FRAMES); i < at; i++) {
                    int k = (int) Math.floorMod(i, (long) FRAMES) * 2;
                    ring[k] = 0;
                    ring[k + 1] = 0;
                }
                next = Math.max(at, next);
            }
            for (int i = 0; i < n; i++, next++) {
                int k = (int) Math.floorMod(next, (long) FRAMES) * 2;
                ring[k] = pcm == null ? 0 : pcm[i * 2];
                ring[k + 1] = pcm == null ? 0 : pcm[i * 2 + 1];
            }
        }

        /** Adds what was heard from this moment (100 ns clock) on. */
        synchronized void mix(int[] into, long from) {
            if (next == Long.MIN_VALUE) {
                return;
            }
            long first = from * Media.RATE / Media.SECOND;
            for (int i = 0; i < into.length / 2; i++) {
                long at = first + i;
                if (at < next && at >= next - FRAMES) {
                    int k = (int) Math.floorMod(at, (long) FRAMES) * 2;
                    into[i * 2] += ring[k];
                    into[i * 2 + 1] += ring[k + 1];
                }
            }
        }
    }

    /** The clock sound packets are stamped with, in 100 ns. */
    static long now() {
        return System.nanoTime() / 100;
    }

    static short[] mix(List<Tap> taps, long from, int frames) {
        int[] sum = new int[frames * 2];
        for (Tap t : taps) {
            t.mix(sum, from);
        }
        short[] out = new short[sum.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.max(-32768, Math.min(32767, sum[i]));
        }
        return out;
    }

    // ---- opening one program's sound ----------------------------------------------------------

    private static final Pointer CLIENT = Win.guid("1cb9ad4c-dbfa-4c32-b178-c2f568a703b2");
    private static final Pointer CAPTURE = Win.guid("c8adbd64-e71e-48a0-a4de-185c395cd317");
    private static final byte[] UNKNOWN = Win.guid("00000000-0000-0000-c000-000000000046").getByteArray(0, 16);
    private static final byte[] AGILE = Win.guid("94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90").getByteArray(0, 16);
    private static final byte[] HANDLER = Win.guid("41d949ab-9862-444a-80f6-c261334da5eb").getByteArray(0, 16);

    interface Query extends Callback {
        int call(Pointer self, Pointer iid, Pointer out);
    }

    interface Count extends Callback {
        int call(Pointer self);
    }

    interface Done extends Callback {
        int call(Pointer self, Pointer operation);
    }

    /** The object Windows calls back when the sound is ready; kept for good, it is tiny and always the same. */
    private static volatile CountDownLatch ready;
    private static final Query QUERY = (self, iid, out) -> {
        byte[] id = iid.getByteArray(0, 16);
        boolean ok = java.util.Arrays.equals(id, UNKNOWN) || java.util.Arrays.equals(id, AGILE) || java.util.Arrays.equals(id, HANDLER);
        out.setPointer(0, ok ? self : null);
        return ok ? 0 : 0x80004002;
    };
    private static final Count COUNT = self -> 1;
    private static final Done DONE = (self, operation) -> {
        ready.countDown();
        return 0;
    };
    private static final Memory TABLE = new Memory(32);
    private static final Memory CALLBACK = new Memory(8);

    static {
        TABLE.setPointer(0, CallbackReference.getFunctionPointer(QUERY));
        TABLE.setPointer(8, CallbackReference.getFunctionPointer(COUNT));
        TABLE.setPointer(16, CallbackReference.getFunctionPointer(COUNT));
        TABLE.setPointer(24, CallbackReference.getFunctionPointer(DONE));
        CALLBACK.setPointer(0, TABLE);
    }

    private static synchronized Pointer activate(long pid) throws InterruptedException {
        Memory what = new Memory(12);
        what.setInt(0, 1); // process loopback
        what.setInt(4, (int) (pid == 0 ? 4 : pid)); // whole PC: all but the Windows kernel, which plays nothing
        what.setInt(8, pid == 0 ? 1 : 0);
        Memory variant = new Memory(24);
        variant.clear();
        variant.setShort(0, (short) 65); // blob
        variant.setInt(8, 12);
        variant.setPointer(16, what);
        ready = new CountDownLatch(1);
        Pointer operation = Win.make("mmdevapi", "ActivateAudioInterfaceAsync", new WString("VAD\\Process_Loopback"), CLIENT, variant, CALLBACK);
        try {
            if (!ready.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Windows did not answer");
            }
            IntByReference result = new IntByReference();
            PointerByReference client = new PointerByReference();
            Win.must("GetActivateResult", operation, 3, result, client);
            Win.check("Process loopback", result.getValue());
            return client.getValue();
        } finally {
            Win.release(operation);
        }
    }

    // ---- which programs -----------------------------------------------------------------------

    private static String name(ProcessHandle p) {
        String c = p.info().command().orElse("");
        return c.substring(c.lastIndexOf('\\') + 1).toLowerCase(Locale.ROOT);
    }

    /** The first process of each wanted program (names like "spotify.exe"); the others are its children. */
    static Map<Long, String> running(Set<String> wanted) {
        Map<Long, String> out = new HashMap<>();
        if (!wanted.isEmpty()) {
            ProcessHandle.allProcesses().forEach(p -> {
                String n = name(p);
                if (wanted.contains(n) && p.parent().map(q -> !name(q).equals(n)).orElse(true)) {
                    out.put(p.pid(), n);
                }
            });
        }
        return out;
    }

    /** Programs that have sound open right now. */
    static Set<String> playing() {
        Set<String> out = new TreeSet<>();
        List<Pointer> open = new ArrayList<>();
        try {
            Win.enter();
            PointerByReference made = new PointerByReference();
            Win.run("ole32", "CoCreateInstance", Win.guid("bcde0395-e52f-467c-8e3d-c4579291692e"), Pointer.NULL, 23,
                    Win.guid("a95664d2-9614-4f35-a746-de8db63617e6"), made);
            open.add(made.getValue());
            Pointer devices = Win.get("EnumAudioEndpoints", made.getValue(), 3, 0, 1);
            open.add(devices);
            IntByReference n = new IntByReference();
            Win.must("GetCount", devices, 3, n);
            for (int d = 0, count = n.getValue(); d < count; d++) {
                Pointer device = Win.get("Item", devices, 4, d);
                open.add(device);
                Pointer manager = Win.get("Activate", device, 3, Win.guid("77aa99a0-1bd6-484f-8bc7-2c654c9a9b6f"), 23, Pointer.NULL);
                open.add(manager);
                Pointer sessions = Win.get("GetSessionEnumerator", manager, 5);
                open.add(sessions);
                Win.must("GetCount", sessions, 3, n);
                for (int i = 0, m = n.getValue(); i < m; i++) {
                    Pointer one = Win.get("GetSession", sessions, 4, i);
                    open.add(one);
                    Pointer more = Win.get("QueryInterface", one, 0, Win.guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"));
                    open.add(more);
                    IntByReference pid = new IntByReference();
                    if (Win.call(more, 14, pid) >= 0 && pid.getValue() != 0 && pid.getValue() != ProcessHandle.current().pid()) {
                        ProcessHandle.of(pid.getValue()).map(Sound::name).filter(s -> !s.isEmpty()).ifPresent(out::add);
                    }
                }
            }
        } catch (Throwable ignored) {
            // no sound device: nothing plays
        } finally {
            open.forEach(Win::release);
        }
        return out;
    }
}
