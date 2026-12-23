package dev.aero.client;

import dev.aero.client.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Follows one fight from the first hit to its end and keeps the numbers for the Fight Recap card. A hit counts once the
 * server confirms it (the victim flashes red), so swings that did nothing are left out.
 */
public final class FightRecap {
    /** A finished fight; result is "Won", "Lost" or "Fight over". */
    public record Result(String result, String foe, SkinTextures skin, int hits, int taken, int combo, double reach,
                         int foePops, int ownPops, int seconds) {}

    private static final class Foe {
        LivingEntity entity;
        int hurt;
        /** Your attack that has not been confirmed yet. */
        long attackedAt;
        double reach;
        int hits;
        boolean dead;
    }

    private static final long CONFIRM_MS = 700; // room for a high ping

    private static final Map<UUID, Foe> FOES = new LinkedHashMap<>();
    private static net.minecraft.world.World world;
    private static long startedAt;
    private static long lastAt;
    private static int hits;
    private static int reaches;
    private static int taken;
    private static int combo;
    private static int bestCombo;
    private static double reachSum;
    private static int foePops;
    private static int ownPops;
    private static int ownHurt;

    private static Result last;
    /** How long the card has been on screen; it waits while a menu is open. */
    private static long shownMs = Long.MAX_VALUE;
    private static long shownAt;

    private FightRecap() {}

    private static boolean counts(LivingEntity e) {
        ClientConfig c = AeroClient.CONFIG;
        return c.fightRecap && e != MinecraftClient.getInstance().player && (!c.recapPlayersOnly || e instanceof PlayerEntity);
    }

    private static Foe foe(LivingEntity e) {
        long now = System.currentTimeMillis();
        if (FOES.isEmpty()) {
            startedAt = lastAt = now;
            hits = reaches = taken = combo = bestCombo = foePops = ownPops = 0;
            reachSum = 0;
        }
        Foe f = FOES.computeIfAbsent(e.getUuid(), k -> new Foe());
        if (f.entity != e) { // new, or back after leaving your view
            f.entity = e;
            f.hurt = e.hurtTime;
            f.dead = false;
        }
        return f;
    }

    static void onAttack(LivingEntity victim, double reach) {
        if (!counts(victim) || victim.isDead()) {
            return;
        }
        Foe f = foe(victim);
        f.attackedAt = System.currentTimeMillis();
        f.reach = reach;
    }

    static void onPop(LivingEntity e) {
        if (FOES.isEmpty()) {
            return;
        }
        if (e == MinecraftClient.getInstance().player) {
            ownPops++;
        } else if (FOES.containsKey(e.getUuid())) {
            foePops++;
        }
    }

    /** A chat line says you killed someone: some servers never show the death itself. */
    public static void onKillLine(String line) {
        for (Foe f : FOES.values()) {
            if (line.contains(f.entity.getName().getString())) {
                f.dead = true;
            }
        }
    }

    /** Servers for old versions don't say where damage came from. */
    private static boolean byNobody(net.minecraft.entity.damage.DamageSource s) {
        return s == null || s.getAttacker() == null && s.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC);
    }

    static void tick(MinecraftClient mc) {
        ClientConfig c = AeroClient.CONFIG;
        if (c.fightRecap && mc.player != null && c.recapKey > 0) {
            boolean down = Keys.down(mc, c.recapKey);
            if (down && !keyDown && mc.currentScreen == null && last != null) {
                shownMs = shown() ? Long.MAX_VALUE : 0; // the same key hides it again
            }
            keyDown = down;
        }
        if (mc.player == null || mc.world != world) {
            if (mc.player == null && mc.world != null) {
                return;
            }
            end("Fight over");
            world = mc.world;
            ownHurt = 0;
            return;
        }
        if (!c.fightRecap) {
            FOES.clear();
            return;
        }
        long now = System.currentTimeMillis();
        var p = mc.player;
        if (p.hurtTime > ownHurt) {
            var source = p.getRecentDamageSource();
            if (source != null && source.getAttacker() instanceof LivingEntity by && counts(by)) {
                foe(by);
            }
            if (!FOES.isEmpty() && (byNobody(source) || source.getAttacker() != null && source.getAttacker() != p)) { // not falls and fire
                taken++;
                combo = 0;
                lastAt = now;
            }
        }
        ownHurt = p.hurtTime;
        if (FOES.isEmpty()) {
            return;
        }
        boolean alive = false;
        for (Foe f : FOES.values()) {
            if (f.entity.hurtTime > f.hurt) {
                var source = f.entity.getRecentDamageSource();
                boolean attacked = now - f.attackedAt < CONFIRM_MS;
                if (byNobody(source) ? attacked : source.getAttacker() == p) {
                    f.hits++;
                    hits++;
                    bestCombo = Math.max(bestCombo, ++combo);
                    lastAt = now;
                    if (attacked) { // arrows and crystals have no reach
                        f.attackedAt = 0;
                        reachSum += f.reach;
                        reaches++;
                    }
                }
            }
            f.hurt = f.entity.hurtTime;
            f.dead |= f.entity.isDead();
            alive |= !f.dead;
        }
        if (p.isDead()) {
            end("Lost");
        } else if (!alive) {
            end("Won");
        } else if (now - lastAt > c.recapEndSeconds * 1000L) {
            end("Fight over");
        }
    }

    private static boolean keyDown;

    private static void end(String result) {
        if (FOES.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        // a stray hit is no fight, and somebody you never hit dying is no win
        if (hits > 0 && result.equals("Won") || hits + taken > 0 && result.equals("Lost") || hits + taken >= 3) {
            Foe main = FOES.values().stream().max(java.util.Comparator.comparingInt(f -> f.hits)).orElseThrow();
            String name = main.entity.getName().getString() + (FOES.size() > 1 ? " +" + (FOES.size() - 1) : "");
            long until = result.equals("Fight over") ? lastAt : now;
            last = new Result(result, name, main.entity instanceof AbstractClientPlayerEntity a ? a.getSkin() : null, hits, taken, bestCombo,
                    reaches == 0 ? 0 : reachSum / reaches, foePops, ownPops, (int) Math.max(1, Math.round((until - startedAt) / 1000.0)));
            shownMs = 0;
        }
        FOES.clear();
    }

    private static boolean shown() {
        return last != null && shownMs < AeroClient.CONFIG.recapSeconds * 1000L;
    }

    /** The card to draw this frame, or null. */
    public static Result card(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        long frame = Math.min(100, now - shownAt);
        shownAt = now;
        if (!shown()) {
            return null;
        }
        if (mc.currentScreen == null) {
            shownMs += frame;
        }
        return last;
    }

    /** 0..1, for fading the card in and out. */
    public static float alpha() {
        long left = AeroClient.CONFIG.recapSeconds * 1000L - shownMs;
        return Math.max(0f, Math.min(1f, Math.min((shownMs + 60) / 200f, left / 400f)));
    }
}
