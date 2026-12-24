package dev.aero.client.clip;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;

/** The few Windows calls clips need: COM objects are called by the position of a method in their table. */
final class Win {
    static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");

    private Win() {}

    static final class Failed extends RuntimeException {
        final int code;

        Failed(String what, int code) {
            super(what + " failed: 0x" + Integer.toHexString(code));
            this.code = code;
        }
    }

    static Pointer guid(String s) {
        String h = s.replace("-", "");
        Memory m = new Memory(16);
        m.setInt(0, (int) Long.parseLong(h.substring(0, 8), 16));
        m.setShort(4, (short) Integer.parseInt(h.substring(8, 12), 16));
        m.setShort(6, (short) Integer.parseInt(h.substring(12, 16), 16));
        for (int i = 0; i < 8; i++) {
            m.setByte(8 + i, (byte) Integer.parseInt(h.substring(16 + i * 2, 18 + i * 2), 16));
        }
        return m;
    }

    static int call(Pointer com, int method, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = com;
        System.arraycopy(args, 0, all, 1, args.length);
        return Function.getFunction(com.getPointer(0).getPointer(method * 8L)).invokeInt(all);
    }

    static void must(String what, Pointer com, int method, Object... args) {
        check(what, call(com, method, args));
    }

    static void check(String what, int code) {
        if (code < 0) {
            throw new Failed(what, code);
        }
    }

    /** Calls a method whose last argument hands out an object. */
    static Pointer get(String what, Pointer com, int method, Object... args) {
        PointerByReference out = new PointerByReference();
        Object[] all = java.util.Arrays.copyOf(args, args.length + 1);
        all[args.length] = out;
        must(what, com, method, all);
        return out.getValue();
    }

    /** Same for a plain function of a library. */
    static Pointer make(String library, String function, Object... args) {
        PointerByReference out = new PointerByReference();
        Object[] all = java.util.Arrays.copyOf(args, args.length + 1);
        all[args.length] = out;
        run(library, function, all);
        return out.getValue();
    }

    static void run(String library, String function, Object... args) {
        check(function, NativeLibrary.getInstance(library).getFunction(function).invokeInt(args));
    }

    static void release(Pointer com) {
        if (com != null) {
            call(com, 2);
        }
    }

    /** Every thread that touches these objects says so once. */
    static void enter() {
        NativeLibrary.getInstance("ole32").getFunction("CoInitializeEx").invokeInt(new Object[]{Pointer.NULL, 0});
    }
}
