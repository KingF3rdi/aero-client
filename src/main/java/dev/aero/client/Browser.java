package dev.aero.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * The web page behind BrowserScreen: the Edge or Chrome that is already on the PC, running without a window and steered
 * over its DevTools protocol. It sends the page as pictures and takes mouse and keys. It has its own profile in the game
 * folder, so it never touches the player's normal browser.
 */
public final class Browser {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    /** Links that want a new tab open in place, there are no tabs here. */
    private static final String ONE_TAB = "window.open=function(u){if(u)location.href=u;return null};"
            + "document.addEventListener('click',function(e){var a=e.target&&e.target.closest&&e.target.closest('a[target]');"
            + "if(a&&a.target!=='_self')a.target='_self'},true);";

    public static volatile String url = "";
    /** Shown instead of the page while it is not empty. */
    public static volatile String status = "";
    private static final AtomicReference<NativeImage> FRAME = new AtomicReference<>();
    private static final Map<Integer, Consumer<JsonObject>> WAITING = new ConcurrentHashMap<>();

    private static Process proc;
    private static volatile WebSocket socket;
    private static CompletableFuture<?> sending = CompletableFuture.completedFuture(null);
    private static int nextId;
    private static volatile int session;
    private static volatile boolean closing;
    private static int width = 1280;
    private static int height = 720;
    private static String mainFrame = "";
    private static boolean hooked;

    private Browser() {}

    // ---- starting and stopping -----------------------------------------------------------------------------

    public static synchronized void start(String address) {
        closing = false;
        if (socket != null) {
            cast();
            return;
        }
        int mine = ++session;
        status = "Starting…";
        Thread t = new Thread(() -> {
            try {
                connect(mine, address);
            } catch (Exception e) {
                if (mine == session) {
                    stop();
                    status = e instanceof IOException && e.getMessage() != null ? e.getMessage() : "The browser did not start";
                }
            }
        }, "aero-browser");
        t.setDaemon(true);
        t.start();
    }

    private static void connect(int mine, String address) throws Exception {
        Path dir = MinecraftClient.getInstance().runDirectory.toPath().toAbsolutePath().normalize().resolve("aero-browser");
        Files.createDirectories(dir);
        Path portFile = dir.resolve("DevToolsActivePort");
        String page = Files.exists(portFile) ? page(portFile) : null; // one left over from a crash still owns the profile
        if (page == null) {
            Files.deleteIfExists(portFile);
            Process p = new ProcessBuilder(find(), "--headless=new", "--remote-debugging-port=0", "--user-data-dir=" + dir,
                    "--no-first-run", "--no-default-browser-check", "--disable-extensions", "--disable-sync",
                    "--window-size=" + width + "," + height, "about:blank")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            synchronized (Browser.class) {
                if (mine != session) {
                    kill(p);
                    return;
                }
                proc = p;
                if (!hooked) {
                    hooked = true;
                    Runtime.getRuntime().addShutdownHook(new Thread(Browser::stop));
                }
            }
            for (int i = 0; i < 100 && page == null; i++) {
                Thread.sleep(150);
                if (mine != session) {
                    return;
                }
                page = Files.exists(portFile) ? page(portFile) : null;
            }
        }
        if (page == null) {
            throw new IOException("The browser did not answer");
        }
        WebSocket ws = HTTP.newWebSocketBuilder().buildAsync(URI.create(page), new Listener()).get(10, java.util.concurrent.TimeUnit.SECONDS);
        synchronized (Browser.class) {
            if (mine != session) {
                ws.abort();
                return;
            }
            socket = ws;
            sending = CompletableFuture.completedFuture(null);
        }
        send("Page.enable", "{}");
        send("Browser.setDownloadBehavior", "{\"behavior\":\"deny\"}");
        JsonObject script = new JsonObject();
        script.addProperty("source", ONE_TAB);
        send("Page.addScriptToEvaluateOnNewDocument", script.toString());
        cast();
        go(address);
    }

