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
import net.minecraft.util.math.Vec3d;

/**
 * Shield Tweaks "Shield Fixes": other players who block are always shown blocking, and hits on a shield make their
 * sound at once and exactly once, also on servers that never send it.
 */
public final class ShieldFixes {
    private static final long SAME_MS = 700; // a hit and the server's own sound for it, with a high ping

    /** The last shield sound heard, [0] block and [1] break: when, where, and whether we played it ahead of the server. */
    private static final long[] AT = new long[2];
    private static final Vec3d[] POS = new Vec3d[2];
    private static final boolean[] OURS = new boolean[2];
    private static boolean playing;

    private ShieldFixes() {}

    /**
     * When a player who is already blocking comes into view, the game hears "is using an item" before it hears which item is
     * in the hand, and then draws them with the shield down although the server says they hold it up.
     */
    static void tick(MinecraftClient mc) {
        if (mc.world == null || !OptimizerMods.shieldFixes()) {
            return;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isUsingItem()) {
                continue;
            }
            ItemStack held = p.getStackInHand(p.getActiveHand());
            if (held.isOf(Items.SHIELD) && !p.getActiveItem().isOf(Items.SHIELD)) {
                ((ActiveItemAccessor) p).aero$setActiveItem(held);
                ((ActiveItemAccessor) p).aero$setUseTimeLeft(held.getMaxUseTime(p) - 5); // up already, not just being raised
            }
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
        sound(victim, axe);
    }

    /** Entity statuses 29 (blocked with a shield) and 30 (shield disabled). */
    public static void onStatus(Entity entity, byte status) {
        if (entity instanceof PlayerEntity p && (status == 29 || status == 30)) {
            if (status == 30) {
                Visuals.markShieldDisabled(p);
            }
            sound(p, status == 30);
        }
    }

    private static void sound(PlayerEntity p, boolean broken) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !OptimizerMods.shieldFixes() || heard(broken, p.getEntityPos())) {
            return;
        }
        SoundEvent s = broken ? SoundEvents.ITEM_SHIELD_BREAK.value() : SoundEvents.ITEM_SHIELD_BLOCK.value();
        playing = true;
        try {
            mc.world.playSoundClient(p.getX(), p.getY(), p.getZ(), s, p.getSoundCategory(), 1f, 0.8f + mc.world.random.nextFloat() * 0.4f, false);
        } finally {
            playing = false;
        }
        remember(broken, p.getEntityPos(), true);
    }

    private static boolean heard(boolean broken, Vec3d pos) {
        int i = broken ? 1 : 0;
        return System.currentTimeMillis() - AT[i] < SAME_MS && POS[i].squaredDistanceTo(pos) < 16;
    }

    private static void remember(boolean broken, Vec3d pos, boolean ours) {
        int i = broken ? 1 : 0;
        AT[i] = System.currentTimeMillis();
        POS[i] = pos;
        OURS[i] = ours;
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
        if (OURS[broken ? 1 : 0] && heard(broken, pos)) {
            OURS[broken ? 1 : 0] = false; // only one copy per hit
            return true;
        }
        remember(broken, pos, false);
        return false;
    }
}
