package dev.aero.client;

import dev.aero.client.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** State and events behind the smaller modules: hits, killstreak, idle time, command keys, jump circles, drop guard. */
public final class Extras {
    private Extras() {}

    // ---- hits ----------------------------------------------------------------------------------------------

    public static double lastReach;
    public static long lastReachAt;
    private static LivingEntity target;
    private static long targetAt;

    public static void onAttack(PlayerEntity player, Entity victim) {
        try {
            attack(player, victim);
        } catch (Throwable ignored) { // e.g. a shared preset with broken values
        }
    }

    private static void attack(PlayerEntity player, Entity victim) {
        ClientConfig c = AeroClient.CONFIG;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || player != mc.player || !(victim instanceof LivingEntity living)) {
            return;
        }
        if (!c.targetPlayersOnly || living instanceof PlayerEntity) {
            target = living;
            targetAt = System.currentTimeMillis();
        }
        Vec3d eye = player.getEyePos();
        var box = living.getBoundingBox();
        lastReach = box.raycast(eye, eye.add(player.getRotationVec(1f).multiply(8))).orElse(box.getCenter()).distanceTo(eye);
        lastReachAt = System.currentTimeMillis();
        if (c.hitSound) {
            var sound = switch (c.hitSoundType) {
                case "Pop" -> SoundEvents.ENTITY_ITEM_PICKUP;
                case "Bell" -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
                case "Click" -> SoundEvents.UI_BUTTON_CLICK.value();
                case "Anvil" -> SoundEvents.BLOCK_ANVIL_LAND;
                default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            };
            mc.getSoundManager().play(PositionedSoundInstance.ui(sound, c.hitSoundPitch, c.hitSoundVolume / 100f));
        }
        if (c.hitParticles) {
            ParticleEffect p = switch (c.hitParticleType) {
                case "Magic" -> ParticleTypes.ENCHANTED_HIT;
                case "Hearts" -> ParticleTypes.HEART;
                case "Flame" -> ParticleTypes.FLAME;
                case "Souls" -> ParticleTypes.SOUL_FIRE_FLAME;
                case "Sparks" -> ParticleTypes.ELECTRIC_SPARK;
                default -> ParticleTypes.CRIT;
            };
            var r = player.getRandom();
            for (int i = 0; i < Math.min(40, c.hitParticleAmount); i++) {
                mc.particleManager.addParticle(p, living.getParticleX(1.1), living.getRandomBodyY(), living.getParticleZ(1.1),
                        (r.nextDouble() - 0.5) * 0.5, r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.5);
            }
        }
    }

    /** The last thing you hit, for the seconds set in Target HUD; null when it is gone. */
    public static LivingEntity target() {
        ClientConfig c = AeroClient.CONFIG;
        if (target != null && (target.isRemoved() || System.currentTimeMillis() - targetAt > c.targetSeconds * 1000L)) {
            target = null;
        }
        return target;
    }

    // ---- killstreak ----------------------------------------------------------------------------------------

    public static int streak;

    // ---- every tick ----------------------------------------------------------------------------------------

    private static long activeAt = System.currentTimeMillis();
    private static float lastYaw;
    private static float lastPitch;
    private static Vec3d lastPos = Vec3d.ZERO;
    private static final boolean[] keyDown = new boolean[4];
    private static final java.util.Set<String> HELD = new java.util.HashSet<>();

    /** True once per press, and not while a screen is open. */
    private static boolean pressed(MinecraftClient mc, String id, int key) {
        boolean down = key > 0 && GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
        return (down ? HELD.add(id) : HELD.remove(id)) && down && mc.currentScreen == null;
    }
    private static String grassState = "";
    private static boolean wasOnGround;
    private static double groundY;

    /** One expanding ring per jump. */
    public record Ring(Vec3d pos, long at) {}

    public static final long RING_MS = 700;
    public static final List<Ring> RINGS = new ArrayList<>();

    public static long idleMs() {
        return System.currentTimeMillis() - activeAt;
    }

    public static void tick(MinecraftClient mc) {
        ClientConfig c = AeroClient.CONFIG;
        if (c == null) {
            return;
        }
        // Hide Grass and Better Grass are baked into the chunk meshes, so any change (menu, key or profile) needs a rebuild.
        String grass = (c.hideGrass ? "g" + c.hideFlowers : "") + (c.betterGrass ? "b" + c.betterGrassMode : "");
        if (!grass.equals(grassState)) {
            grassState = grass;
            if (mc.world != null) {
                mc.worldRenderer.reload();
            }
        }
        var p = mc.player;
        if (p == null) {
            streak = 0;
            RINGS.clear();
            return;
        }
        if (p.isDead()) {
            streak = 0;
        }
        Vec3d pos = p.getEntityPos();
        if (p.getYaw() != lastYaw || p.getPitch() != lastPitch || pos.squaredDistanceTo(lastPos) > 1.0e-4 || mc.currentScreen != null
                || p.handSwinging) {
            activeAt = System.currentTimeMillis();
        }
        lastYaw = p.getYaw();
        lastPitch = p.getPitch();
        lastPos = pos;

        RINGS.removeIf(r -> System.currentTimeMillis() - r.at() > RING_MS);
        if (c.jumpCircles && wasOnGround && !p.isOnGround() && p.getVelocity().y > 0.1 && !p.getAbilities().flying) {
            RINGS.add(new Ring(new Vec3d(pos.x, groundY + 0.02, pos.z), System.currentTimeMillis()));
        }
        wasOnGround = p.isOnGround();
        if (wasOnGround) {
            groundY = pos.y;
        }

        if (c.fightPresets && pressed(mc, "fight", c.fightKey)) {
            dev.aero.client.module.FightPresets.next(c, AeroClient.MODULES.all);
            dev.aero.client.ui.Notifications.show("Preset: " + c.fightPreset, true);
            c.save();
        }
        if (c.musicPlayer) {
            if (pressed(mc, "play", c.musicPlayKey)) {
                dev.aero.client.hud.MediaSession.command('P');
            }
            if (pressed(mc, "next", c.musicNextKey)) {
                dev.aero.client.hud.MediaSession.command('N');
            }
            if (pressed(mc, "prev", c.musicPrevKey)) {
                dev.aero.client.hud.MediaSession.command('B');
            }
        }
        if (c.browser && pressed(mc, "browser", c.browserKey)) {
            mc.setScreen(new dev.aero.client.ui.BrowserScreen(null));
        }
        if (c.commandKeys) {
            int[] keys = {c.cmdKey1, c.cmdKey2, c.cmdKey3, c.cmdKey4};
            String[] text = {c.cmdText1, c.cmdText2, c.cmdText3, c.cmdText4};
            for (int i = 0; i < 4; i++) {
                boolean down = keys[i] > 0 && GLFW.glfwGetKey(mc.getWindow().getHandle(), keys[i]) == GLFW.GLFW_PRESS;
                if (down && !keyDown[i] && mc.currentScreen == null && text[i] != null && !text[i].isBlank()) {
                    String t = text[i].trim();
                    if (t.startsWith("/")) {
                        p.networkHandler.sendChatCommand(t.substring(1));
                    } else {
                        p.networkHandler.sendChatMessage(t);
                    }
                }
                keyDown[i] = down;
            }
        }
    }

    // ---- drop guard ----------------------------------------------------------------------------------------

    private static long dropAskedAt;
    private static ItemStack dropAsked = ItemStack.EMPTY;

    /** True = this drop is stopped; pressing the drop key again within a second lets it through. */
    public static boolean stopDrop(PlayerEntity p) {
        ClientConfig c = AeroClient.CONFIG;
        ItemStack st = p.getMainHandStack();
        if (c == null || !c.dropGuard || st.isEmpty()
                || !(c.dropGuardAll || st.isDamageable() || st.hasEnchantments() || st.isOf(Items.TOTEM_OF_UNDYING))) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (st == dropAsked && now - dropAskedAt < 1000) {
            dropAsked = ItemStack.EMPTY;
            return false;
        }
        dropAsked = st;
        dropAskedAt = now;
        MinecraftClient.getInstance().inGameHud.setOverlayMessage(Text.literal("Press drop again to throw ").append(st.getName()), false);
        return true;
    }

    // ---- chat heads ----------------------------------------------------------------------------------------

    /** The message with the face of the first online player it names in front. */
    public static Text withHead(Text message) {
        var net = MinecraftClient.getInstance().getNetworkHandler();
        if (net == null) {
            return message;
        }
        String line = message.getString();
        int best = Integer.MAX_VALUE;
        com.mojang.authlib.GameProfile who = null;
        for (var e : net.getPlayerList()) {
            int i = dev.aero.client.social.ClientUsers.indexOfWord(line, e.getProfile().name());
            if (i >= 0 && i < best) {
                best = i;
                who = e.getProfile();
            }
        }
        if (who == null) {
            return message;
        }
        return Text.empty().append(Text.object(new net.minecraft.text.object.PlayerTextObjectContents(ProfileComponent.ofStatic(who), true)))
                .append(" ").append(message);
    }
}
