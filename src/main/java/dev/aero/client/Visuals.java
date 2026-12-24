package dev.aero.client;

import dev.aero.client.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Map;

public final class Visuals {
    private Visuals() {}

    public static ClientConfig cfg() {
        return AeroClient.CONFIG;
    }

    public static boolean hideArmor(Entity entity) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.hideArmor || entity == null || mc.player == null) {
            return false;
        }
        if (!armorTarget(entity, c, mc)) {
            return false;
        }
        return c.hideHelmet && c.hideChestplate && c.hideLeggings && c.hideBoots;
    }

    public static boolean hideArmorSlot(Entity entity, Object slot) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.hideArmor || entity == null || mc.player == null || slot == null) {
            return false;
        }
        if (!armorTarget(entity, c, mc)) {
            return false;
        }
        String n = slot.toString().toLowerCase();
        if (n.contains("head") || n.contains("helmet")) {
            return c.hideHelmet;
        }
        if (n.contains("chest")) {
            return c.hideChestplate;
        }
        if (n.contains("leg")) {
            return c.hideLeggings;
        }
        if (n.contains("feet") || n.contains("boot")) {
            return c.hideBoots;
        }
        return false;
    }

    private static boolean armorTarget(Entity entity, ClientConfig c, MinecraftClient mc) {
        if (entity == mc.player) {
            return c.hideArmorSelf;
        }
        return c.hideArmorOthers && entity instanceof PlayerEntity;
    }

    /** Registry id (e.g. "explosion", "totem_of_undying") of the particle currently being spawned, "" otherwise. */
    public static String currentParticle = "";

    public static boolean skipParticle(Object particle) {
        ClientConfig c = cfg();
        if (c == null || particle == null) {
            return false;
        }
        // Go by particle type id: class names are class_1234 in the released jar. Block-break dust is
        // created directly (no particle type), so it's recognised by its class.
        String n = !currentParticle.isEmpty() ? currentParticle
                : particle instanceof net.minecraft.client.particle.BlockDustParticle ? "block_dust" : "";
        if (n.isEmpty()) {
            return false;
        }
        boolean crystalCut = Optimizer.crystal() && (c.crystalOptimizerParticles || Optimizer.on("marlowcrystal"));
        if ((c.noExplosions || crystalCut)
                && (n.contains("explosion") || n.contains("flash") || n.contains("largeexplode"))) {
            return true;
        }
        if (crystalCut && (n.contains("crit") || n.contains("enchant"))) {
            return true;
        }
        if ((c.anchorOptimizer && c.anchorOptimizerParticles) || Optimizer.heroAnchor() || Optimizer.cutebowAnchor()) {
            if (n.contains("explosion") || n.contains("flash") || n.contains("largeexplode")) {
                return true;
            }
        }
        if (Optimizer.pearl() && (c.pearlOptimizerParticles || Optimizer.on("pearloptimizer"))
                && (n.contains("portal") || n.contains("teleport"))) {
            return true;
        }
        if ((c.crossbowOptimizer || Optimizer.crossbow()) && c.crossbowOptimizerParticles && n.contains("crit")) {
            return true;
        }
        if (Optimizer.mace() && (n.contains("gust") || n.equals("dust_pillar") || n.contains("explosion"))) {
            return true;
        }
        if (c.noFireworks && (n.contains("firework") || n.contains("fireworks"))) {
            return true;
        }
        if (c.noBreakParticles && (n.contains("blockdust") || n.contains("block_dust") || n.contains("breaking"))) {
            return true;
        }
        if (c.noPotionParticles && (n.contains("spell") || n.contains("effect") || n.contains("ambiententity"))) {
            return true;
        }
        if (c.hideEnchantParticles && n.contains("enchant")) {
            return true;
        }
        if ((c.totemTweaks && n.equals("totem_of_undying")) || (Optimizer.totem() && n.contains("totem"))) {
            if (c.totemPopNoParticles || Optimizer.totem()) {
                return true;
            }
            float mult = Math.max(0f, c.totemPopParticleCount);
            if (mult < 1f) {
                return Math.random() > mult;
            }
        }
        if (c.fpsBoost && (n.contains("drip") || n.contains("ash") || n.contains("spore")
                || n.contains("portal") || n.contains("bubble") || n.contains("campfire")
                || n.contains("white_ash") || n.contains("falling_dust") || n.contains("rain")
                || n.contains("splash") || n.contains("smoke") && n.contains("camp"))) {
            return true;
        }
        if (!c.cleanView) {
            return false;
        }
        if (c.cleanPotionSwirls && (n.contains("spell") || n.contains("effect") || n.contains("ambient"))) {
            return true;
        }
        if (c.cleanSprintDust && (n.equals("block") || n.equals("block_dust") || n.equals("cloud")
                || n.contains("sneeze") || n.contains("sprint"))) {
            return true;
        }
        return false;
    }

    public static boolean skipSound(Object sound) {
        ClientConfig c = cfg();
        if (c == null || sound == null) {
            return false;
        }
        String n = sound.toString().toLowerCase();
        try {
            Object id = sound.getClass().getMethod("getId").invoke(sound);
            if (id != null) {
                n += id.toString().toLowerCase();
            }
        } catch (Throwable ignored) {
        }
        if (Optimizer.crystal() && (c.crystalOptimizerSound || Optimizer.on("marlowcrystal"))
                && (n.contains("explode") || n.contains("explosion"))) {
            return true;
        }
        if ((c.anchorOptimizer && c.anchorOptimizerSound) || Optimizer.heroAnchor() || Optimizer.cutebowAnchor()) {
            if (n.contains("explode") || n.contains("explosion") || n.contains("respawn_anchor")) {
                return true;
            }
        }
        if (c.shieldOptimizer && c.shieldOptimizerSound && n.contains("shield")) {
            return true;
        }
        if (c.soundController && c.soundControllerFilter != null && !c.soundControllerFilter.isBlank()) {
            for (String part : c.soundControllerFilter.split(",")) {
                String needle = part.trim().toLowerCase(java.util.Locale.ROOT);
                if (!needle.isEmpty() && n.contains(needle)) {
                    return true;
                }
            }
        }
        if (!c.soundCut) {
            return false;
        }
        return n.contains("weather") || n.contains("rain") || n.contains("thunder")
                || n.contains("ambient") || n.contains("cave") || n.contains("drip")
                || n.contains("wind") || n.contains("underwater_ambience");
    }

    /** Human-readable current connection for the Optimizers panel's "Server" row. */
    public static String currentServerLabel() {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.isIntegratedServerRunning()) {
                return "Singleplayer";
            }
            var entry = mc.getCurrentServerEntry();
            if (entry != null && entry.address != null && !entry.address.isBlank()) {
                return entry.name != null && !entry.name.isBlank() ? entry.name : entry.address;
            }
        } catch (Throwable ignored) {
        }
        return "Not connected";
    }

    private static boolean zoomHeldPrev;
    private static boolean zoomLatched;

    public static void tickZoom() {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.zoom || mc == null || mc.currentScreen != null || mc.getWindow() == null) {
            zoomHeldPrev = false;
            return;
        }
        boolean held = Keys.down(mc, c.zoomKey);
        if (c.zoomToggle) {
            if (held && !zoomHeldPrev) {
                zoomLatched = !zoomLatched;
            }
        } else {
            zoomLatched = false;
        }
        zoomHeldPrev = held;
    }

    public static boolean zooming() {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.zoom || mc == null || mc.currentScreen != null || mc.getWindow() == null) {
            return false;
        }
        if (c.zoomToggle) {
            return zoomLatched;
        }
        return Keys.down(mc, c.zoomKey);
    }

    private static float zoomProgress; // 0 = normal view, 1 = fully zoomed
    private static float zoomTarget = 1f;
    private static float zoomLevel = 1f; // follows zoomTarget, so wheel steps glide
    private static long zoomFrame;

    /** How much the view is magnified this frame, eased over the module's zoom in and zoom out times. */
    public static float zoomFactor() {
        ClientConfig c = cfg();
        if (c == null) {
            return 1f;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - zoomFrame) / 1e9f);
        zoomFrame = now;
        boolean on = zooming();
        if (on && zoomProgress == 0f) {
            zoomTarget = zoomLevel = Math.max(1f, c.zoomInitial);
        }
        float time = on ? c.zoomInTime : c.zoomOutTime;
        float step = time <= 0.01f ? 1f : dt / time;
        zoomProgress = Math.max(0f, Math.min(1f, zoomProgress + (on ? step : -step)));
        zoomLevel += (zoomTarget - zoomLevel) * (1f - (float) Math.exp(-dt * 15f));
        float eased = zoomProgress * zoomProgress * (3f - 2f * zoomProgress); // same curve both ways: no jump when released early
        return 1f + (zoomLevel - 1f) * eased;
    }

    /** One wheel step while zoomed; true when the zoom took it. */
    public static boolean scrollZoom(double amount) {
        ClientConfig c = cfg();
        if (c == null || !c.zoomScroll || !zooming()) {
            return false;
        }
        zoomTarget = Math.max(1f, Math.min(50f, zoomTarget * (float) Math.pow(1.25, amount)));
        return true;
    }

    /**
     * Crosshair hover-highlight: mc.targetedEntity is capped to attack/interaction reach, so this
     * does its own longer-range look-vector vs. bounding-box check (still stopping at blocks) so
     * the crosshair can turn red for any visible player, not just ones close enough to hit.
     */
    public static PlayerEntity hoveredPlayer(MinecraftClient mc, double maxDistance) {
        if (mc.player == null || mc.world == null) {
            return null;
        }
        Vec3d eye = mc.player.getCameraPosVec(1.0f);
        Vec3d look = mc.player.getRotationVec(1.0f);
        Vec3d end = eye.add(look.multiply(maxDistance));
        try {
            var blockHit = mc.world.raycast(new net.minecraft.world.RaycastContext(eye, end,
                    net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                    net.minecraft.world.RaycastContext.FluidHandling.NONE, mc.player));
            double blockDist = blockHit != null && blockHit.getType() != net.minecraft.util.hit.HitResult.Type.MISS
                    ? blockHit.getPos().distanceTo(eye) : maxDistance;
            PlayerEntity best = null;
            double bestDist = blockDist;
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || p.isSpectator() || !p.isAlive() || !p.isAttackable()) {
                    continue;
                }
                Box box = p.getBoundingBox().expand(0.1);
                var hit = box.raycast(eye, end);
                if (hit.isPresent()) {
                    double d = hit.get().distanceTo(eye);
                    if (d < bestDist) {
                        bestDist = d;
                        best = p;
                    }
                }
            }
            return best;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * True line-of-sight check (blocked by terrain, unlike the tracking-distance-only check that
     * mc.world.getPlayers() gives you) - Pop Chams needs this to know when a player actually walks
     * out of view behind something, not just when they leave render distance entirely.
     */
    public static boolean isPlayerVisible(MinecraftClient mc, PlayerEntity target) {
        if (mc.player == null || mc.world == null || target == null) {
            return false;
        }
        try {
            Vec3d eye = mc.player.getCameraPosVec(1.0f);
            Vec3d targetPos = target.getEyePos();
            var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(eye, targetPos,
                    net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                    net.minecraft.world.RaycastContext.FluidHandling.NONE, mc.player));
            return hit == null || hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static long timeOfDay() {
        ClientConfig c = cfg();
        if (c == null) {
            return 6000L;
        }
        String p = c.timePreset == null ? "Day" : c.timePreset;
        return switch (p.toLowerCase()) {
            case "noon" -> 6000L;
            case "sunset" -> 12000L;
            case "night" -> 13000L;
            case "midnight" -> 18000L;
            case "custom" -> (long) Math.max(0, Math.min(24000, c.customTicks));
            default -> 1000L;
        };
    }

    public static String clockPrefix() {
        java.time.LocalTime now = java.time.LocalTime.now();
        return String.format("[%02d:%02d] ", now.getHour(), now.getMinute());
    }

    public static boolean hideOtherPlayer(Entity entity) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.hideOtherPlayers || entity == null || mc.player == null) {
            return false;
        }
        return entity != mc.player && entity instanceof PlayerEntity;
    }

    /** Death-flop animation removal: never lets the death rotation pass a tiny threshold for matching entities. */
    public static boolean skipDeathAnimation(Entity entity) {
        ClientConfig c = cfg();
        if (c == null || !c.deathAnimation || entity == null) {
            return false;
        }
        String filter = c.deathAnimationEntities == null ? "" : c.deathAnimationEntities.trim().toLowerCase();
        if (filter.isEmpty()) {
            return true;
        }
        if (filter.contains("player")) {
            return entity instanceof PlayerEntity;
        }
        return entity.getType().toString().toLowerCase().contains(filter);
    }

    /** How many ticks of the death flop to still let play before freezing it - "Death time" setting. */
    public static int deathTimeCap() {
        ClientConfig c = cfg();
        return c == null ? 20 : Math.round(c.deathTime);
    }

    /**
     * Fades a dying entity toward "Opacity"% over "Overlay time" ticks once its flop has been
     * capped by deathTimeCap() - deathTime and deathOverlayTime/deathOpacity were plain config
     * fields nothing ever read, so the flop-removal was the only part of this module that worked.
     */
    public static float deathFadeAlpha(Entity entity) {
        ClientConfig c = cfg();
        if (c == null || !(entity instanceof net.minecraft.entity.LivingEntity living) || !skipDeathAnimation(entity)) {
            return 1f;
        }
        float progress = (living.deathTime - c.deathTime) / Math.max(1f, c.deathOverlayTime);
        if (progress <= 0f) {
            return 1f;
        }
        float pct = Math.max(0f, Math.min(100f, c.deathOpacity)) / 100f;
        return 1f - Math.min(1f, progress) * (1f - pct);
    }

    /** Body/armor render alpha for the Transparent Players module; 1f = fully opaque, always occlusion-tested normally. */
    public static float transparentPlayerAlpha(Entity entity, boolean armorPiece) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.transparentPlayers || !(entity instanceof PlayerEntity) || mc.player == null) {
            return 1f;
        }
        boolean self = entity == mc.player;
        if (self && !c.transparentSelf) {
            return 1f;
        }
        if (c.transparentOnlyDamaged && ((PlayerEntity) entity).hurtTime <= 0) {
            return 1f;
        }
        float pct = armorPiece ? c.transparentArmorOpacity : c.transparentBodyOpacity;
        return Math.max(0f, Math.min(100f, pct)) / 100f;
    }

    /**
     * How strongly to blend the damage-tint color into a player's rendered model while they're
     * flashing hurt. This only ever runs through the normal per-entity render path, which is never
     * invoked for your own player in first person (Minecraft simply doesn't render your own model
     * there) - so tinting here naturally only affects third-person self-view and other players,
     * with no separate perspective check needed. Replaces the old full-screen flash entirely.
     */
    /** RGB for a latency reading, per the Ping module's good/ok/high colors and thresholds. */
    public static int pingColor(int ms) {
        ClientConfig c = cfg();
        if (c == null || !c.pingColorByLatency) {
            return 0xB8B0C8;
        }
        int col = ms >= c.pingBadMs ? c.pingColBad : ms >= c.pingWarnMs ? c.pingColWarn : c.pingColGood;
        return col & 0xFFFFFF;
    }

    public static float damageTintStrength(Entity entity) {
        ClientConfig c = cfg();
        if (c == null || !c.damageTint || !(entity instanceof PlayerEntity player) || player.hurtTime <= 0) {
            return 0f;
        }
        return Math.min(1f, player.hurtTime / 10f) * 0.65f;
    }

    public static int damageTintRgb() {
        ClientConfig c = cfg();
        if (c == null) {
            return 0xFF0000;
        }
        if (c.damageTintChroma) {
            float hue = (System.currentTimeMillis() % 4000L) / 4000f * Math.max(0.05f, c.damageTintSpeed);
            return java.awt.Color.HSBtoRGB(hue % 1f, 0.85f, 1f) & 0xFFFFFF;
        }
        return c.damageTintColor & 0xFFFFFF;
    }

    /** Render alpha for Custom End Crystals' "Opacity" setting - was a config field nothing ever read. */
    public static float crystalAlpha(Entity entity) {
        ClientConfig c = cfg();
        if (c == null || !c.customEndCrystals || !(entity instanceof net.minecraft.entity.decoration.EndCrystalEntity)) {
            return 1f;
        }
        return Math.max(0f, Math.min(100f, c.crystalOpacity)) / 100f;
    }

    public static boolean showPlayerGlow(Entity entity) {
        ClientConfig c = cfg();
        return c != null && c.renders && c.rendersPlayersGlow && entity instanceof PlayerEntity;
    }

    public static boolean showEndCrystalGlow() {
        ClientConfig c = cfg();
        return c != null && c.renders && c.rendersEndCrystalsGlow;
    }

    /**
     * Shield state color for the world-space indicator (Shield Tweaks): green = ready, yellow =
     * rising (raised but not yet registered by the server), red = disabled/on cooldown. Modeled
     * after the MIT-licensed ShieldStatus mod's color scheme (same default colors), reimplemented
     * here using this project's own render path since ShieldStatus's approach of recoloring the
     * shield item texture needs a shader-color hook that Minecraft 1.21.11 removed.
     */
    private static final java.util.Map<java.util.UUID, Long> shieldDisabledUntil = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long SHIELD_DISABLE_MS = 5000L;

    /**
     * The server only sends cooldown packets to the player whose item actually went on cooldown -
     * it never tells observers when SOMEONE ELSE's shield breaks, so getItemCooldownManager() is
     * always empty for other players. The ITEM_SHIELD_BREAK sound, on the other hand, is broadcast
     * positionally to everyone nearby, so this hooks that sound (see SoundSystemMixin) and estimates
     * which player it belongs to by proximity - the same trick the real ShieldFixes mod uses.
     */
    public static void onShieldBreakSound(Object sound) {
        try {
            if (!(sound instanceof net.minecraft.client.sound.SoundInstance si)) {
                return;
            }
            String id = si.getId() == null ? "" : si.getId().toString().toLowerCase(java.util.Locale.ROOT);
            if (!id.contains("shield") || !id.contains("break")) {
                return;
            }
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null) {
                return;
            }
            PlayerEntity nearest = null;
            double best = 4.0 * 4.0;
            for (PlayerEntity p : mc.world.getPlayers()) {
                double d = p.squaredDistanceTo(si.getX(), si.getY(), si.getZ());
                if (d < best) {
                    best = d;
                    nearest = p;
                }
            }
            if (nearest != null) {
                shieldDisabledUntil.put(nearest.getUuid(), System.currentTimeMillis() + SHIELD_DISABLE_MS);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isShield(net.minecraft.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        try {
            if (stack.isOf(net.minecraft.item.Items.SHIELD)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        String n = stack.getItem().toString().toLowerCase(java.util.Locale.ROOT);
        if (n.contains("shield")) {
            return true;
        }
        try {
            String path = net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getPath();
            return path.contains("shield");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void markShieldDisabled(PlayerEntity holder) {
        if (holder == null) {
            return;
        }
        shieldDisabledUntil.put(holder.getUuid(), System.currentTimeMillis() + SHIELD_DISABLE_MS);
    }

    public static boolean shieldDisabled(PlayerEntity holder) {
        if (holder == null) {
            return false;
        }
        net.minecraft.item.ItemStack shield = null;
        for (net.minecraft.item.ItemStack stack : new net.minecraft.item.ItemStack[]{
                holder.getMainHandStack(), holder.getOffHandStack()}) {
            if (isShield(stack)) {
                shield = stack;
                break;
            }
        }
        if (shield == null) {
            return false;
        }
        try {
            var cd = holder.getItemCooldownManager();
            if (cd != null && cd.isCoolingDown(shield)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        Long until = shieldDisabledUntil.get(holder.getUuid());
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() < until) {
            return true;
        }
        shieldDisabledUntil.remove(holder.getUuid());
        return false;
    }

    private static final ThreadLocal<PlayerEntity> shieldHolder = new ThreadLocal<>();

    public static void pushShieldHolder(PlayerEntity holder) {
        shieldHolder.set(holder);
    }

    public static void popShieldHolder(PlayerEntity previous) {
        if (previous == null) {
            shieldHolder.remove();
        } else {
            shieldHolder.set(previous);
        }
    }

    public static PlayerEntity currentShieldHolder() {
        return shieldHolder.get();
    }

    public static Integer shieldStateColor(ClientConfig c, PlayerEntity holder) {
        if (c == null || !c.shieldTweaks || holder == null) {
            return null;
        }
        boolean has = false;
        for (net.minecraft.item.ItemStack stack : new net.minecraft.item.ItemStack[]{
                holder.getMainHandStack(), holder.getOffHandStack()}) {
            if (isShield(stack)) {
                has = true;
                break;
            }
        }
        if (!has) {
            return null;
        }
        if (shieldDisabled(holder)) {
            return c.shieldDisabled ? c.shieldDisabledColor : 0xFFE05555;
        }
        if (holder.isBlocking() && c.shieldBlocking) {
            return c.shieldBlockingColor;
        }
        return c.shieldReady ? c.shieldReadyColor : 0xFF4CD964;
    }

    /** ARGB multiply-tint for the held shield model, including opacity. */
    public static Integer shieldModelTint() {
        ClientConfig c = cfg();
        PlayerEntity holder = shieldHolder.get();
        if (c == null || holder == null) {
            return null;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!OptimizerMods.shieldStatus()) {
            return null;
        }
        if (c.shieldOwnOnly && mc.player != null && holder != mc.player) {
            return null;
        }
        int rgb;
        if (shieldDisabled(holder) && c.shieldDisabled) {
            rgb = c.shieldDisabledColor;
        } else if (holder.isBlocking() && c.shieldBlocking) {
            rgb = c.shieldBlockingColor;
        } else if (c.shieldReady) {
            rgb = c.shieldReadyColor;
        } else {
            rgb = 0xFFFFFFFF;
        }
        int srcA = (rgb >>> 24) & 0xFF;
        if (srcA == 0) {
            srcA = 255;
        }
        int a = Math.max(1, Math.min(255, Math.round(c.shieldOpacity / 100f * srcA)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    public static boolean showHitbox(Entity entity) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.hitboxes || entity == null || mc.player == null || entity == mc.player) {
            return false;
        }
        String n = entity.getType().toString().toLowerCase();
        if (entity instanceof PlayerEntity) {
            return c.hitboxPlayers;
        }
        if (n.contains("end_crystal")) {
            return c.hitboxEndCrystals;
        }
        if (n.contains("arrow") || n.contains("trident")) {
            return c.hitboxArrows;
        }
        if (n.contains("ender_pearl")) {
            return c.hitboxPearls;
        }
        return c.hitboxEntities;
    }

    /** Matches your own kill in a chat death-message line for the Auto Text module (no server hook exists client-side). */
    public static boolean matchesOwnKill(String chatLine) {
        ClientConfig c = cfg();
        if (c == null || !c.autoText) {
            return false;
        }
        return isOwnKillLine(chatLine);
    }

    /** Same death-message detection as matchesOwnKill, but independent of the Auto Text toggle - used
     * by cosmetic kill effects, which should fire whether or not Auto Text is enabled. */
    public static boolean isOwnKillLine(String chatLine) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (chatLine == null || mc.player == null) {
            return false;
        }
        String name = dev.aero.client.auth.AccountManager.currentName();
        if (name == null || name.isBlank()) {
            return false;
        }
        String line = chatLine.toLowerCase(java.util.Locale.ROOT);
        String self = name.toLowerCase(java.util.Locale.ROOT);
        if (!line.contains(" by " + self)) {
            return false;
        }
        return withinAutoTextRange(line);
    }

    private static boolean withinAutoTextRange(String lineLower) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || mc.player == null || mc.world == null) {
            return true;
        }
        double range = Math.max(4, c.autoTextKillRange);
        boolean namedSomeone = false;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player) {
                continue;
            }
            String n = p.getName().getString();
            if (n == null || n.isBlank()) {
                continue;
            }
            if (!lineLower.contains(n.toLowerCase(java.util.Locale.ROOT))) {
                continue;
            }
            namedSomeone = true;
            if (mc.player.distanceTo(p) <= range) {
                return true;
            }
        }
        return !namedSomeone;
    }

    private static long autoTextCooldownUntilMs = 0L;
    private static int autoTextPendingTicks = -1;

    public static void onChatLine(String line) {
        ClientConfig c = cfg();
        if (c == null || !c.autoText || line == null || line.isBlank()) {
            return;
        }
        boolean kill = matchesOwnKill(line);
        boolean trigger = c.autoTextChatTrigger != null && !c.autoTextChatTrigger.isBlank()
                && line.toLowerCase(java.util.Locale.ROOT).contains(c.autoTextChatTrigger.toLowerCase(java.util.Locale.ROOT));
        if (!kill && !trigger) {
            return;
        }
        if (System.currentTimeMillis() < autoTextCooldownUntilMs) {
            return;
        }
        autoTextPendingTicks = Math.max(0, Math.round(c.autoTextDelayTicks));
    }

    public static void tickAutoText(MinecraftClient mc) {
        if (autoTextPendingTicks < 0) {
            return;
        }
        if (autoTextPendingTicks > 0) {
            autoTextPendingTicks--;
            return;
        }
        autoTextPendingTicks = -1;
        ClientConfig c = cfg();
        if (c == null || mc.player == null || mc.getNetworkHandler() == null) {
            return;
        }
        String msg = c.autoTextMessage;
        if (msg == null || msg.isBlank()) {
            return;
        }
        try {
            mc.getNetworkHandler().sendChatMessage(msg);
        } catch (Throwable ignored) {
        }
        autoTextCooldownUntilMs = System.currentTimeMillis() + (long) (Math.max(0, c.autoTextCooldown) * 1000);
    }

    private static final Map<java.util.UUID, Integer> TOTEM_POPS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void onTotemPop(net.minecraft.entity.LivingEntity entity) {
        if (entity == null) {
            return;
        }
        TOTEM_POPS.merge(entity.getUuid(), 1, Integer::sum);
        WorldOverlayRenderer.onPop(entity);
        FightRecap.onPop(entity);
    }

    private static net.minecraft.world.World popWorld;

    /** The count belongs to one life: it starts over when the player dies or you change worlds. */
    static void tickTotemPops(MinecraftClient mc) {
        if (mc.world != popWorld) {
            popWorld = mc.world;
            TOTEM_POPS.clear();
        }
        if (mc.world != null && !TOTEM_POPS.isEmpty()) {
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p.isDead()) {
                    TOTEM_POPS.remove(p.getUuid());
                }
            }
        }
    }

    public static void forgetPops(net.minecraft.entity.LivingEntity dead) {
        TOTEM_POPS.remove(dead.getUuid());
    }

    /** Totem and count to put behind a player's name, or null without pops. */
    public static net.minecraft.text.Text popsTag(java.util.UUID player) {
        ClientConfig c = cfg();
        int pops = totemPopsFor(player);
        if (pops == 0 || c == null || !c.totemPopsOnNametag || !OptimizerMods.enabled("totemcounter")) {
            return null;
        }
        int col = pops >= 3 ? c.totemColBad : pops == 2 ? c.totemColWarn : c.totemColGood;
        return net.minecraft.text.Text.literal(" ").append(Icons.totem()).append(net.minecraft.text.Text.literal(" " + pops)
                .setStyle(net.minecraft.text.Style.EMPTY.withColor(col & 0xFFFFFF).withBold(true)));
    }

    private static long ownFloatingAt;

    /** True while the server floats your name over you itself: a second one from us would only double it. */
    public static boolean ownNameFloats() {
        return System.currentTimeMillis() - ownFloatingAt < 500;
    }

    /** The player a floating name (text display or armor stand) belongs to, or null. */
    public static PlayerEntity namedBy(Entity display, String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || text.isBlank()) {
            return null;
        }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if ((p == display.getVehicle() || p.squaredDistanceTo(display) < 16)
                    && dev.aero.client.social.ClientUsers.indexOfWord(text, p.getName().getString()) >= 0) {
                if (p == mc.player) {
                    ownFloatingAt = System.currentTimeMillis();
                }
                return p;
            }
        }
        return null;
    }

    /** The lines of a floating text; the one that names a player right below it gets their tier and totem pops. */
    public static net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.TextLines withTags(Entity display,
            net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.TextLines text) {
        if (text == null) {
            return null;
        }
        for (int i = 0; i < text.lines().size(); i++) {
            var line = text.lines().get(i);
            StringBuilder plain = new StringBuilder();
            line.contents().accept((at, style, cp) -> {
                plain.appendCodePoint(cp);
                return true;
            });
            PlayerEntity p = namedBy(display, plain.toString());
            if (p == null) {
                continue;
            }
            var tier = tierTag(p.getUuid());
            var pops = popsTag(p.getUuid());
            if (tier == null && pops == null) {
                return text;
            }
            boolean right = "Right".equalsIgnoreCase(cfg().tierSide);
            var before = net.minecraft.text.Text.empty();
            var after = net.minecraft.text.Text.empty();
            if (tier != null) {
                (right ? after.append(" ") : before).append(tier);
                if (!right) {
                    before.append(" ");
                }
            }
            if (pops != null) {
                after.append(pops);
            }
            var tr = MinecraftClient.getInstance().textRenderer;
            int w = tr.getWidth(before) + line.width() + tr.getWidth(after);
            var lines = new java.util.ArrayList<>(text.lines());
            lines.set(i, new net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.TextLine(
                    net.minecraft.text.OrderedText.concat(before.asOrderedText(), line.contents(), after.asOrderedText()), w));
            return new net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.TextLines(lines, Math.max(text.width(), w));
        }
        return text;
    }

    public static void resetTotemPops() {
        TOTEM_POPS.clear();
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(net.minecraft.text.Text.literal("Totem pops reset"), true);
        }
    }

    public static int totemPopsFor(java.util.UUID uuid) {
        return uuid == null ? 0 : TOTEM_POPS.getOrDefault(uuid, 0);
    }

    public static final String[] EMOTE_PRESETS = {"👋 wave", "gg", "o7", "?", "nice", "gl hf"};

    public static dev.aero.client.module.Module findModule(String name) {
        if (AeroClient.MODULES == null) {
            return null;
        }
        for (var m : AeroClient.MODULES.all) {
            if (m.name.equals(name)) {
                return m;
            }
        }
        return null;
    }

    /** Emotes: reuses the module's own generic Toggle Key as a hold-to-open key for the wheel. */
    public static boolean emoteWheelOpen() {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.emotes || mc.currentScreen != null || mc.getWindow() == null) {
            return false;
        }
        var module = findModule("Emotes");
        if (module == null) {
            return false;
        }
        return Keys.down(mc, module.style().toggleKey);
    }

    /** Per player and tier list: gamemode -> "HT3", "RLT2" (retired) and so on; empty for players without any tier. */
    private static final Map<String, Map<String, String>> TIERS = new java.util.concurrent.ConcurrentHashMap<>();
    /** Lookups running now (Long.MAX_VALUE) or failed ones and when to try them again. */
    private static final Map<String, Long> TIER_WAIT = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.net.http.HttpClient TIER_HTTP = java.net.http.HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(8)).build();
    /** A full lobby asks for everyone at once: only a few at a time. */
    private static final java.util.concurrent.ExecutorService TIER_POOL = java.util.concurrent.Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "aero-tiers");
        t.setDaemon(true);
        return t;
    });

    /**
     * TierTagger: icon and tier of a player for the chosen gamemode, their best one where they have none there, or null.
     * GET mctiers.net/api/rankings/{uuid} returns {"vanilla":{"tier":1-5,"pos":0 high / 1 low,"retired":..},...}, 404 without tiers.
     */
    public static net.minecraft.text.MutableText tierTag(java.util.UUID uuid) {
        ClientConfig c = cfg();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (c == null || !c.tierTagger || uuid == null) {
            return null;
        }
        if (mc.player != null && uuid.equals(mc.player.getUuid())) {
            if (!c.tierShowOwn) {
                return null;
            }
            if (mc.getSession().getUuidOrNull() != null) {
                uuid = mc.getSession().getUuidOrNull(); // some servers give you another one
            }
        }
        Map<String, String> tiers = tiers(uuid, c.tierList == null ? "Mctiers" : c.tierList);
        String mode = c.tierGamemode == null || c.tierGamemode.isBlank() ? "vanilla" : c.tierGamemode.toLowerCase(java.util.Locale.ROOT);
        if (!tiers.containsKey(mode)) {
            mode = tiers.keySet().stream().min(java.util.Comparator.comparing((String m) -> {
                String t = tiers.get(m);
                return t.substring(t.length() - 1) + (t.contains("HT") ? 0 : 1) + m;
            })).orElse(null);
        }
        if (mode == null) {
            return null;
        }
        String tier = tiers.get(mode);
        var tag = net.minecraft.text.Text.empty();
        if (c.tierGamemodeIcon) {
            tag.append(Icons.mode(mode)).append(net.minecraft.text.Text.literal(" "));
        }
        return tag.append(net.minecraft.text.Text.literal(tier).setStyle(net.minecraft.text.Style.EMPTY.withColor(Icons.tierColor(tier)).withBold(true)));
    }

    /** A name with the tier in front of or behind it. */
    public static net.minecraft.text.Text withTier(net.minecraft.text.Text name, net.minecraft.text.Text tier) {
        return "Right".equalsIgnoreCase(cfg().tierSide) ? name.copy().append(" ").append(tier)
                : net.minecraft.text.Text.empty().append(tier).append(" ").append(name);
    }

    private static Map<String, String> tiers(java.util.UUID uuid, String list) {
        String key = uuid + ":" + list;
        Map<String, String> known = TIERS.get(key);
        if (known != null) {
            return known;
        }
        long now = System.currentTimeMillis();
        if (TIER_WAIT.getOrDefault(key, 0L) <= now) {
            TIER_WAIT.put(key, Long.MAX_VALUE);
            TIER_POOL.execute(() -> {
                Map<String, String> found = new java.util.HashMap<>();
                boolean answered = true;
                if (!list.equalsIgnoreCase("PvPTiers")) {
                    answered = lookUpTiers("https://mctiers.net/api/rankings/" + uuid, found);
                }
                if (!list.equalsIgnoreCase("Mctiers") && found.isEmpty()) {
                    answered &= lookUpTiers("https://pvptiers.com/api/profile/" + uuid.toString().replace("-", ""), found);
                }
                if (answered || !found.isEmpty()) {
                    TIERS.put(key, found);
                    TIER_WAIT.remove(key);
                } else {
                    TIER_WAIT.put(key, System.currentTimeMillis() + 60_000);
                }
            });
        }
        return Map.of();
    }

    /** False when the site could not be asked. */
    private static boolean lookUpTiers(String url, Map<String, String> found) {
        try {
            var response = TIER_HTTP.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url))
                    .timeout(java.time.Duration.ofSeconds(8)).header("accept", "application/json").build(),
                    java.net.http.HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return response.statusCode() == 404;
            }
            var json = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject();
            if (json.get("rankings") instanceof com.google.gson.JsonObject inner) {
                json = inner;
            }
            for (var e : json.entrySet()) {
                if (e.getValue() instanceof com.google.gson.JsonObject r && r.get("tier") instanceof com.google.gson.JsonPrimitive tier) {
                    found.put(e.getKey(), (r.has("retired") && r.get("retired").getAsBoolean() ? "R" : "")
                            + (r.has("pos") && r.get("pos").getAsInt() == 1 ? "LT" : "HT") + tier.getAsInt());
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void debugTiers(java.util.UUID uuid, Map<String, String> tiers) {
        TIERS.put(uuid + ":" + cfg().tierList, tiers);
    }
}
