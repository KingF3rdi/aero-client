package dev.aero.client.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aero.client.AeroClient;
import dev.aero.client.ServerProfiles;
import dev.aero.client.config.ClientConfig;
import dev.aero.client.social.AeroApi;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Profiles page of the menu: Saved (setups on this PC) and Public (setups other Aero players shared on the Aero server).
 * Loading a public one keeps everything personal (server, cosmetics, Discord) from your own config.
 */
final class ProfilesPanel {
    private static final int TEXT = UiDraw.TEXT;
    private static final int MUTED = UiDraw.MUTED;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();

    private record Preset(int id, String name, String owner, String ownerUuid) {}

    private final MinecraftClient client = MinecraftClient.getInstance();
    private final TextRenderer textRenderer = client.textRenderer;
    private String draft = "";
    private boolean draftFocus;
    private List<String> profiles = ClientConfig.listProfiles();
    private int tab;
    private volatile List<Preset> presets;
    private volatile String status = "";
    private int scroll;
    /** Page rectangle, set by render. */
    private int x;
    private int y;
    private int w;
    private int h;

    private void fetchPresets() {
        status = "Loading…";
        String base = AeroApi.base();
        Thread t = new Thread(() -> {
            try {
                HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(base + "/api/presets"))
                        .timeout(Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofString());
                List<Preset> out = new ArrayList<>();
                for (JsonElement e : JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("presets")) {
                    JsonObject o = e.getAsJsonObject();
                    out.add(new Preset(o.get("id").getAsInt(), o.get("name").getAsString(), o.get("owner").getAsString(),
                            o.get("ownerUuid").getAsString()));
                }
                presets = out;
                status = out.isEmpty() ? "Nobody shared a profile yet." : "";
            } catch (Exception e) {
                status = "Aero server not reachable";
            }
        }, "aero-presets");
        t.setDaemon(true);
        t.start();
    }

    private void loadPreset(Preset p) {
        status = "Loading " + p.name() + "…";
        String base = AeroApi.base();
        Thread t = new Thread(() -> {
            try {
                HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(base + "/api/presets/" + p.id() + ".json"))
                        .timeout(Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofString());
                client.execute(() -> {
                    ClientConfig cfg = r.statusCode() == 200 ? AeroClient.CONFIG.withPublicPreset(r.body()) : null;
                    if (cfg != null) {
                        ServerProfiles.replace(cfg);
                        status = "Loaded " + p.name() + " by " + p.owner();
                    } else {
                        status = "Couldn't load that profile";
                    }
                });
            } catch (Exception e) {
                status = "Aero server not reachable";
            }
        }, "aero-presets");
        t.setDaemon(true);
        t.start();
    }

    private void publish() {
        String token = AeroApi.authToken();
        if (draft.isBlank()) {
            status = "Type a name first";
            return;
        }
        if (token == null) {
            status = "Not connected to the Aero server yet";
            return;
        }
        String name = draft.trim();
        String body = AeroClient.CONFIG.publicJson();
        String base = AeroApi.base();
        status = "Sharing…";
        Thread t = new Thread(() -> {
            try {
                HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(base + "/api/presets?name="
                                + URLEncoder.encode(name, StandardCharsets.UTF_8))).timeout(Duration.ofSeconds(8))
                        .header("authorization", "Bearer " + token).header("content-type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 200) {
                    status = "Shared as " + name;
                    draft = "";
                    fetchPresets();
                } else {
                    status = JsonParser.parseString(r.body()).getAsJsonObject().get("error").getAsString();
                }
            } catch (Exception e) {
                status = "Aero server not reachable";
            }
        }, "aero-presets");
        t.setDaemon(true);
        t.start();
    }

    private void deletePreset(Preset p) {
        String token = AeroApi.authToken();
        if (token == null) {
            return;
        }
        String base = AeroApi.base();
        Thread t = new Thread(() -> {
            try {
                HTTP.send(HttpRequest.newBuilder(URI.create(base + "/api/presets/" + p.id())).timeout(Duration.ofSeconds(8))
                        .header("authorization", "Bearer " + token).DELETE().build(), HttpResponse.BodyHandlers.discarding());
                fetchPresets();
            } catch (Exception ignored) {
            }
        }, "aero-presets");
        t.setDaemon(true);
        t.start();
    }

    private boolean mine(Preset p) {
        var mc = client;
        return mc != null && mc.getSession().getUuidOrNull() != null
                && p.ownerUuid().equalsIgnoreCase(mc.getSession().getUuidOrNull().toString());
    }

    void render(DrawContext context, int mx, int my, int px, int py, int pw, int ph) {
        x = px;
        y = py;
        w = pw;
        h = ph;
        String[] tabs = {"Saved", "Public"};
        for (int i = 0; i < 2; i++) {
            int tx = x + i * 64;
            UiDraw.row(context, tx, y, 60, 20, inside(mx, my, tx, y, 60, 20), tab == i ? 1f : 0f);
            context.drawText(textRenderer, tabs[i], tx + (60 - textRenderer.getWidth(tabs[i])) / 2, y + 6, tab == i ? TEXT : MUTED, false);
        }
        if (tab == 0) {
            drawAuto(context, mx, my);
        }
        String info = !status.isEmpty() ? status : tab == 0 ? "Setups saved on this PC. Click one to load it." : "Setups other Aero players shared.";
        context.drawText(textRenderer, info, x + 138, y + 6, MUTED, false);

        UiDraw.field(context, x, y + 28, w - 78, 20, draftFocus);
        String shown = draft.isEmpty() && !draftFocus ? (tab == 0 ? "New profile name" : "Share yours as…") : draft + (draftFocus ? "|" : "");
        context.drawText(textRenderer, shown, x + 8, y + 34, draft.isEmpty() && !draftFocus ? MUTED : TEXT, false);
        UiDraw.row(context, x + w - 70, y + 28, 70, 20, inside(mx, my, x + w - 70, y + 28, 70, 20), 1f);
        String bl = tab == 0 ? "Save" : "Share";
        context.drawText(textRenderer, bl, x + w - 70 + (70 - textRenderer.getWidth(bl)) / 2, y + 34, TEXT, false);

        int top = y + listY();
        List<Preset> shared = shared();
        int count = tab == 0 ? profiles.size() : shared.size();
        scroll = Math.max(0, Math.min(scroll, count * ROW_H - (h - listY())));
        context.enableScissor(x, top, x + w, y + h);
        try {
            int ry = top - scroll;
            for (int i = 0; i < count; i++, ry += ROW_H) {
                Preset p = tab == 1 ? shared.get(i) : null;
                boolean hover = my >= top && my < y + h && inside(mx, my, x, ry, w, ROW_H - 4);
                UiDraw.row(context, x, ry, w, ROW_H - 4, hover, 0f);
                LineIcons.draw(context, "layers", x + 8, ry + 6, 12, UiDraw.accent());
                String name = p == null ? profiles.get(i) : p.name();
                context.drawText(textRenderer, name, x + 28, ry + 8, TEXT, false);
                String used = p == null ? ServerProfiles.usedOn(name) : "";
                if (!used.isEmpty()) {
                    context.drawText(textRenderer, "auto on " + used, x + 36 + textRenderer.getWidth(name), ry + 8, UiDraw.accent(), false);
                }
                if (p != null) {
                    context.drawText(textRenderer, "by " + p.owner(), x + 36 + textRenderer.getWidth(name), ry + 8, MUTED, false);
                }
                if (p == null || mine(p)) {
                    context.drawText(textRenderer, "×", x + w - 16, ry + 8, hover && mx >= x + w - 26 ? 0xFFF05252 : MUTED, false);
                }
                if (hover && mx < x + w - 26) {
                    context.drawText(textRenderer, "Load", x + w - 34 - textRenderer.getWidth("Load"), ry + 8, UiDraw.accent(), false);
                }
            }
            if (tab == 0 && profiles.isEmpty()) {
                context.drawText(textRenderer, "No saved profiles yet.", x + 4, top + 4, MUTED, false);
            }
        } finally {
            context.disableScissor();
        }
    }

    private static final int LIST_Y = 58;
    private static final int AUTO_H = 32;

    private int listY() {
        return tab == 0 ? LIST_Y + AUTO_H : LIST_Y;
    }

    /** The auto profile switch, with what is remembered for the server you are on. */
    private void drawAuto(DrawContext c, int mx, int my) {
        int ay = y + LIST_Y - 2;
        UiDraw.row(c, x, ay, w, AUTO_H - 4, inside(mx, my, x, ay, w, AUTO_H - 4), 0f);
        c.drawText(textRenderer, "Auto profiles", x + 9, ay + 5, TEXT, false);
        String server = ServerProfiles.server();
        var here = ServerProfiles.here();
        String desc = "Each server gets back the profile and Fight Preset you picked there. Elsewhere you keep your normal setup.";
        if (here != null) {
            desc = server + ": " + (here.profile == null ? "" : here.profile) + (here.profile != null && here.preset != null ? ", " : "")
                    + (here.preset == null ? "" : "Fight Preset " + here.preset);
            UiDraw.row(c, x + w - 98, ay + 5, 56, 17, inside(mx, my, x + w - 98, ay + 5, 56, 17), 0f);
            c.drawText(textRenderer, "Forget", x + w - 70 - textRenderer.getWidth("Forget") / 2, ay + 10, TEXT, false);
        } else if (server != null) {
            desc = "Load a profile now and " + server + " gets it every time you join.";
        }
        c.drawText(textRenderer, textRenderer.trimToWidth(desc, w - (here != null ? 112 : 50)), x + 9, ay + 15, MUTED, false);
        UiDraw.toggle(c, x + w - 36, ay + 6, ServerProfiles.on());
    }
    private static final int ROW_H = 28;

    /** One consistent list per draw or click; the loader thread may swap the field at any time. */
    private List<Preset> shared() {
        List<Preset> p = presets;
        return p == null ? List.of() : p;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void save() {
        if (draft.isBlank()) {
            return;
        }
        if (tab == 1) {
            publish();
            return;
        }
        AeroClient.CONFIG.saveAsProfile(draft);
        draft = "";
        draftFocus = false;
        profiles = ClientConfig.listProfiles();
        status = "Saved";
    }

    void click(int mx, int my) {
        draftFocus = inside(mx, my, x, y + 28, w - 78, 20);
        for (int i = 0; i < 2; i++) {
            if (inside(mx, my, x + i * 64, y, 60, 20)) {
                tab = i;
                scroll = 0;
                status = "";
                if (i == 1) {
                    fetchPresets();
                }
                return;
            }
        }
        if (inside(mx, my, x + w - 70, y + 28, 70, 20)) {
            save();
            return;
        }
        if (tab == 0 && inside(mx, my, x, y + LIST_Y - 2, w, AUTO_H - 4)) {
            if (ServerProfiles.here() != null && inside(mx, my, x + w - 98, y + LIST_Y + 3, 56, 17)) {
                ServerProfiles.forgetHere();
            } else {
                ServerProfiles.setOn(!ServerProfiles.on());
            }
            return;
        }
        int top = y + listY();
        List<Preset> shared = shared();
        int i = (my - top + scroll) / ROW_H;
        if (!inside(mx, my, x, top, w, h - listY()) || i >= (tab == 0 ? profiles.size() : shared.size())) {
            return;
        }
        boolean delete = mx >= x + w - 26;
        if (tab == 0) {
            String name = profiles.get(i);
            if (delete) {
                ClientConfig.deleteProfile(name);
                ServerProfiles.profileDeleted(name);
                profiles = ClientConfig.listProfiles();
                return;
            }
            status = ServerProfiles.pick(name);
        } else if (delete && mine(shared.get(i))) {
            deletePreset(shared.get(i));
        } else {
            loadPreset(shared.get(i));
        }
    }

    void scroll(double amount) {
        scroll -= (int) (amount * 16); // clamped when drawn
    }

    /** Keys while the name field has focus. */
    boolean key(int key) {
        if (!draftFocus) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !draft.isEmpty()) {
            draft = draft.substring(0, draft.length() - 1);
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            draftFocus = false;
        }
        return true;
    }

    boolean type(int cp) {
        if (!draftFocus || cp < 32 || cp == 127 || draft.length() >= 24) {
            return draftFocus;
        }
        draft += Character.toString(cp);
        return true;
    }
}
