package dev.aero.client;

import dev.aero.client.mixin.ActiveItemAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Shield Tweaks "Shield Fixes": other players who block are always shown blocking, and every hit on a shield makes its
 * sound at once and exactly once, also on servers that never send it.
 */
public final class ShieldFixes {
    private static final long ECHO_MS = 1000; // the server's own sound for a hit we already played, with a high ping
    private static final long SAME_MS = 200; // the sound and the status a server sends for one hit

    private record Heard(boolean broken, Vec3d pos, long at) {
        boolean near(boolean broken, Vec3d pos, long within) {
            return this.broken == broken && System.currentTimeMillis() - at < within && this.pos.squaredDistanceTo(pos) < 36;
        }
    }

    /** Sounds we played ahead of the server; each one swallows one copy from it. */
    private static final List<Heard> AHEAD = new ArrayList<>();
    private static final List<Heard> SERVER = new ArrayList<>();
    private static boolean playing;

    private ShieldFixes() {}

    /**
     * The game takes over what a player is using only when it was empty before. When somebody already blocks as they come
     * into view, or goes from eating straight to blocking, it keeps "nothing" and draws them with the shield down although
     * the server says they hold it up. Some servers also name the wrong hand for it.
     */
    static void tick(MinecraftClient mc) {
        if (mc.world == null || !OptimizerMods.shieldFixes()) {
            return;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isUsingItem() || p.getActiveItem().isOf(Items.SHIELD)) {
                continue;
            }
            Hand hand = p.getActiveHand();
            if (!p.getStackInHand(hand).isOf(Items.SHIELD)) {
                hand = hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
                if (!p.getStackInHand(hand).isOf(Items.SHIELD)
                        || hand == Hand.OFF_HAND && p.getMainHandStack().getMaxUseTime(p) > 0) { // really eating or drawing a bow
                    continue;
                }
                ((ActiveItemAccessor) p).aero$setLivingFlag(2, hand == Hand.OFF_HAND);
            }
            ItemStack shield = p.getStackInHand(hand);
            ((ActiveItemAccessor) p).aero$setActiveItem(shield);
            ((ActiveItemAccessor) p).aero$setUseTimeLeft(shield.getMaxUseTime(p) - 5); // up already, not just being raised
        }
    }

    /** You hit a player with their shield up. */
    public static void onAttack(PlayerEntity attacker, PlayerEntity victim) {
        if (!victim.isBlocking()) {
            return;
        }
        Vec3d to = attacker.getEntityPos().subtract(victim.getEntityPos());
        Vec3d look = victim.getRotationVec(1f);
        if (to.x * look.x + to.z * look.z <= 0) {
            return; // from behind, the shield does nothing
        }
        boolean axe = attacker.getMainHandStack().isIn(net.minecraft.registry.tag.ItemTags.AXES);
        if (axe) {
            Visuals.markShieldDisabled(victim);
        }
        play(victim, axe);
    }

    /** Entity statuses 29 (blocked with a shield) and 30 (shield disabled). */
    public static void onStatus(Entity entity, byte status) {
        if (entity instanceof PlayerEntity p && (status == 29 || status == 30)) {
            boolean broken = status == 30;
            if (broken) {
                Visuals.markShieldDisabled(p);
            }
            Vec3d pos = p.getEntityPos();
            if (AHEAD.stream().noneMatch(h -> h.near(broken, pos, ECHO_MS)) && SERVER.stream().noneMatch(h -> h.near(broken, pos, SAME_MS))) {
                play(p, broken);
            }
        }
    }

    private static void play(PlayerEntity p, boolean broken) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !OptimizerMods.shieldFixes()) {
            return;
        }
        SoundEvent s = broken ? SoundEvents.ITEM_SHIELD_BREAK.value() : SoundEvents.ITEM_SHIELD_BLOCK.value();
        playing = true;
        try {
            mc.world.playSoundClient(p.getX(), p.getY(), p.getZ(), s, p.getSoundCategory(), 1f, 0.8f + mc.world.random.nextFloat() * 0.4f, false);
        } finally {
            playing = false;
        }
        remember(AHEAD, broken, p.getEntityPos());
    }

    private static void remember(List<Heard> list, boolean broken, Vec3d pos) {
        long now = System.currentTimeMillis();
        list.removeIf(h -> now - h.at > ECHO_MS);
        list.add(new Heard(broken, pos, now));
    }

    /** True when this is the server's copy of a shield sound that was already played for the same hit. */
    public static boolean isEcho(SoundInstance sound) {
        if (playing || sound.getId() == null || !OptimizerMods.shieldFixes()) {
            return false;
        }
        String id = sound.getId().getPath();
        if (!id.equals("item.shield.block") && !id.equals("item.shield.break")) {
            return false;
        }
        boolean broken = id.endsWith("break");
        Vec3d pos = new Vec3d(sound.getX(), sound.getY(), sound.getZ());
        remember(SERVER, broken, pos);
        for (int i = 0; i < AHEAD.size(); i++) {
            if (AHEAD.get(i).near(broken, pos, ECHO_MS)) {
                AHEAD.remove(i);
                return true;
            }
        }
        return false;
    }
}