    /** The address of the first page's DevTools socket, null while nothing answers. */
    private static String page(Path portFile) {
        try {
            int port = Integer.parseInt(Files.readAllLines(portFile).getFirst().trim());
            String body = HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json/list"))
                    .timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString()).body();
            for (JsonElement e : JsonParser.parseString(body).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                if ("page".equals(o.get("type").getAsString())) {
                    return o.get("webSocketDebuggerUrl").getAsString();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String find() throws IOException {
        for (String base : new String[]{System.getenv("ProgramFiles(x86)"), System.getenv("ProgramFiles"), System.getenv("LOCALAPPDATA")}) {
            if (base == null) {
                continue;
            }
            for (String exe : List.of("Microsoft/Edge/Application/msedge.exe", "Google/Chrome/Application/chrome.exe",
                    "BraveSoftware/Brave-Browser/Application/brave.exe")) {
                if (Files.isRegularFile(Path.of(base, exe))) {
                    return Path.of(base, exe).toString();
                }
            }
        }
        for (String exe : List.of("/usr/bin/chromium", "/usr/bin/chromium-browser", "/usr/bin/google-chrome",
                "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
                "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge")) {
            if (Files.isRegularFile(Path.of(exe))) {
                return exe;
            }
        }
        throw new IOException("Needs Edge or Chrome on this PC");
    }

    /** Stops the browser unless the screen is opened again within a few seconds. */
    public static void stopSoon() {
        closing = true;
        pause();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException ignored) {
            }
            if (closing) {
                stop();
            }
        }, "aero-browser-stop");
        t.setDaemon(true);
        t.start();
    }

