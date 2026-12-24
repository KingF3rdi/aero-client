package dev.aero.client.clip;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;

import java.nio.ByteBuffer;

/** Reading and writing MP4 files with what Windows brings along (Media Foundation), on the graphics card where it can. Times are in 100 ns. */
final class Media {
    static final int RATE = 48000;
    static final long SECOND = 10_000_000L;

    static final Pointer TYPE_AUDIO = Win.guid("73647561-0000-0010-8000-00aa00389b71");
    static final Pointer TYPE_VIDEO = Win.guid("73646976-0000-0010-8000-00aa00389b71");
    static final Pointer SAMPLE_CLEAN_POINT = Win.guid("9cdf01d8-a0f0-43ba-b077-eaa06cbd728a");
    static final Pointer SAMPLE_DECODE_TIMESTAMP = Win.guid("73a954d4-09e2-4861-befc-94bd97c08e6e");
    static final Pointer AUDIO_AVG_BYTES_PER_SECOND = Win.guid("1aab75c8-cfef-451c-ab95-ac034b8e1731");
    static final Pointer AUDIO_BITS_PER_SAMPLE = Win.guid("f2deb57f-40fa-4764-aa33-ed4f2d1ff669");
    static final Pointer AUDIO_BLOCK_ALIGNMENT = Win.guid("322de230-9eeb-43bd-ab7a-ff412251541d");
    static final Pointer AUDIO_NUM_CHANNELS = Win.guid("37e48bf5-645e-4c5b-89de-ada9e29b696a");
    static final Pointer AUDIO_SAMPLES_PER_SECOND = Win.guid("5faeeae7-0290-4c31-9e8a-c534f68d9dba");
    static final Pointer AVG_BITRATE = Win.guid("20332624-fb0d-4d9e-bd0d-cbf6786c102e");
    static final Pointer DEFAULT_STRIDE = Win.guid("644b4e48-1e02-4516-b0eb-c01ca9d49ac6");
    static final Pointer FRAME_RATE = Win.guid("c459a2e8-3d2c-4e44-b132-fee5156c7bb0");
    static final Pointer FRAME_SIZE = Win.guid("1652c33d-d6b2-4012-b834-72030849a37d");
    static final Pointer INTERLACE_MODE = Win.guid("e2724bb8-e676-4806-b4b2-a8d6efb44ccd");
    static final Pointer MAJOR_TYPE = Win.guid("48eba18e-f8c9-4687-bf11-0a74c9f96a8f");
    static final Pointer MAX_KEYFRAME_SPACING = Win.guid("c16eb52b-73a1-476f-8d62-839d6a020652");
    static final Pointer MPEG2_PROFILE = Win.guid("ad76a80b-2d5c-4e0b-b375-64e520137036");
    static final Pointer PIXEL_ASPECT_RATIO = Win.guid("c6376a1e-8d0a-4027-be45-6d9a0ad39bb6");
    static final Pointer SUBTYPE = Win.guid("f7e34c9a-42e8-4714-b74b-cb29d72c35e5");
    static final Pointer TRANSFER_FUNCTION = Win.guid("5fb0fce9-be5c-4935-a811-ec838f8eed93");
    static final Pointer VIDEO_NOMINAL_RANGE = Win.guid("c21b8ee5-b956-4071-8daf-325edf5cab11");
    static final Pointer VIDEO_PRIMARIES = Win.guid("dbfbe4d7-0740-4ee0-8192-850ab0e21935");
    static final Pointer YUV_MATRIX = Win.guid("3e23d450-2c75-4d25-a00e-b91670d12327");
    static final Pointer READWRITE_ENABLE_HARDWARE_TRANSFORMS = Win.guid("a634a91c-822b-41b9-a494-4de4643612b0");
    static final Pointer SOURCE_READER_ENABLE_ADVANCED_VIDEO_PROCESSING = Win.guid("0f81da2c-b537-4672-a8b2-a681b17307a3");
    static final Pointer TRANSCODE_CONTAINERTYPE = Win.guid("150ff23f-4abc-478b-ac4f-e1916fba1cca");
    static final Pointer MP4 = Win.guid("dc6cd05d-b9d0-40ef-bd35-fa622c1ab28a");
    static final Pointer PD_DURATION = Win.guid("6c990d33-bb8e-477a-8598-0d5d96fcd88a");
    static final Pointer H264 = format(0x34363248);
    static final Pointer NV12 = format(0x3231564E);
    static final Pointer RGB32 = format(22);
    static final Pointer PCM = format(1);
    static final Pointer AAC = format(0x1610);

