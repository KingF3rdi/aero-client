package dev.aero.client;

import dev.aero.client.config.ClientConfig;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.mob.BlazeEntity;
import net.minecraft.entity.mob.MagmaCubeEntity;
import net.minecraft.entity.projectile.AbstractFireballEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.ChunkSectionPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Light from held torches, burning mobs and dropped glowing items. It only exists on screen: block light looked up for
 * drawing is raised near a source, and the chunk sections around it are rebuilt when it moves.
 */
public final class DynamicLights {
    private record Source(double x, double y, double z, int light, float radius) {}

    private static final Source[] NONE = new Source[0];
    private static final int MAX_SOURCES = 24;
    private static final double SEEN = 64;

    /** Read by the chunk builder threads, so it is replaced as a whole. */
    private static volatile Source[] sources = NONE;
    private static Map<Integer, Source> last = new HashMap<>();
    private static int wait;

    private DynamicLights() {}

    /** The packed light with the block part raised to what the sources give at this point. */
    public static int lift(double x, double y, double z, int packed) {
        Source[] all = sources;
        float best = 0f;
        for (Source s : all) {
            double dx = x - s.x;
            double dy = y - s.y;
            double dz = z - s.z;
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 < s.radius * s.radius) {
                best = Math.max(best, s.light * (1f - (float) Math.sqrt(d2) / s.radius));
            }
        }
        // light coordinates are 16 per level, the steps in between make the falloff smooth
        int block = Math.min(240, Math.round(best * 16f));
        return (packed & 0xFFFF) < block ? packed & 0xFFFF0000 | block : packed;
    }

    public static boolean active() {
        return sources.length > 0;
    }

    static void tick(MinecraftClient mc) {
        ClientConfig c = AeroClient.CONFIG;
        if (mc.world == null || mc.player == null) {
            sources = NONE;
            last = new HashMap<>();
            return;
        }
        if (!c.dynamicLights && last.isEmpty()) {
            return;
        }
        if (c.dynamicLights && --wait > 0) {
            return;
        }
        wait = switch (String.valueOf(c.dynamicLightSpeed)) {
            case "Fast" -> 1;
            case "Slow" -> 6;
            default -> 3;
        };
        float range = Math.max(4, Math.min(12, c.dynamicLightRange));
        Map<Integer, Source> now = new HashMap<>();
        if (c.dynamicLights) {
            List<Entity> lit = new ArrayList<>();
            for (Entity e : mc.world.getEntities()) {
                if (e.squaredDistanceTo(mc.player) < SEEN * SEEN && light(e, c) > 0) {
                    lit.add(e);
                }
            }
            if (lit.size() > MAX_SOURCES) {
                lit.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(mc.player)));
                lit = lit.subList(0, MAX_SOURCES);
            }
            for (Entity e : lit) {
                int l = light(e, c);
                now.put(e.getId(), new Source(e.getX(), e.getY() + e.getHeight() * 0.7, e.getZ(), l, range * l / 15f));
            }
        }
        LongSet dirty = new LongOpenHashSet();
        for (var e : now.entrySet()) {
            Source old = last.get(e.getKey());
            Source s = e.getValue();
            if (old != null && old.light == s.light && old.radius == s.radius
                    && Math.abs(old.x - s.x) + Math.abs(old.y - s.y) + Math.abs(old.z - s.z) < 0.4) {
                e.setValue(old); // standing (almost) still: the built chunks still fit
                continue;
            }
            mark(dirty, s);
            if (old != null) {
                mark(dirty, old);
            }
        }
        for (var e : last.entrySet()) {
            if (!now.containsKey(e.getKey())) {
                mark(dirty, e.getValue());
            }
        }
        last = now;
        sources = now.isEmpty() ? NONE : now.values().toArray(NONE);
        for (long p : dirty) {
            mc.worldRenderer.scheduleChunkRender(ChunkSectionPos.unpackX(p), ChunkSectionPos.unpackY(p), ChunkSectionPos.unpackZ(p));
        }
    }

    private static void mark(LongSet out, Source s) {
        for (int x = section(s.x - s.radius); x <= section(s.x + s.radius); x++) {
            for (int y = section(s.y - s.radius); y <= section(s.y + s.radius); y++) {
                for (int z = section(s.z - s.radius); z <= section(s.z + s.radius); z++) {
                    out.add(ChunkSectionPos.asLong(x, y, z));
                }
            }
        }
    }

    private static int section(double v) {
        return (int) Math.floor(v / 16);
    }

    private static int light(Entity e, ClientConfig c) {
        if (e.isSpectator() || e.isInvisible()) {
            return 0;
        }
        int l = 0;
        if (c.dynamicLightMobs) {
            if (e.isOnFire() || e instanceof AbstractFireballEntity) {
                l = 15;
            } else if (e instanceof BlazeEntity || e instanceof TntEntity) {
                l = 10;
            } else if (e instanceof MagmaCubeEntity) {
                l = 8;
            }
        }
        if (c.dynamicLightHeld && e instanceof LivingEntity p) {
            l = Math.max(l, Math.max(light(p.getMainHandStack()), light(p.getOffHandStack())));
        }
        if (c.dynamicLightDrops && e instanceof ItemEntity item) {
            l = Math.max(l, light(item.getStack()));
        }
        return l;
    }

    private static int light(ItemStack st) {
        if (st.isEmpty()) {
            return 0;
        }
        if (st.getItem() instanceof BlockItem b) {
            return b.getBlock().getDefaultState().getLuminance();
        }
        if (st.isOf(Items.LAVA_BUCKET)) {
            return 15;
        }
        if (st.isOf(Items.BLAZE_ROD) || st.isOf(Items.FIRE_CHARGE)) {
            return 10;
        }
        return st.isOf(Items.GLOWSTONE_DUST) || st.isOf(Items.BLAZE_POWDER) || st.isOf(Items.NETHER_STAR) ? 8 : 0;
    }
}