    public static void stop() {
        WebSocket ws;
        Process p;
        synchronized (Browser.class) {
            session++;
            ws = socket;
            p = proc;
            socket = null;
            proc = null;
        }
        if (ws != null) {
            try { // asks nicely first, so logins and cookies are written to disk
                ws.sendText("{\"id\":0,\"method\":\"Browser.close\"}", true).get(500, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {
            }
        }
        if (p != null) {
            try {
                p.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
            }
            kill(p);
        }
        WAITING.clear();
        url = "";
        status = "";
        NativeImage old = FRAME.getAndSet(null);
        if (old != null) {
            old.close();
        }
    }

    private static void kill(Process p) {
        p.descendants().forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
    }

    // ---- the page ------------------------------------------------------------------------------------------

    /** Sets the page size in screen pixels. */
    public static void resize(int w, int h) {
        width = Math.max(200, w);
        height = Math.max(150, h);
        if (socket != null) {
            cast();
        }
    }

    private static void cast() {
        send("Emulation.setDeviceMetricsOverride", "{\"width\":" + width + ",\"height\":" + height + ",\"deviceScaleFactor\":1,\"mobile\":false}");
        send("Page.stopScreencast", "{}");
        send("Page.startScreencast", "{\"format\":\"jpeg\",\"quality\":85,\"maxWidth\":" + width + ",\"maxHeight\":" + height + "}");
    }

    /** Keeps the page (and its sound) running without sending pictures. */
    public static void pause() {
        send("Page.stopScreencast", "{}");
    }

    /** The newest picture, or null when nothing changed since the last call. The caller owns it. */
    public static NativeImage takeFrame() {
        return FRAME.getAndSet(null);
    }

    /** Opens an address, or searches for anything that is not one. */
    public static void go(String text) {
        JsonObject o = new JsonObject();
        o.addProperty("url", address(text));
        send("Page.navigate", o.toString());
    }

    static String address(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return "about:blank";
        }
        if (t.matches("(?i)https?://\\S+")) {
            return t;
        }
        if (t.matches("[^\\s/:]+\\.[^\\s/:.]{2,}(:\\d+)?(/\\S*)?")) {
            return "https://" + t;
        }
        return "https://www.google.com/search?q=" + java.net.URLEncoder.encode(t, java.nio.charset.StandardCharsets.UTF_8);
    }

    public static void back() {
        run("history.back()", null);
    }

    public static void forward() {
        run("history.forward()", null);
    }

    public static void reload() {
        send("Page.reload", "{}");
    }

    /** Runs a script in the page; the result (as text) goes to {@code then}. */
    public static void run(String js, Consumer<String> then) {
        JsonObject o = new JsonObject();
        o.addProperty("expression", js);
        o.addProperty("returnByValue", true);
        send("Runtime.evaluate", o.toString(), then == null ? null : r -> {
            JsonObject res = r.has("result") ? r.getAsJsonObject("result").getAsJsonObject("result") : null;
            if (res != null && res.has("value") && res.get("value").isJsonPrimitive()) {
                then.accept(res.get("value").getAsString());
            }
        });
    }

    // ---- input ---------------------------------------------------------------------------------------------

    /** type: mouseMoved, mousePressed, mouseReleased; held = the pressed buttons as bits (1 left, 2 right, 4 middle). */
    public static void mouse(String type, int x, int y, int button, int held, int clicks, int mods) {
        String b = switch (button) {
            case 0 -> "left";
            case 1 -> "right";
            case 2 -> "middle";
            default -> "none";
        };
        send("Input.dispatchMouseEvent", "{\"type\":\"" + type + "\",\"x\":" + x + ",\"y\":" + y + ",\"button\":\"" + b + "\",\"buttons\":" + held
                + ",\"clickCount\":" + clicks + ",\"modifiers\":" + mods + "}");
    }

    public static void wheel(int x, int y, double dx, double dy) {
        send("Input.dispatchMouseEvent", "{\"type\":\"mouseWheel\",\"x\":" + x + ",\"y\":" + y + ",\"deltaX\":" + dx + ",\"deltaY\":" + dy + "}");
    }

    /** vk = Windows key code, key = the DOM name of the key. */
    public static void key(boolean down, int vk, String key, int mods, String command) {
        JsonObject o = new JsonObject();
        boolean enter = vk == 13;
        o.addProperty("type", !down ? "keyUp" : enter ? "keyDown" : "rawKeyDown");
        o.addProperty("windowsVirtualKeyCode", vk);
        o.addProperty("key", key);
        o.addProperty("code", key.length() == 1 && Character.isLetter(key.charAt(0)) ? "Key" + key.toUpperCase(java.util.Locale.ROOT) : key);
        o.addProperty("modifiers", mods);
        if (down && enter) {
            o.addProperty("text", "\r");
        }
        if (down && command != null) {
            JsonArray a = new JsonArray();
            a.add(command);
            o.add("commands", a);
        }
        send("Input.dispatchKeyEvent", o.toString());
    }

    public static void text(String s, boolean typed) {
        JsonObject o = new JsonObject();
        o.addProperty("text", s);
        if (typed) {
            o.addProperty("type", "char");
        }
        send(typed ? "Input.dispatchKeyEvent" : "Input.insertText", o.toString());
    }

    // ---- the DevTools socket -------------------------------------------------------------------------------

    private static void send(String method, String params) {
        send(method, params, null);
    }

    private static synchronized void send(String method, String params, Consumer<JsonObject> then) {
        WebSocket ws = socket;
        if (ws == null) {
            return;
        }
        int id = ++nextId;
        if (then != null) {
            WAITING.put(id, then);
        }
        String msg = "{\"id\":" + id + ",\"method\":\"" + method + "\",\"params\":" + params + "}";
        // the socket takes one message at a time
        sending = sending.handle((a, b) -> null).thenCompose(x -> ws.sendText(msg, true));
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder part = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            part.append(data);
            if (last) {
                String msg = part.toString();
                part.setLength(0);
                if (ws == socket) {
                    try {
                        receive(msg);
                    } catch (Exception ignored) { // one bad message must not end the connection
                    }
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            lost(ws);
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            lost(ws);
        }

        private static void lost(WebSocket ws) {
            if (ws == socket) {
                stop();
                status = "The browser was closed";
            }
        }
    }

    private static void receive(String msg) throws IOException {
        JsonObject o = JsonParser.parseString(msg).getAsJsonObject();
        if (o.has("id")) {
            Consumer<JsonObject> then = WAITING.remove(o.get("id").getAsInt());
            if (then != null) {
                then.accept(o);
            }
            return;
        }
        JsonObject p = o.getAsJsonObject("params");
        switch (o.get("method").getAsString()) {
            case "Page.screencastFrame" -> {
                send("Page.screencastFrameAck", "{\"sessionId\":" + p.get("sessionId").getAsInt() + "}");
                NativeImage old = FRAME.getAndSet(decode(Base64.getDecoder().decode(p.get("data").getAsString())));
                if (old != null) {
                    old.close();
                }
                status = "";
            }
            case "Page.frameNavigated" -> {
                JsonObject f = p.getAsJsonObject("frame");
                if (!f.has("parentId")) {
                    mainFrame = f.get("id").getAsString();
                    url = f.get("url").getAsString();
                }
            }
            case "Page.navigatedWithinDocument" -> {
                if (mainFrame.equals(p.get("frameId").getAsString())) {
                    url = p.get("url").getAsString();
                }
            }
            // a dialog would freeze the page: alerts are closed, questions are answered with no
            case "Page.javascriptDialogOpening" -> send("Page.handleJavaScriptDialog",
                    "{\"accept\":" + List.of("alert", "beforeunload").contains(p.get("type").getAsString()) + "}");
            default -> {
            }
        }
    }

    /** PNG or JPEG to an image (the game's own reader only takes PNG). */
    public static NativeImage decode(byte[] bytes) throws IOException {
        ByteBuffer in = MemoryUtil.memAlloc(bytes.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            in.put(bytes).flip();
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            ByteBuffer px = STBImage.stbi_load_from_memory(in, w, h, stack.mallocInt(1), 4);
            if (px == null) {
                throw new IOException("Could not read the picture");
            }
            return new NativeImage(NativeImage.Format.RGBA, w.get(0), h.get(0), true, MemoryUtil.memAddress(px));
        } finally {
            MemoryUtil.memFree(in);
        }
    }
}