    private static boolean started;

    private Media() {}

    private static Pointer format(int id) {
        return Win.guid(String.format("%08x-0000-0010-8000-00aa00389b71", id));
    }

    static synchronized void start() {
        Win.enter();
        if (!started) {
            Win.run("mfplat", "MFStartup", 0x00020070, 1);
            started = true;
        }
    }

    // ---- attributes -------------------------------------------------------------------------

    static Pointer attributes() {
        PointerByReference out = new PointerByReference();
        Win.run("mfplat", "MFCreateAttributes", out, 4);
        return out.getValue();
    }

    static void set(Pointer a, Pointer key, int v) {
        Win.must("SetUINT32", a, 21, key, v);
    }

    static void set(Pointer a, Pointer key, int high, int low) {
        Win.must("SetUINT64", a, 22, key, (long) high << 32 | low & 0xFFFFFFFFL);
    }

    static void set(Pointer a, Pointer key, Pointer guid) {
        Win.must("SetGUID", a, 24, key, guid);
    }

    static int getInt(Pointer a, Pointer key, int none) {
        IntByReference v = new IntByReference();
        return Win.call(a, 7, key, v) < 0 ? none : v.getValue();
    }

    static long getLong(Pointer a, Pointer key, long none) {
        LongByReference v = new LongByReference();
        return Win.call(a, 8, key, v) < 0 ? none : v.getValue();
    }

    static Pointer video(Pointer subtype, int w, int h, int fps) {
        Pointer t = Win.make("mfplat", "MFCreateMediaType");
        set(t, MAJOR_TYPE, TYPE_VIDEO);
        set(t, SUBTYPE, subtype);
        set(t, FRAME_SIZE, w, h);
        set(t, FRAME_RATE, fps, 1);
        set(t, PIXEL_ASPECT_RATIO, 1, 1);
        set(t, INTERLACE_MODE, 2);
        set(t, YUV_MATRIX, 1); // BT.709, limited range: what players expect
        set(t, VIDEO_NOMINAL_RANGE, 2);
        set(t, VIDEO_PRIMARIES, 2);
        set(t, TRANSFER_FUNCTION, 5);
        return t;
    }

    static Pointer sound(Pointer subtype) {
        Pointer t = Win.make("mfplat", "MFCreateMediaType");
        set(t, MAJOR_TYPE, TYPE_AUDIO);
        set(t, SUBTYPE, subtype);
        set(t, AUDIO_BITS_PER_SAMPLE, 16);
        set(t, AUDIO_SAMPLES_PER_SECOND, RATE);
        set(t, AUDIO_NUM_CHANNELS, 2);
        if (subtype == PCM) {
            set(t, AUDIO_BLOCK_ALIGNMENT, 4);
            set(t, AUDIO_AVG_BYTES_PER_SECOND, RATE * 4);
        }
        return t;
    }

    static Pointer sample(ByteBuffer data, long time, long duration) {
        int n = data.remaining();
        Pointer buffer = Win.make("mfplat", "MFCreateMemoryBuffer", n);
        PointerByReference to = new PointerByReference();
        Win.must("Lock", buffer, 3, to, Pointer.NULL, Pointer.NULL);
        to.getValue().getByteBuffer(0, n).put(data);
        Win.call(buffer, 4);
        Win.call(buffer, 6, n);
        Pointer s = Win.make("mfplat", "MFCreateSample");
        Win.must("AddBuffer", s, 42, buffer);
        Win.release(buffer);
        Win.call(s, 36, time);
        Win.call(s, 38, duration);
        return s;
    }

    private static final Pointer RANDOM_ACCESS = Win.guid("905a0fe1-bc53-11df-8c49-001e4fc686da");

