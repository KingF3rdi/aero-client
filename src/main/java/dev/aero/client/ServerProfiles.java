package dev.aero.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.aero.client.config.ClientConfig;
import dev.aero.client.module.FightPresets;
import dev.aero.client.ui.Notifications;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Auto profiles: the saved profile and Fight Preset picked on a server come back when you join it again.
 * A server's profile is only borrowed: your normal setup waits in its own file and returns when you leave, and what you
 * changed on the server is kept in that profile. The waiting file also brings the setup back after a crash.
 */
public final class ServerProfiles {
    /** What belongs to one server; preset is null, "Off" or a Fight Preset. */
    public static final class Memory {
        public String profile;
        public String preset;
    }

    private static final class State {
        boolean on = true;
        /** The borrowed profile that is loaded right now, or null. */
        String active;
        Map<String, Memory> servers = new TreeMap<>();
    }

    private static final String OFF = "Off";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static State state = new State();
    /** The server you are on, or null. */
    private static String server;
    private static String lastPreset;

    private ServerProfiles() {}

    private static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }

    private static Path stateFile() {
        return file("aero-client-servers.json");
    }

    private static Path normalFile() {
        return file("aero-client-normal.json");
    }

    static void register() {
        try {
            State s = GSON.fromJson(Files.readString(stateFile()), State.class);
            if (s != null) {
                state = s;
            }
        } catch (Exception ignored) { // first start or a broken file
        }
        if (state.servers == null) {
            state.servers = new TreeMap<>();
        }
        giveBack(false); // the game crashed or was killed on a server
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
            var info = handler.getServerInfo();
            join(info == null || mc.isInSingleplayer() ? null : info.address);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(ServerProfiles::leave));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            leave();
            dev.aero.client.clip.Clips.stop();
        });
    }

    private static void save() {
        try {
            Files.writeString(stateFile(), GSON.toJson(state));
        } catch (Exception ignored) {
        }
    }

    static String key(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        String a = address.trim().toLowerCase(Locale.ROOT);
        a = a.endsWith(":25565") ? a.substring(0, a.length() - 6) : a;
        return a.endsWith(".") ? a.substring(0, a.length() - 1) : a;
    }

    static void join(String address) {
        String now = key(address);
        if (now != null && now.equals(server)) {
            return; // networks send a new join for every lobby and arena
        }
        leave();
        server = now;
        Memory m = now == null || !state.on ? null : state.servers.get(now);
        if (m != null) {
            String loaded = m.profile != null && borrow(m.profile) ? m.profile : null;
            boolean preset = m.preset != null && !m.preset.equals(preset());
            if (preset) {
                ClientConfig c = AeroClient.CONFIG;
                c.fightPresets = !OFF.equals(m.preset);
                if (c.fightPresets) {
                    c.fightPreset = m.preset;
                }
                FightPresets.apply(c, AeroClient.MODULES.all);
                c.save();
            }
            if (loaded != null) {
                Notifications.show("Profile: " + loaded, true);
            } else if (preset) {
                Notifications.show("Preset: " + m.preset, !OFF.equals(m.preset));
            }
        }
        lastPreset = preset();
    }

    static void leave() {
        server = null;
        giveBack(true);
    }

    private static String preset() {
        ClientConfig c = AeroClient.CONFIG;
        return c.fightPresets ? c.fightPreset : OFF;
    }

    /** Remembers the Fight Preset as soon as it is changed on a server, however that was done. */
    static void tick() {
        if (server == null || !state.on || lastPreset == null || lastPreset.equals(preset())) {
            return;
        }
        lastPreset = preset();
        memory().preset = lastPreset;
        save();
    }

    private static Memory memory() {
        return state.servers.computeIfAbsent(server, k -> new Memory());
    }

    /** Loads a profile for this server and puts the normal setup aside first. */
    private static boolean borrow(String name) {
        if (!name.equals(state.active)) {
            keepChanges();
        }
        ClientConfig profile = ClientConfig.loadProfile(name);
        if (profile == null) {
            return false;
        }
        if (state.active == null) {
            try {
                Files.writeString(normalFile(), AeroClient.CONFIG.toJson());
            } catch (Exception e) {
                return false; // never load over a setup that could not be put aside
            }
        }
        state.active = name;
        save();
        profile.takePersonal(AeroClient.CONFIG);
        AeroClient.switchConfig(profile);
        return true;
    }

    /** What was changed while the profile was loaded goes into the profile. */
    private static void keepChanges() {
        if (state.active != null && ClientConfig.listProfiles().contains(state.active)) {
            AeroClient.CONFIG.saveAsProfile(state.active);
        }
    }

    /** Ends borrowing: the profile keeps its changes, the normal setup comes back. */
    private static void giveBack(boolean keep) {
        if (state.active == null) {
            return;
        }
        ClientConfig normal = ClientConfig.read(normalFile());
        if (normal != null) {
            if (keep) { // not after a crash: a config that failed to load would overwrite the profile
                keepChanges();
            }
            normal.takePersonal(AeroClient.CONFIG);
            AeroClient.switchConfig(normal);
        }
        forgetNormal();
    }

    private static void forgetNormal() {
        state.active = null;
        save();
        try {
            Files.deleteIfExists(normalFile());
        } catch (Exception ignored) {
        }
    }

    // ---- Profiles page -------------------------------------------------------------------------------------

    /** A saved profile was picked by hand; returns the line to show. */
    public static String pick(String name) {
        if (server != null && state.on) {
            if (!borrow(name)) {
                return "Couldn't load that profile";
            }
            Memory m = memory();
            m.profile = name;
            m.preset = lastPreset = preset(); // the profile's own, not one remembered before
            save();
            return "Switched to " + name + ", also next time on " + server;
        }
        ClientConfig loaded = ClientConfig.loadProfile(name);
        if (loaded == null) {
            return "Couldn't load that profile";
        }
        replace(loaded);
        return "Switched to " + name;
    }

    /** Loads a setup for good: what was borrowed gets its changes, and the old normal setup is gone. */
    public static void replace(ClientConfig config) {
        keepChanges();
        if (state.active != null) {
            forgetNormal();
        }
        AeroClient.switchConfig(config);
        lastPreset = preset();
    }

    public static boolean on() {
        return state.on;
    }

    public static void setOn(boolean on) {
        state.on = on;
        lastPreset = preset();
        save();
    }

    public static String server() {
        return server;
    }

    public static Memory here() {
        return server == null ? null : state.servers.get(server);
    }

    public static void forgetHere() {
        state.servers.remove(server);
        save();
    }

    /** "mc.example.net", "3 servers" or "" for a profile nobody uses automatically. */
    public static String usedOn(String profile) {
        String first = "";
        int n = 0;
        for (var e : state.servers.entrySet()) {
            if (profile.equals(e.getValue().profile)) {
                first = e.getKey();
                n++;
            }
        }
        return n > 1 ? n + " servers" : first;
    }

    public static void profileDeleted(String profile) {
        for (Memory m : state.servers.values()) {
            if (profile.equals(m.profile)) {
                m.profile = null;
            }
        }
        state.servers.values().removeIf(m -> m.profile == null && m.preset == null);
        save();
    }
}
