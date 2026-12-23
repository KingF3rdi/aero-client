package dev.aero.client.module;

import dev.aero.client.config.ClientConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sets of PvP and HUD modules for one way of fighting. A preset only switches on what was off, and only that goes off
 * again when you change or leave it, so modules you turned on yourself are never touched.
 */
public final class FightPresets {
    public static final Map<String, List<String>> SETS = new LinkedHashMap<>();

    static {
        SETS.put("Sword", List.of("Target HUD", "Reach Display", "Combo", "CPS", "Armor HUD", "Low Health Warning"));
        SETS.put("Axe", List.of("Target HUD", "Reach Display", "Cooldown HUD", "Shield Tweaks", "Armor HUD", "Low Health Warning"));
        SETS.put("Crystal", List.of("Target HUD", "Totem Counter", "Item Counter", "Cooldown HUD", "Armor HUD", "Optimizer"));
        SETS.put("Mace", List.of("Target HUD", "Cooldown HUD", "Totem Counter", "Item Counter", "Armor HUD", "Optimizer"));
        SETS.put("UHC", List.of("Target HUD", "Item Counter", "Potion HUD", "Saturation Overlay", "Armor HUD", "Low Health Warning"));
        SETS.put("Cart", List.of("Target HUD", "TNT Timer", "Totem Counter", "Item Counter", "Cooldown HUD", "Armor HUD"));
    }

    private FightPresets() {}

    public static String[] names() {
        return SETS.keySet().toArray(new String[0]);
    }

    private static List<String> set(ClientConfig c) {
        List<String> own = c.fightSets == null ? null : c.fightSets.get(c.fightPreset);
        return own != null ? own : SETS.getOrDefault(c.fightPreset, List.of());
    }

    /** Switches off what the last preset switched on, then (when the module is on) applies the chosen one. */
    public static void apply(ClientConfig c, List<Module> all) {
        List<String> on = c.fightOn == null ? List.of() : c.fightOn;
        for (Module m : all) {
            if (on.contains(m.name) && m.enabled()) {
                m.setEnabled(false);
            }
        }
        List<String> now = new ArrayList<>();
        if (c.fightPresets) {
            List<String> want = set(c);
            for (Module m : all) {
                if (want.contains(m.name) && usable(m) && !m.enabled()) {
                    m.setEnabled(true);
                    now.add(m.name);
                }
            }
        }
        c.fightOn = now;
    }

    /** Remembers every PvP and HUD module that is on right now as the chosen preset. */
    static void save(ClientConfig c, List<Module> all) {
        List<String> names = new ArrayList<>();
        for (Module m : all) {
            if (usable(m) && m.enabled()) {
                names.add(m.name);
            }
        }
        if (c.fightSets == null) {
            c.fightSets = new java.util.HashMap<>();
        }
        c.fightSets.put(c.fightPreset, names);
    }

    private static boolean usable(Module m) {
        return (m.category == Category.PVP || m.category == Category.HUD) && !m.name.equals("Fight Presets");
    }

    public static void next(ClientConfig c, List<Module> all) {
        List<String> n = List.of(names());
        c.fightPreset = n.get((n.indexOf(c.fightPreset) + 1) % n.size());
        c.fightPresets = true;
        apply(c, all);
    }
}