    /** A file in memory. The writer closes its stream when it is done, so every use opens its own. */
    static final class MemoryFile {
        private final Pointer data;

        MemoryFile() {
            String kind = "Windows.Storage.Streams.InMemoryRandomAccessStream";
            Pointer name = Win.make("combase", "WindowsCreateString", new WString(kind), kind.length());
            Pointer made = Win.make("combase", "RoActivateInstance", name);
            Win.run("combase", "WindowsDeleteString", name);
            data = Win.get("QueryInterface", made, 0, RANDOM_ACCESS);
            Win.release(made);
        }

        Pointer open() {
            Pointer view = Win.get("CloneStream", data, 12);
            try {
                return Win.make("mfplat", "MFCreateMFByteStreamOnStreamEx", view);
            } finally {
                Win.release(view);
            }
        }

        long bytes() {
            LongByReference n = new LongByReference();
            Win.call(data, 6, n);
            return n.getValue();
        }

        void free() {
            Win.release(data);
        }
    }

    // ---- writing ----------------------------------------------------------------------------

    static final class Writer {
        private final Pointer writer;

        /** Into a file on disk (path) or in memory (file). */
        Writer(String path, Pointer file) {
            Pointer a = attributes();
            try {
                set(a, READWRITE_ENABLE_HARDWARE_TRANSFORMS, 1);
                set(a, TRANSCODE_CONTAINERTYPE, MP4);
                writer = Win.make("mfreadwrite", "MFCreateSinkWriterFromURL", path == null ? Pointer.NULL : new WString(path), file == null ? Pointer.NULL : file, a);
            } finally {
                Win.release(a);
            }
        }

        private int add(Pointer to, Pointer from) {
            IntByReference index = new IntByReference();
            Win.must("AddStream", writer, 3, to, index);
            Win.must("SetInputMediaType", writer, 4, index.getValue(), from, Pointer.NULL);
            return index.getValue();
        }

        /** Pictures to compress. */
        int addVideo(Pointer subtype, int w, int h, int fps, int bitsPerSecond) {
            Pointer to = video(H264, w, h, fps);
            Pointer from = video(subtype, w, h, fps);
            try {
                set(to, AVG_BITRATE, bitsPerSecond);
                set(to, MPEG2_PROFILE, 100);
                set(to, MAX_KEYFRAME_SPACING, fps);
                if (subtype == RGB32) {
                    set(from, DEFAULT_STRIDE, w * 4);
                }
                return add(to, from);
            } finally {
                Win.release(to);
                Win.release(from);
            }
        }

        /** Already compressed pictures, copied as they are. */
        int addCopy(Pointer type) {
            return add(type, type);
        }

        int addSound(boolean small) {
            Pointer to = sound(AAC);
            Pointer from = sound(PCM);
            try {
                set(to, AUDIO_AVG_BYTES_PER_SECOND, small ? 16000 : 24000);
                return add(to, from);
            } finally {
                Win.release(to);
                Win.release(from);
            }
        }

        void begin() {
            Win.must("BeginWriting", writer, 5);
        }

        /** Takes the sample over. */
        void write(int stream, Pointer sample) {
            try {
                Win.must("WriteSample", writer, 6, stream, sample);
            } finally {
                Win.release(sample);
            }
        }

        void finish() {
            try {
                Win.must("Finalize", writer, 11);
            } finally {
                Win.release(writer);
            }
        }

        void drop() {
            Win.release(writer);
        }
    }

    // ---- reading ----------------------------------------------------------------------------

    static final class Reader implements AutoCloseable {
        static final int VIDEO = 0xFFFFFFFC;
        static final int SOUND = 0xFFFFFFFD;
        private static final int SOURCE = 0xFFFFFFFF;
        private final Pointer reader;
        /** Time of the sample handed out last. */
        long time;

        Reader(String path, Pointer file) {
            Pointer a = attributes();
            try {
                set(a, SOURCE_READER_ENABLE_ADVANCED_VIDEO_PROCESSING, 1);
                reader = path != null ? Win.make("mfreadwrite", "MFCreateSourceReaderFromURL", new WString(path), a)
                        : Win.make("mfreadwrite", "MFCreateSourceReaderFromByteStream", file, a);
            } finally {
                Win.release(a);
            }
        }

        boolean has(int stream) {
            PointerByReference t = new PointerByReference();
            if (Win.call(reader, 5, stream, 0, t) < 0) {
                return false;
            }
            Win.release(t.getValue());
            return true;
        }

        void only(int stream) {
            Win.call(reader, 4, 0xFFFFFFFE, 0);
            Win.must("SetStreamSelection", reader, 4, stream, 1);
        }

        Pointer nativeType(int stream) {
            return Win.get("GetNativeMediaType", reader, 5, stream, 0);
        }

        Pointer currentType(int stream) {
            return Win.get("GetCurrentMediaType", reader, 6, stream);
        }

        void type(int stream, Pointer type) {
            Win.must("SetCurrentMediaType", reader, 7, stream, Pointer.NULL, type);
        }

        /** Hands the pictures out unpacked in this format and size. */
        void pictures(Pointer subtype, int w, int h) {
            Pointer t = Win.make("mfplat", "MFCreateMediaType");
            try {
                set(t, MAJOR_TYPE, TYPE_VIDEO);
                set(t, SUBTYPE, subtype);
                set(t, FRAME_SIZE, w, h);
                if (subtype == RGB32) {
                    set(t, DEFAULT_STRIDE, w * 4); // top line first
                }
                type(VIDEO, t);
            } finally {
                Win.release(t);
            }
        }

        void pcm() {
            Pointer t = sound(PCM);
            try {
                type(SOUND, t);
            } finally {
                Win.release(t);
            }
        }

        long duration() {
            Memory v = new Memory(24);
            v.clear();
            return Win.call(reader, 12, SOURCE, PD_DURATION, v) < 0 ? 0 : v.getLong(8);
        }

        void seek(long to) {
            Memory v = new Memory(24);
            v.clear();
            v.setShort(0, (short) 20); // VT_I8
            v.setLong(8, Math.max(0, to));
            Memory none = new Memory(16);
            none.clear();
            Win.must("SetCurrentPosition", reader, 8, none, v);
        }

        /** Next sample, or null at the end. */
        Pointer next(int stream) {
            IntByReference index = new IntByReference();
            IntByReference flags = new IntByReference();
            LongByReference at = new LongByReference();
            PointerByReference out = new PointerByReference();
            while (true) {
                Win.must("ReadSample", reader, 9, stream, 0, index, flags, at, out);
                if (out.getValue() != null) {
                    time = at.getValue();
                    return out.getValue();
                }
                if ((flags.getValue() & 2) != 0) {
                    return null;
                }
            }
        }

        @Override
        public void close() {
            Win.release(reader);
        }
    }

    interface Bytes {
        void use(ByteBuffer data);
    }

    /** Lets "use" look at a sample's data. */
    static void read(Pointer sample, Bytes use) {
        Pointer buffer = Win.get("ConvertToContiguousBuffer", sample, 41);
        try {
            PointerByReference at = new PointerByReference();
            IntByReference n = new IntByReference();
            Win.must("Lock", buffer, 3, at, Pointer.NULL, n);
            try {
                use.use(at.getValue().getByteBuffer(0, n.getValue()));
            } finally {
                Win.call(buffer, 4);
            }
        } finally {
            Win.release(buffer);
        }
    }

    static int[] size(Pointer type) {
        long s = getLong(type, FRAME_SIZE, 0);
        return new int[]{(int) (s >>> 32), (int) s};
    }

    /** Moves a sample in time, together with the time it has to be unpacked at. */
    static void shift(Pointer sample, long time, long by) {
        Win.call(sample, 36, time + by);
        long decode = getLong(sample, SAMPLE_DECODE_TIMESTAMP, Long.MIN_VALUE);
        if (decode != Long.MIN_VALUE) {
            Win.call(sample, 22, SAMPLE_DECODE_TIMESTAMP, decode + by);
        }
    }

    static boolean keyframe(Pointer sample) {
        return getInt(sample, SAMPLE_CLEAN_POINT, 0) != 0;
    }
}
