package dev.aero.client.module;

import dev.aero.client.AeroClient;
import dev.aero.client.config.ClientConfig;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public final List<Module> all = new ArrayList<>();

    public Modules() {
        this(AeroClient.CONFIG);
    }

    /** Modules over any config; a fresh one gives every setting's default (Reset module). */
    public Modules(ClientConfig c) {

        // Everything that only cuts drawing work is one module: it is on while any of its switches is on.
        Module[] boost = new Module[1];
        boost[0] = new Module("FPS Boost", "Every FPS switch in one place, sorted by tabs", Category.PERFORMANCE,
                () -> anySwitch(boost[0]), v -> setSwitches(c, boost[0], v))
                .setting("Unlock frame rate on start", () -> c.autoMaxFps, v -> c.autoMaxFps = v).tabLast("Basics")
                .setting("Fast graphics", () -> c.fastGraphics, v -> c.fastGraphics = v).tabLast("Basics")
                .setting("Limit render distance", () -> c.renderDistanceOverride, v -> c.renderDistanceOverride = v).tabLast("Basics")
                .setting("Render distance", () -> c.renderDistanceValue, v -> c.renderDistanceValue = v, 2, 32).nestLast("Limit render distance").tabLast("Basics")
                .setting("No view bobbing", () -> c.noBobbing, v -> c.noBobbing = v).tabLast("Basics")
                .setting("No weather and cave sounds", () -> c.soundCut, v -> c.soundCut = v).tabLast("Basics")
                .setting("Limit particles", () -> c.particleLimiter, v -> c.particleLimiter = v).tabLast("Particles")
                .setting("Most per second", () -> c.maxParticles, v -> c.maxParticles = v, 10, 400).nestLast("Limit particles").tabLast("Particles")
                .setting("No ambient particles", () -> c.fpsBoost, v -> c.fpsBoost = v).tabLast("Particles")
                .setting("No explosions", () -> c.noExplosions, v -> c.noExplosions = v).tabLast("Particles")
                .setting("No fireworks", () -> c.noFireworks, v -> c.noFireworks = v).tabLast("Particles")
                .setting("No block breaking", () -> c.noBreakParticles, v -> c.noBreakParticles = v).tabLast("Particles")
                .setting("No potion swirls", () -> c.noPotionParticles, v -> c.noPotionParticles = v).tabLast("Particles")
                .setting("No enchanting table", () -> c.hideEnchantParticles, v -> c.hideEnchantParticles = v).tabLast("Particles")
                .setting("Limit entity distance", () -> c.entityDistance, v -> c.entityDistance = v).tabLast("Entities")
                .setting("Entity range", () -> c.entityRange, v -> c.entityRange = v, 16, 128).nestLast("Limit entity distance").tabLast("Entities")
                .setting("No shadows", () -> c.noShadows, v -> c.noShadows = v).tabLast("Entities")
                .setting("Hide far dropped items", () -> c.itemLimiter, v -> c.itemLimiter = v).tabLast("Entities")
                .setting("Hide all dropped items", () -> c.hideDroppedItems, v -> c.hideDroppedItems = v).tabLast("Entities")
                .setting("Hide far XP orbs", () -> c.hideXpOrbs, v -> c.hideXpOrbs = v).tabLast("Entities")
                .setting("Hide armor stands", () -> c.hideArmorStands, v -> c.hideArmorStands = v).tabLast("Entities")
                .setting("Hide frames and paintings", () -> c.hideFrames, v -> c.hideFrames = v).tabLast("Entities")
                .setting("Hide chests, signs, banners", () -> c.hideTileEntities, v -> c.hideTileEntities = v).tabLast("Entities")
                .setting("Hide falling blocks", () -> c.hideFalling, v -> c.hideFalling = v).tabLast("Entities")
                .setting("Hide primed TNT", () -> c.hideTnt, v -> c.hideTnt = v).tabLast("Entities")
                .setting("Hide projectiles", () -> c.hideProjectiles, v -> c.hideProjectiles = v).tabLast("Entities")
                .setting("Hide passive mobs", () -> c.hidePassiveMobs, v -> c.hidePassiveMobs = v).tabLast("Entities")
                .setting("Hide other players", () -> c.hideOtherPlayers, v -> c.hideOtherPlayers = v).tabLast("Entities")
                .setting("No rain and snow", () -> c.noWeather, v -> c.noWeather = v).tabLast("World")
                .setting("No lightning", () -> c.noLightning, v -> c.noLightning = v).tabLast("World")
                .setting("No clouds", () -> c.cloudsOff, v -> c.cloudsOff = v).tabLast("World")
                .setting("No fog", () -> c.noFog, v -> c.noFog = v).tabLast("World")
                .setting("No sky", () -> c.hideSky, v -> c.hideSky = v).tabLast("World")
                .setting("No stars", () -> c.hideStars, v -> c.hideStars = v).tabLast("World")
                .setting("No beacon beams", () -> c.noBeacons, v -> c.noBeacons = v).tabLast("World")
                .setting("No enchantment glint", () -> c.noGlint, v -> c.noGlint = v).tabLast("World")
                .setting("Skip screen overlays", () -> c.uiBoost && c.uiBoostOverlays, v -> uiBoost(c, v, c.uiBoost && c.uiBoostToasts)).tabLast("Screen")
                .setting("Skip toasts", () -> c.uiBoost && c.uiBoostToasts, v -> uiBoost(c, c.uiBoost && c.uiBoostOverlays, v)).tabLast("Screen")
                .setting("Plain module list", () -> c.fastHud, v -> c.fastHud = v).tabLast("Screen")
                .setting("Hide boss bar", () -> c.hideBossBar, v -> c.hideBossBar = v).tabLast("Screen");
        add(boost[0]);
        add(new Module("Aggressive Culling", "Skips entities and block entities hidden behind solid blocks", Category.PERFORMANCE,
                () -> c.aggressiveCulling, v -> c.aggressiveCulling = v)
                .setting("Block entities", () -> c.cullBlockEntities, v -> c.cullBlockEntities = v)
                .setting("Always show players", () -> c.cullKeepPlayers, v -> c.cullKeepPlayers = v)
                .setting("Min distance", () -> c.cullMinDistance, v -> c.cullMinDistance = v, 4, 32));
        add(new Module("Ping Boost", "Low-delay connection and a high-priority network thread (applies on the next server join)", Category.PERFORMANCE,
                () -> c.pingBoost, v -> c.pingBoost = v));
        add(new Module("Unfocused CPU", "Low FPS when the window is not focused", Category.PERFORMANCE,
                () -> c.unfocusedCpu, v -> c.unfocusedCpu = v)
                .setting("FPS", () -> c.unfocusedFps, v -> c.unfocusedFps = v, 5, 60)
                .setting("Mute in background", () -> c.unfocusedMute, v -> c.unfocusedMute = v));

        add(new Module("Interface Color", "Accent color of the Aero Client menus and HUD", Category.RENDER,
                () -> true, v -> { })
                .settingColor("Accent", () -> c.uiAccent, v -> c.uiAccent = v)
                .setting("Style vanilla UI (hotbar, inventories, buttons)", () -> c.vanillaUi, v -> c.vanillaUi = v)
                .setting("Aero title screen (off = vanilla)", () -> c.aeroTitleScreen, v -> c.aeroTitleScreen = v)
                .settingF("Menu background opacity %", () -> (double) c.menuGlass, v -> c.menuGlass = (float) v, 10, 100));
        add(new Module("Fullbright", "Maximum gamma / night vision look", Category.RENDER,
                () -> c.fullbright, v -> c.fullbright = v)
                .setting("Mode", () -> c.fullbrightMode, v -> c.fullbrightMode = v, "Gamma", "Night vision")
                .settingF("Brightness", () -> (double) c.brightness, v -> c.brightness = (float) v, 1, 15)
                .setting("Smooth fade", () -> c.fullbrightFade, v -> c.fullbrightFade = v));
        add(new Module("No Hurtcam", "Removes screen shake when hit", Category.RENDER,
                () -> c.noHurtcam, v -> c.noHurtcam = v));
        add(new Module("Low Fire", "Smaller first-person fire overlay", Category.RENDER,
                () -> c.lowFire, v -> c.lowFire = v));
        add(new Module("No Vignette", "Hides the dark screen vignette", Category.RENDER,
                () -> c.noVignette, v -> c.noVignette = v));
        add(new Module("Hide Scoreboard", "Hides the sidebar scoreboard", Category.RENDER,
                () -> c.hideScoreboard, v -> c.hideScoreboard = v));
        add(new Module("Clear Water", "No water or lava fog and overlay", Category.RENDER,
                () -> c.cleanWater, v -> c.cleanWater = v));
        add(new Module("Hide Armor", "Hides worn armor models", Category.PLAYER,
                () -> c.hideArmor, v -> c.hideArmor = v)
                .setting("Hide Helmet", () -> c.hideHelmet, v -> c.hideHelmet = v)
                .setting("Hide Chestplate", () -> c.hideChestplate, v -> c.hideChestplate = v)
                .setting("Hide Leggings", () -> c.hideLeggings, v -> c.hideLeggings = v)
                .setting("Hide Boots", () -> c.hideBoots, v -> c.hideBoots = v)
                .setting("Self", () -> c.hideArmorSelf, v -> c.hideArmorSelf = v)
                .setting("Others", () -> c.hideArmorOthers, v -> c.hideArmorOthers = v));
        add(new Module("Clean View", "Hides potion swirls, arrows and sprint dust", Category.PLAYER,
                () -> c.cleanView, v -> c.cleanView = v)
                .setting("Hide Stuck Arrows", () -> c.cleanArrows, v -> c.cleanArrows = v)
                .setting("Hide Fire Overlay", () -> c.hideFireOverlay, v -> c.hideFireOverlay = v)
                .setting("Hide Potion Swirls", () -> c.cleanPotionSwirls, v -> c.cleanPotionSwirls = v)
                .setting("Hide Sprint Dust", () -> c.cleanSprintDust, v -> c.cleanSprintDust = v)
                .setting("Hide Own Hands", () -> c.hideHands, v -> c.hideHands = v)
                .setting("No Swing Animation", () -> c.noSwing, v -> c.noSwing = v));
        add(new Module("Hand Tweaks", "First-person viewmodel offset", Category.RENDER,
                () -> c.handTweaks, v -> c.handTweaks = v)
                .setting("Style", () -> c.handStyle, v -> c.handStyle = v, "Normal", "Custom", "Mini")
                .settingF("Speed", () -> (double) c.handSpeed, v -> c.handSpeed = (float) v, 0.1, 3)
                .setting("Restart instantly", () -> c.handRestart, v -> c.handRestart = v)
                .settingF("Custom X", () -> (double) c.customX, v -> c.customX = (float) v, -2, 2)
                .settingF("Custom Y", () -> (double) c.customY, v -> c.customY = (float) v, -2, 2)
                .settingF("Custom Z", () -> (double) c.customZ, v -> c.customZ = (float) v, -2, 2)
                .settingF("Custom Pitch", () -> (double) c.customPitch, v -> c.customPitch = (float) v, -180, 180)
                .settingF("Custom Yaw", () -> (double) c.customYaw, v -> c.customYaw = (float) v, -180, 180)
                .settingF("Custom Roll", () -> (double) c.customRoll, v -> c.customRoll = (float) v, -180, 180)
                .settingF("Main Scale", () -> (double) c.mainScale, v -> c.mainScale = (float) v, 0.2, 2)
                .settingF("Off Scale", () -> (double) c.offScale, v -> c.offScale = (float) v, 0.2, 2));
        add(new Module("Nametags", "Own-name and nametag scale", Category.RENDER,
                () -> c.nametags, v -> c.nametags = v)
                .settingF("Scale", () -> (double) c.nametagScale, v -> c.nametagScale = (float) v, 0.5, 3)
                .settingF("Height offset", () -> (double) c.nametagYOffset, v -> c.nametagYOffset = (float) v, -1, 2)
                .setting("Show Own Nametag", () -> c.ownNametag, v -> c.ownNametag = v)
                .setting("\"L\" badge for friends", () -> c.nametagBadge, v -> c.nametagBadge = v));
        add(new Module("Client Badge", "Blue A next to Aero Client users in nametags, tab list and chat", Category.RENDER,
                () -> c.badgeEnabled, v -> c.badgeEnabled = v)
                .setting("Who", () -> c.badgeMode, v -> c.badgeMode = v, "All clients", "Friends only")
                .setting("Nametags", () -> c.badgeNametag, v -> c.badgeNametag = v)
                .setting("Tab list", () -> c.badgeTab, v -> c.badgeTab = v)
                .setting("Chat", () -> c.badgeChat, v -> c.badgeChat = v)
                .setting("Share profile online", () -> c.shareProfile, v -> c.shareProfile = v)
                .settingText("Server URL", () -> c.apiBase, v -> c.apiBase = v)
                .settingAction("Delete my data", "Delete", dev.aero.client.social.AeroApi::deleteMe));
        add(new Module("Time Changer", "Client-only world time", Category.RENDER,
                () -> c.timeChanger, v -> c.timeChanger = v)
                .setting("Time", () -> c.timePreset, v -> c.timePreset = v, "Day", "Noon", "Sunset", "Night", "Midnight", "Custom")
                .settingF("Custom ticks", () -> (double) c.customTicks, v -> c.customTicks = (float) v, 0, 24000));
        add(new Module("Weather Changer", "Client-only rain or clear sky", Category.RENDER,
                () -> c.weatherChanger, v -> c.weatherChanger = v)
                .setting("Weather", () -> c.weatherMode, v -> {
                    c.weatherMode = v;
                    c.weatherClear = "Clear".equalsIgnoreCase(v);
                }, "Clear", "Rain", "Thunder"));
        add(new Module("Freelook", "Hold a key to look around your character in third person without turning", Category.PLAYER,
                () -> c.freelook, v -> c.freelook = v)
                .settingKey("Freelook key", () -> c.freelookKey, v -> c.freelookKey = v)
                .setting("Toggle instead of hold", () -> c.freelookToggle, v -> c.freelookToggle = v));
        add(new Module("Zoom", "Hold zoom key to zoom the camera", Category.PLAYER,
                () -> c.zoom, v -> c.zoom = v)
                .settingKey("Zoom key", () -> c.zoomKey, v -> c.zoomKey = v)
                .setting("Toggle", () -> c.zoomToggle, v -> c.zoomToggle = v)
                .settingF("Initial zoom", () -> (double) c.zoomInitial, v -> c.zoomInitial = (float) v, 1, 10)
                .settingF("Zoom in time", () -> (double) c.zoomInTime, v -> c.zoomInTime = (float) v, 0, 3)
                .settingF("Zoom out time", () -> (double) c.zoomOutTime, v -> c.zoomOutTime = (float) v, 0, 3)
                .setting("Scroll zoom", () -> c.zoomScroll, v -> c.zoomScroll = v)
                .setting("Affect hand FOV", () -> c.zoomHands, v -> c.zoomHands = v));
        add(new Module("Hide Inventory Model", "Hides the player preview in inventory", Category.PLAYER,
                () -> c.hideInvModel, v -> c.hideInvModel = v)
                .setting("Transparent", () -> c.hideInvTransparent, v -> c.hideInvTransparent = v));
        add(new Module("Totem Tweaks", "Resize the totem and its pop", Category.PVP,
                () -> c.totemTweaks, v -> c.totemTweaks = v)
                .settingF("Totem size", () -> (double) c.totemSize, v -> c.totemSize = (float) v, 0.2, 3)
                .tabLast("Totem")
                .settingF("Totem opacity", () -> (double) c.totemOpacity, v -> c.totemOpacity = (float) v, 0, 100)
                .tabLast("Totem")
                .setting("Disable equip animation", () -> c.totemNoEquip, v -> c.totemNoEquip = v)
                .tabLast("Totem")
                .settingF("Pop size", () -> (double) c.totemPopSize, v -> c.totemPopSize = (float) v, 0.2, 3)
                .tabLast("Pop")
                .settingF("Pop duration", () -> (double) c.totemPopDuration, v -> c.totemPopDuration = (float) v, 1, 80)
                .tabLast("Pop")
                .setting("Centre the pop", () -> c.totemPopCentre, v -> c.totemPopCentre = v)
                .tabLast("Pop")
                .settingF("Pop opacity", () -> (double) c.totemPopOpacity, v -> c.totemPopOpacity = (float) v, 0, 100)
                .tabLast("Pop")
                .setting("Disable particles", () -> c.totemPopNoParticles, v -> c.totemPopNoParticles = v)
                .tabLast("Particles")
                .settingF("Particle amount", () -> (double) c.totemPopParticleCount, v -> c.totemPopParticleCount = (float) v, 0, 1)
                .tabLast("Particles").nestLastWhenOff("Disable particles"));

        add(new Module("Block Overlay", "Color and fill the block outline", Category.RENDER,
                () -> c.blockOverlay, v -> c.blockOverlay = v)
                .setting("Outline", () -> c.blockOverlayOutline, v -> c.blockOverlayOutline = v)
                .setting("Faces", () -> c.blockOverlayFaces, v -> c.blockOverlayFaces = v)
                .setting("Through walls", () -> c.blockOverlayThroughWalls, v -> c.blockOverlayThroughWalls = v));
        add(new Module("Cobweb Tweaks", "See through and recolor cobwebs", Category.RENDER,
                () -> c.cobwebTweaks, v -> c.cobwebTweaks = v)
                .settingF("Opacity", () -> (double) c.cobwebOpacity, v -> c.cobwebOpacity = (float) v, 0, 100));
        add(new Module("Custom End Crystals", "Restyle the crystal, part by part", Category.RENDER,
                () -> c.customEndCrystals, v -> c.customEndCrystals = v)
                .setting("Mode", () -> c.crystalMode, v -> c.crystalMode = v, "Default", "Flat", "No Frame")
                .settingF("Scale", () -> (double) c.crystalScale, v -> c.crystalScale = (float) v, 0.2, 3)
                .settingF("Rotation speed", () -> (double) c.crystalRotationSpeed, v -> c.crystalRotationSpeed = (float) v, 0, 5)
                .settingF("Bounce height", () -> (double) c.crystalBounceHeight, v -> c.crystalBounceHeight = (float) v, 0, 3)
                .settingF("Bounce speed", () -> (double) c.crystalBounceSpeed, v -> c.crystalBounceSpeed = (float) v, 0, 5)
                .settingF("Height offset", () -> (double) c.crystalHeightOffset, v -> c.crystalHeightOffset = (float) v, -2, 2)
                .settingF("Opacity", () -> (double) c.crystalOpacity, v -> c.crystalOpacity = (float) v, 0, 100));
        add(new Module("Death Animation", "Remove the death flop", Category.RENDER,
                () -> c.deathAnimation, v -> c.deathAnimation = v)
                .settingText("Entities", () -> c.deathAnimationEntities, v -> c.deathAnimationEntities = v)
                .settingF("Death time", () -> (double) c.deathTime, v -> c.deathTime = (float) v, 0, 40)
                .settingF("Overlay time", () -> (double) c.deathOverlayTime, v -> c.deathOverlayTime = (float) v, 0, 40)
                .settingF("Opacity", () -> (double) c.deathOpacity, v -> c.deathOpacity = (float) v, 0, 100));
        add(new Module("Hitboxes", "Boxes on players, crystals and more", Category.RENDER,
                () -> c.hitboxes, v -> c.hitboxes = v)
                .setting("Players", () -> c.hitboxPlayers, v -> c.hitboxPlayers = v)
                .setting("End crystals", () -> c.hitboxEndCrystals, v -> c.hitboxEndCrystals = v)
                .setting("Pearls", () -> c.hitboxPearls, v -> c.hitboxPearls = v)
                .setting("Arrows", () -> c.hitboxArrows, v -> c.hitboxArrows = v)
                .setting("Entities", () -> c.hitboxEntities, v -> c.hitboxEntities = v)
                .setting("Teams", () -> c.hitboxTeams, v -> c.hitboxTeams = v));
        add(new Module("Motion Blur", "Smear the view as it moves", Category.PREVIEW,
                () -> c.motionBlur, v -> c.motionBlur = v)
                .setting("Style", () -> c.motionBlurStyle, v -> c.motionBlurStyle = v, "Blur", "Simple")
                .setting("Strength", () -> c.motionBlurStrength, v -> c.motionBlurStrength = v, "Low", "Medium", "High")
                .setting("Amount %", () -> c.motionBlurAmount, v -> c.motionBlurAmount = v, 10, 100));
        add(new Module("Sky Changer", "Recolor the overworld sky, horizon glow and fog", Category.RENDER,
                () -> c.skyChanger, v -> c.skyChanger = v)
                .setting("Preset", () -> c.skyPreset, v -> c.skyPreset = v, "Custom", "Sunset", "Dusk", "Midnight", "Cotton Candy", "Toxic", "Blood", "Ocean", "Rainbow")
                .settingColor("Sky color (Custom)", () -> c.skyChangerColor, v -> c.skyChangerColor = v)
                .settingColor("Horizon color (Custom)", () -> c.skyChangerHorizon, v -> c.skyChangerHorizon = v)
                .setting("Brightness %", () -> c.skyBrightness, v -> c.skyBrightness = v, 20, 150)
                .setting("Always show horizon glow", () -> c.skyGlowAlways, v -> c.skyGlowAlways = v)
                .setting("Always show stars", () -> c.skyStars, v -> c.skyStars = v)
                .setting("Fog matches sky", () -> c.skyFogMatch, v -> c.skyFogMatch = v));
        add(new Module("Loading Screen", "Aero-styled startup loading screen (applies on next launch)", Category.RENDER,
                () -> c.aeroLoadingScreen, v -> c.aeroLoadingScreen = v));
        add(new Module("Shulker Tooltips", "Hover a shulker box to see its contents as a grid", Category.PLAYER,
                () -> c.shulkerTooltips, v -> c.shulkerTooltips = v)
                .setting("Only while holding Shift", () -> c.shulkerTooltipsShift, v -> c.shulkerTooltipsShift = v)
                .setting("Show empty slots", () -> c.shulkerTooltipsEmptySlots, v -> c.shulkerTooltipsEmptySlots = v)
                .setting("Hide vanilla item list", () -> c.shulkerTooltipsHideList, v -> c.shulkerTooltipsHideList = v));
        add(new Module("Color Saturation", "Make the world more vivid or wash it out", Category.RENDER,
                () -> c.colorSaturation, v -> c.colorSaturation = v)
                .setting("Saturation %", () -> c.colorSaturationAmount, v -> c.colorSaturationAmount = v, 0, 200));
        add(new Module("Nostalgia", "Crystals, lighting and glint as they were", Category.RENDER,
                () -> c.nostalgia, v -> c.nostalgia = v)
                .setting("Old Crystals", () -> c.nostalgiaOldCrystals, v -> c.nostalgiaOldCrystals = v)
                .setting("Old Lighting", () -> c.nostalgiaOldLighting, v -> c.nostalgiaOldLighting = v)
                .setting("Old Glint", () -> c.nostalgiaOldGlint, v -> c.nostalgiaOldGlint = v)
                .setting("Old Hurt Camera", () -> c.nostalgiaOldHurtCamera, v -> c.nostalgiaOldHurtCamera = v)
                .setting("Potion Glint", () -> c.nostalgiaPotionGlint, v -> c.nostalgiaPotionGlint = v)
                .setting("Old Potions", () -> c.nostalgiaOldPotions, v -> c.nostalgiaOldPotions = v)
                .setting("Old Walk Animation", () -> c.nostalgiaOldWalk, v -> c.nostalgiaOldWalk = v));
        add(new Module("Pop Chams", "Outline of the player where their totem popped", Category.PREVIEW,
                () -> c.popChams, v -> c.popChams = v)
                .setting("Show Own Pops", () -> c.popChamsShowOwn, v -> c.popChamsShowOwn = v)
                .settingF("Duration (s)", () -> (double) c.popChamsSeconds, v -> c.popChamsSeconds = (float) v, 0.2, 10)
                .settingColor("Color", () -> c.popChamsColor, v -> c.popChamsColor = v)
                .setting("Fade Over Time", () -> c.popChamsFadeOverTime, v -> c.popChamsFadeOverTime = v)
                .setting("Disperse Enabled", () -> c.popChamsDisperse, v -> c.popChamsDisperse = v)
                .setting("Filled Model Enabled", () -> c.popChamsFilledModel, v -> c.popChamsFilledModel = v)
                .setting("Wireframe Enabled", () -> c.popChamsWireframe, v -> c.popChamsWireframe = v));
        dev.aero.client.OptimizerMods.attach(all.get(all.size() - 1), dev.aero.client.OptimizerMods.POP_CHAMS);
        add(new Module("Renders", "Hand shader and glowing end crystals", Category.PREVIEW,
                () -> c.renders, v -> c.renders = v)
                .setting("Hand shader", () -> c.rendersHandShader, v -> c.rendersHandShader = v, "None", "Chrome", "Rainbow")
                .setting("End crystal glow", () -> c.rendersEndCrystalsGlow, v -> c.rendersEndCrystalsGlow = v)
                .settingF("Glow strength", () -> (double) c.crystalGlowStrength, v -> c.crystalGlowStrength = (float) v, 0, 100)
                .settingColor("Glow color", () -> c.crystalGlowColor, v -> c.crystalGlowColor = v));
        add(new Module("TierTagger", "PvP tiers on nametags", Category.RENDER,
                () -> c.tierTagger, v -> c.tierTagger = v)
                .setting("Tier list", () -> c.tierList, v -> c.tierList = v, "Mctiers", "PvPTiers", "Both")
                .setting("Gamemode", () -> c.tierGamemode, v -> c.tierGamemode = v,
                        "vanilla", "uhc", "pot", "nethop", "smp", "sword", "axe", "mace")
                .setting("Tier Side", () -> c.tierSide, v -> c.tierSide = v, "Left", "Right")
                .setting("Show in tab", () -> c.tierShowTab, v -> c.tierShowTab = v)
                .setting("Gamemode icon", () -> c.tierGamemodeIcon, v -> c.tierGamemodeIcon = v)
                .setting("Show own", () -> c.tierShowOwn, v -> c.tierShowOwn = v)
                .setting("Show in chat", () -> c.tierShowChat, v -> c.tierShowChat = v));
        add(new Module("Transparent Players", "See-through player models", Category.RENDER,
                () -> c.transparentPlayers, v -> c.transparentPlayers = v)
                .settingF("Body opacity", () -> (double) c.transparentBodyOpacity, v -> c.transparentBodyOpacity = (float) v, 0, 100)
                .settingF("Armor opacity", () -> (double) c.transparentArmorOpacity, v -> c.transparentArmorOpacity = (float) v, 0, 100)
                .setting("Self", () -> c.transparentSelf, v -> c.transparentSelf = v)
                .setting("Only when damaged", () -> c.transparentOnlyDamaged, v -> c.transparentOnlyDamaged = v));

        add(new Module("Crossbow Tweaks", "Show loaded arrow type", Category.PVP,
                () -> c.crossbowTweaks, v -> c.crossbowTweaks = v)
                .setting("In inventory", () -> c.crossbowInInv, v -> c.crossbowInInv = v)
                .expandLast()
                .settingColor("Plain arrow color", () -> c.crossbowArrowColor, v -> c.crossbowArrowColor = v)
                .nestLast("In inventory")
                .setting("In hotbar", () -> c.crossbowInHotbar, v -> c.crossbowInHotbar = v)
                .settingF("Opacity", () -> (double) c.crossbowOpacity, v -> c.crossbowOpacity = (float) v, 0, 100));
        add(new Module("Crosshair", "Draw your own crosshair", Category.PVP,
                () -> c.customCrosshair, v -> c.customCrosshair = v)
                .setting("Style", () -> c.crosshairStyle, v -> c.crosshairStyle = v,
                        "Vanilla", "Cross", "Circle", "Square", "Triangle", "Arrow", "Drawn")
                .settingAction("Draw own", "Edit", () -> {
                    var mc = net.minecraft.client.MinecraftClient.getInstance();
                    if (AeroClient.CONFIG != null) {
                        AeroClient.CONFIG.customCrosshair = true;
                        AeroClient.CONFIG.crosshairStyle = "Drawn";
                        AeroClient.CONFIG.crosshairUseDrawing = true;
                    }
                    mc.setScreen(new dev.aero.client.ui.DrawCrosshairScreen(mc.currentScreen));
                })
                .setting("Length", () -> c.crosshairArm, v -> c.crosshairArm = v, 2, 16)
                .setting("Gap", () -> c.crosshairGap, v -> c.crosshairGap = v, 0, 12)
                .settingF("Thickness", () -> (double) c.crosshairThickness, v -> c.crosshairThickness = (float) v, 0.5, 6)
                .settingColor("Color", () -> c.crosshairColor, v -> c.crosshairColor = v)
                .setting("Outline", () -> c.crosshairOutline, v -> c.crosshairOutline = v)
                .expandLast()
                .settingColor("Outline color", () -> c.crosshairOutlineColor, v -> c.crosshairOutlineColor = v)
                .nestLast("Outline")
                .setting("Center dot", () -> c.crosshairDot, v -> c.crosshairDot = v)
                .expandLast()
                .settingColor("Dot color", () -> c.crosshairDotColor, v -> c.crosshairDotColor = v)
                .nestLast("Center dot")
                .setting("Rainbow", () -> c.crosshairRainbow, v -> c.crosshairRainbow = v)
                .setting("Dynamic attack", () -> c.crosshairDynamicAttack, v -> c.crosshairDynamicAttack = v)
                .setting("Third person", () -> c.crosshairThirdPerson, v -> c.crosshairThirdPerson = v)
                .setting("When HUD hidden", () -> c.crosshairWhenHidden, v -> c.crosshairWhenHidden = v)
                .setting("Cooldown ring", () -> c.crosshairCooldown, v -> c.crosshairCooldown = v)
                .setting("Player Hover", () -> c.crosshairHover, v -> c.crosshairHover = v)
                .expandLast()
                .settingColor("Hover color", () -> c.crosshairHoverColor, v -> c.crosshairHoverColor = v)
                .nestLast("Player Hover")
                .settingF("Hover Range", () -> (double) c.crosshairHoverRange, v -> c.crosshairHoverRange = (float) v, 1, 16)
                .nestLast("Player Hover")
                .setting("Hostile highlight", () -> c.crosshairHighlightHostiles, v -> c.crosshairHighlightHostiles = v)
                .setting("Passive highlight", () -> c.crosshairHighlightPassives, v -> c.crosshairHighlightPassives = v));
        add(new Module("Crosshair Addons", "Markers only — uses vanilla or the Crosshair module", Category.PVP,
                () -> c.crosshairAddons, v -> c.crosshairAddons = v)
                .setting("Icon gap", () -> c.addonGap, v -> c.addonGap = v, 0, 12)
                .setting("Environment blend", () -> c.addonEnvBlend, v -> c.addonEnvBlend = v)
                .setting("Show in third person", () -> c.addonThirdPerson, v -> c.addonThirdPerson = v)
                .setting("Elytra indicator", () -> c.addonElytra, v -> c.addonElytra = v)
                .setting("Entity indicator", () -> c.addonEntity, v -> c.addonEntity = v)
                .setting("Entity: show all entities", () -> c.addonEntityShowAll, v -> c.addonEntityShowAll = v)
                .settingText("Entity: match list (comma, empty = hostile)",
                        () -> c.addonEntityList, v -> c.addonEntityList = v)
                .setting("Shield indicator", () -> c.addonShield, v -> c.addonShield = v)
                .setting("Shield: factor in delay", () -> c.addonShieldFactorDelay, v -> c.addonShieldFactorDelay = v)
                .setting("Shield break", () -> c.addonShieldBreak, v -> c.addonShieldBreak = v)
                .setting("Shield break: stop on anim end", () -> c.addonShieldBreakStopOnAnimEnd, v -> c.addonShieldBreakStopOnAnimEnd = v)
                .setting("Shield break: duration", () -> c.addonShieldBreakDuration, v -> c.addonShieldBreakDuration = v, 1, 40)
                .setting("Hitmarker", () -> c.addonHitmarker, v -> c.addonHitmarker = v)
                .setting("Hitmarker: toggle on attack", () -> c.addonHitmarkerToggleOnAttack, v -> c.addonHitmarkerToggleOnAttack = v)
                .setting("Hitmarker: stop on anim end", () -> c.addonHitmarkerStopOnAnimEnd, v -> c.addonHitmarkerStopOnAnimEnd = v)
                .setting("Hitmarker: duration", () -> c.addonHitmarkerDuration, v -> c.addonHitmarkerDuration = v, 1, 40));
        add(new Module("Auto Text", "Chat message on kill", Category.PLAYER,
                () -> c.autoText, v -> c.autoText = v)
                .settingText("Text", () -> c.autoTextMessage, v -> c.autoTextMessage = v)
                .settingText("Presets (/at name)", () -> c.autoTextPresets, v -> c.autoTextPresets = v)
                .settingF("Delay (ticks)", () -> (double) c.autoTextDelayTicks, v -> c.autoTextDelayTicks = (float) v, 0, 40)
                .settingF("Cooldown (s)", () -> (double) c.autoTextCooldown, v -> c.autoTextCooldown = (float) v, 0, 30)
                .settingF("Kill Range", () -> (double) c.autoTextKillRange, v -> c.autoTextKillRange = (float) v, 4, 64)
                .settingText("Chat Trigger", () -> c.autoTextChatTrigger, v -> c.autoTextChatTrigger = v));
        add(new Module("Damage Tint", "Tint a hurt player's model (third-person self, or any other player) toward a color - skin, armor and held item all included", Category.PVP,
                () -> c.damageTint, v -> c.damageTint = v)
                .setting("Armor only", () -> c.damageTintArmorOnly, v -> c.damageTintArmorOnly = v)
                .setting("Chroma", () -> c.damageTintChroma, v -> c.damageTintChroma = v)
                .settingF("Speed", () -> (double) c.damageTintSpeed, v -> c.damageTintSpeed = (float) v, 0.05, 2));
        add(new Module("Optimizer", "All PvP lag cuts in one place", Category.PVP,
                () -> c.optimizersModule, v -> c.optimizersModule = v)
                .setting("Skip crystal particles", () -> c.crystalOptimizerParticles, v -> c.crystalOptimizerParticles = v)
                .setting("Mute crystal sound", () -> c.crystalOptimizerSound, v -> c.crystalOptimizerSound = v)
                .setting("Crystal zero delay", () -> c.crystalZeroDelay, v -> c.crystalZeroDelay = v)
                .setting("Limit crystal range",() -> c.crystalOptimizerRange, v -> c.crystalOptimizerRange = v)
                .setting("Crystal range", () -> c.crystalOptimizerRangeValue, v -> c.crystalOptimizerRangeValue = v, 8, 64)
                .setting("Anchor instant swing", () -> c.anchorOptimizerSwing, v -> c.anchorOptimizerSwing = v)
                .setting("Pearl instant swing", () -> c.pearlOptimizerSwing, v -> c.pearlOptimizerSwing = v)
                .setting("Shield instant raise", () -> c.shieldOptimizerInstant, v -> c.shieldOptimizerInstant = v)
                .setting("Crossbow instant swing", () -> c.crossbowOptimizerSwing, v -> c.crossbowOptimizerSwing = v));
        dev.aero.client.OptimizerMods.attach(all.get(all.size() - 1), dev.aero.client.OptimizerMods.SUPPORTED);
        add(new Module("Shield Tweaks", "Recolors the shield: green ready, red disabled. Opacity applies to the shield.", Category.PVP,
                () -> c.shieldTweaks, v -> c.shieldTweaks = v)
                .setting("Ready (green)", () -> c.shieldReady, v -> c.shieldReady = v)
                .settingColor("Ready color", () -> c.shieldReadyColor, v -> c.shieldReadyColor = v)
                .nestLast("Ready (green)")
                .setting("Disabled (red)", () -> c.shieldDisabled, v -> c.shieldDisabled = v)
                .settingColor("Disabled color", () -> c.shieldDisabledColor, v -> c.shieldDisabledColor = v)
                .nestLast("Disabled (red)")
                .setting("Blocking", () -> c.shieldBlocking, v -> c.shieldBlocking = v)
                .settingF("Shield opacity", () -> (double) c.shieldOpacity, v -> c.shieldOpacity = (float) v, 0, 100)
                .setting("Own shield only", () -> c.shieldOwnOnly, v -> c.shieldOwnOnly = v)
                .setting("Fix blocking animation", () -> c.shieldFixAnim, v -> c.shieldFixAnim = v));
        dev.aero.client.OptimizerMods.attach(all.get(all.size() - 1), dev.aero.client.OptimizerMods.SHIELD);
        add(new Module("Toggle Sprint", "Keeps sprint on while moving forward", Category.HUD,
                () -> c.toggleSprint, v -> c.toggleSprint = v)
                .setting("Always sprint", () -> c.alwaysSprint, v -> c.alwaysSprint = v)
                .setting("Toggle sneak", () -> c.toggleSneak, v -> c.toggleSneak = v));
        add(new Module("Combo", "Counts consecutive hits on the same target", Category.HUD,
                () -> c.comboHud, v -> c.comboHud = v));
        add(new Module("CPS", "Shows your own click rate", Category.HUD,
                () -> c.cpsHud, v -> c.cpsHud = v));

        add(new Module("Armor HUD", "Armor durability", Category.HUD,
                () -> c.armorHud, v -> c.armorHud = v)
                .setting("Durability style", () -> c.armorDurabilityStyle, v -> c.armorDurabilityStyle = v, "Bars", "Text", "None")
                .setting("Layout", () -> c.armorLayout, v -> c.armorLayout = v, "Horizontal", "Vertical")
                .setting("Color by durability", () -> c.armorDurabilityColor, v -> c.armorDurabilityColor = v)
                .setting("Break warning", () -> c.armorBreakWarning, v -> c.armorBreakWarning = v)
                .setting("Held item", () -> c.armorHeldItem, v -> c.armorHeldItem = v)
                .setting("Durability on all items", () -> c.durabilityOnItems, v -> c.durabilityOnItems = v));
        add(new Module("Coordinates", "XYZ position", Category.HUD,
                () -> c.coordsHud, v -> c.coordsHud = v)
                .setting("Shadow", () -> c.coordsShadow, v -> c.coordsShadow = v));
        add(new Module("FPS", "Shows frames per second", Category.HUD,
                () -> c.fpsHud, v -> c.fpsHud = v)
                .setting("Shadow", () -> c.fpsShadow, v -> c.fpsShadow = v));
        add(new Module("GUI Tweaks", "Cleaner vanilla GUI spacing", Category.HUD,
                () -> c.guiTweaks, v -> c.guiTweaks = v)
                .setting("HUD Tweaks", () -> c.guiHudTweaks, v -> c.guiHudTweaks = v)
                .settingF("Esc Menu Scale", () -> (double) c.escHudScale, v -> c.escHudScale = (float) v, 0.5, 2.0)
                .setting("Esc Menu Height", () -> c.escMenuOffsetY, v -> c.escMenuOffsetY = v, -120, 200)
                .setting("No Item Name", () -> c.guiNoItemName, v -> c.guiNoItemName = v)
                .setting("Hide Selector", () -> c.guiHideSelector, v -> c.guiHideSelector = v)
                .setting("Hide Action Bar", () -> c.guiHideActionBar, v -> c.guiHideActionBar = v)
                .settingF("Container background %", () -> (double) c.guiContainerOpacity, v -> c.guiContainerOpacity = (float) v, 0, 100)
                .settingF("Tooltip opacity %", () -> (double) c.guiTooltipOpacity, v -> c.guiTooltipOpacity = (float) v, 0, 100)
                .setting("Inventory Tweaks", () -> c.guiInventoryTweaks, v -> c.guiInventoryTweaks = v)
                .settingF("Inventory Scale", () -> (double) c.guiInventoryScale, v -> c.guiInventoryScale = (float) v, 0.5, 2.0)
                .setting("Hotbar", () -> c.guiHotbar, v -> c.guiHotbar = v)
                .setting("Health", () -> c.guiHealth, v -> c.guiHealth = v)
                .setting("Armor", () -> c.guiArmor, v -> c.guiArmor = v)
                .setting("Hunger", () -> c.guiHunger, v -> c.guiHunger = v)
                .setting("Scoreboard", () -> c.guiScoreboard, v -> c.guiScoreboard = v)
                .setting("Chat", () -> c.guiChat, v -> c.guiChat = v)
                .setting("Boss bar", () -> c.guiBossBar, v -> c.guiBossBar = v)
                .setting("Status effects", () -> c.guiStatus, v -> c.guiStatus = v)
                .setting("Experience bar", () -> c.guiXp, v -> c.guiXp = v)
                .setting("Air bubbles", () -> c.guiAir, v -> c.guiAir = v)
                .setting("Mount health", () -> c.guiMount, v -> c.guiMount = v));
        add(new Module("Keystrokes", "WASD + mouse keys", Category.HUD,
                () -> c.keystrokes, v -> c.keystrokes = v)
                .setting("Show Keys", () -> c.keyShowKeys, v -> c.keyShowKeys = v)
                .setting("Show Mouse", () -> c.keyShowMouse, v -> c.keyShowMouse = v)
                .setting("CPS", () -> c.keyCps, v -> c.keyCps = v)
                .settingF("Key Size", () -> (double) c.keySize, v -> c.keySize = (float) v, 10, 40)
                .settingF("Gap", () -> (double) c.keyGap, v -> c.keyGap = (float) v, 0, 12)
                .settingF("Scale", () -> (double) c.keyScale, v -> c.keyScale = (float) v, 0.5, 2));
        add(new Module("Music Player", "What Spotify, YouTube or any other app is playing, with cover and keys", Category.PREVIEW,
                () -> c.musicPlayer, v -> c.musicPlayer = v)
                .setting("Album Art", () -> c.musicAlbum, v -> c.musicAlbum = v)
                .setting("Background", () -> c.musicBg, v -> c.musicBg = v)
                .setting("Progress Bar", () -> c.musicBar, v -> c.musicBar = v)
                .settingKey("Play / pause", () -> c.musicPlayKey, v -> c.musicPlayKey = v)
                .settingKey("Next song", () -> c.musicNextKey, v -> c.musicNextKey = v)
                .settingKey("Previous song", () -> c.musicPrevKey, v -> c.musicPrevKey = v));
        add(new Module("Ping", "Shows your server latency", Category.HUD,
                () -> c.pingHud, v -> c.pingHud = v)
                .setting("Shadow", () -> c.pingShadow, v -> c.pingShadow = v)
                .setting("Next to names", () -> c.nametagPing, v -> c.nametagPing = v)
                .setting("Side", () -> c.pingSide, v -> c.pingSide = v, "Left", "Right")
                .setting("Divider", () -> c.pingDivider, v -> c.pingDivider = v)
                .setting("Color by latency", () -> c.pingColorByLatency, v -> c.pingColorByLatency = v)
                .settingColor("Good color", () -> c.pingColGood, v -> c.pingColGood = v)
                .settingColor("OK color", () -> c.pingColWarn, v -> c.pingColWarn = v)
                .settingColor("High color", () -> c.pingColBad, v -> c.pingColBad = v)
                .setting("OK from (ms)", () -> c.pingWarnMs, v -> c.pingWarnMs = v, 10, 300)
                .setting("High from (ms)", () -> c.pingBadMs, v -> c.pingBadMs = v, 20, 500)
                .setting("Numbers in tab list", () -> c.pingTabNumbers, v -> c.pingTabNumbers = v));
        add(new Module("Potion HUD", "Active effect list", Category.HUD,
                () -> c.potionHud, v -> c.potionHud = v)
                .setting("Icons", () -> c.potionIcons, v -> c.potionIcons = v)
                .setting("Name", () -> c.potionName, v -> c.potionName = v)
                .setting("Level", () -> c.potionLevel, v -> c.potionLevel = v)
                .setting("Timer", () -> c.potionTimer, v -> c.potionTimer = v)
                .setting("Hide vanilla icons", () -> c.potionHideVanilla, v -> c.potionHideVanilla = v)
                .setting("Timers on vanilla icons", () -> c.potionVanillaTimers, v -> c.potionVanillaTimers = v));
        add(new Module("Saturation Overlay", "Hunger saturation on the bar", Category.HUD,
                () -> c.saturationOverlay, v -> c.saturationOverlay = v)
                .settingF("Opacity", () -> (double) c.satOpacity, v -> c.satOpacity = (float) v, 0, 100)
                .setting("Hide when full", () -> c.satHideFull, v -> c.satHideFull = v)
                .setting("Food preview", () -> c.satFoodPreview, v -> c.satFoodPreview = v)
                .setting("Food values in tooltip", () -> c.satFoodTooltip, v -> c.satFoodTooltip = v));
        add(new Module("Watermark", "Icon + name, bottom-right when HUD or a menu is open", Category.HUD,
                () -> c.watermark, v -> c.watermark = v)
                .setting("Rainbow", () -> c.watermarkRainbow, v -> c.watermarkRainbow = v)
                .setting("Background", () -> c.watermarkBg, v -> c.watermarkBg = v)
                .setting("Shadow", () -> c.watermarkShadow, v -> c.watermarkShadow = v));
        add(new Module("Arraylist", "Lists enabled modules", Category.HUD,
                () -> c.arraylist, v -> c.arraylist = v));
        add(new Module("Sprint", "Shows when you are sprinting", Category.HUD,
                () -> c.sprintHud, v -> c.sprintHud = v)
                .setting("Style", () -> c.sprintStyle, v -> c.sprintStyle = v, "Short", "Full")
                .setting("Show sprinting", () -> c.sprintShowSprint, v -> c.sprintShowSprint = v)
                .setting("Show sneaking", () -> c.sprintShowSneak, v -> c.sprintShowSneak = v)
                .setting("Show swimming", () -> c.sprintShowSwim, v -> c.sprintShowSwim = v));
        add(new Module("Totem Counter", "Counts totems in your inventory", Category.PVP,
                () -> c.totemCounter, v -> c.totemCounter = v)
                .setting("Show HUD", () -> c.totemHud, v -> c.totemHud = v)
                .setting("Own Totems", () -> c.totemOwnOnly, v -> c.totemOwnOnly = v)
                .setting("Auto color (by amount)", () -> c.totemAutoColor, v -> c.totemAutoColor = v)
                .settingColor("Good color", () -> c.totemColGood, v -> c.totemColGood = v)
                .settingColor("Warn color", () -> c.totemColWarn, v -> c.totemColWarn = v)
                .settingColor("Bad color", () -> c.totemColBad, v -> c.totemColBad = v)
                .settingAction("Reset pops", "Reset", dev.aero.client.Visuals::resetTotemPops)
                .settingKey("Reset key", () -> c.totemResetKey, v -> c.totemResetKey = v)
                .setting("Use color", () -> c.totemUseColor, v -> c.totemUseColor = v)
                .settingColor("Count color", () -> c.totemColor, v -> c.totemColor = v)
                .nestLast("Use color")
                .setting("Style", () -> c.totemStyle, v -> c.totemStyle = v, "Boxed", "Plain")
                .setting("Pops next to name", () -> c.totemPopsOnNametag, v -> c.totemPopsOnNametag = v));
        dev.aero.client.OptimizerMods.attach(all.get(all.size() - 1), dev.aero.client.OptimizerMods.TOTEM_COUNTER);
        add(new Module("Item Highlighter", "Colors PvP items and any item you pick in your inventories", Category.HUD,
                () -> c.itemHighlighter, v -> c.itemHighlighter = v)
                .settingColor("Background color", () -> c.highlightColor, v -> c.highlightColor = v)
                .setting("Opacity %", () -> c.highlightAlpha, v -> c.highlightAlpha = v, 5, 100)
                .setting("Every item", () -> c.highlightAllItems, v -> c.highlightAllItems = v)
                .settingAction("Your items and colors", "Edit", () -> {
                    var mc = net.minecraft.client.MinecraftClient.getInstance();
                    mc.setScreen(new dev.aero.client.ui.ItemHighlightScreen(mc.currentScreen));
                })
                .setting("In inventories", () -> c.highlightInventories, v -> c.highlightInventories = v)
                .setting("Totem", () -> c.highlightTotem, v -> c.highlightTotem = v)
                .setting("End crystal", () -> c.highlightCrystal, v -> c.highlightCrystal = v)
                .setting("Gapple", () -> c.highlightGapple, v -> c.highlightGapple = v)
                .setting("Pearl", () -> c.highlightPearl, v -> c.highlightPearl = v)
                .setting("Obsidian", () -> c.highlightObsidian, v -> c.highlightObsidian = v)
                .setting("XP bottle", () -> c.highlightXp, v -> c.highlightXp = v)
                .setting("Sword", () -> c.highlightSword, v -> c.highlightSword = v)
                .setting("Axe", () -> c.highlightAxe, v -> c.highlightAxe = v)
                .setting("Mace", () -> c.highlightMace, v -> c.highlightMace = v)
                .setting("Anchor", () -> c.highlightAnchor, v -> c.highlightAnchor = v)
                .setting("Shield", () -> c.highlightShield, v -> c.highlightShield = v)
                .setting("Glowstone", () -> c.highlightGlowstone, v -> c.highlightGlowstone = v)
                .setting("Web", () -> c.highlightWeb, v -> c.highlightWeb = v)
                .setting("Potion", () -> c.highlightPotion, v -> c.highlightPotion = v)
                .setting("Any enchanted", () -> c.highlightEnchanted, v -> c.highlightEnchanted = v));
        add(new Module("Chat", "Timestamps, no background and translation", Category.MISC,
                () -> c.chatTimestamps, v -> c.chatTimestamps = v)
                .setting("Mention ping", () -> c.chatMentionPing, v -> c.chatMentionPing = v)
                .setting("No BG", () -> c.noChatBg, v -> c.noChatBg = v)
                .setting("Translate chat", () -> c.chatTranslate, v -> c.chatTranslate = v).expandLast()
                .setting("Language", () -> c.chatTranslateLang, v -> c.chatTranslateLang = v, dev.aero.client.ChatTranslate.NAMES).nestLast("Translate chat")
                .settingKey("Toggle key", () -> c.chatTranslateToggleKey, v -> c.chatTranslateToggleKey = v).nestLast("Translate chat")
                .settingKey("Translate my message", () -> c.chatTranslateOwnKey, v -> c.chatTranslateOwnKey = v).nestLast("Translate chat").keyboardOnlyLast()
                .setting("My message into", () -> c.chatTranslateOwnLang, v -> c.chatTranslateOwnLang = v, dev.aero.client.ChatTranslate.NAMES).nestLast("Translate chat"));

        add(new Module("Ambience", "Sky, weather, lava, fire", Category.RENDER,
                () -> c.ambience, v -> c.ambience = v)
                .setting("Overworld Sky", () -> c.overworldSky, v -> c.overworldSky = v)
                .setting("Sky Gradient", () -> c.skyGradient, v -> c.skyGradient = v)
                .setting("Nether Sky", () -> c.netherSky, v -> c.netherSky = v)
                .setting("End Sky", () -> c.endSky, v -> c.endSky = v)
                .setting("Clouds", () -> c.ambienceClouds, v -> c.ambienceClouds = v)
                .setting("Water", () -> c.ambienceWater, v -> c.ambienceWater = v)
                .setting("Lava", () -> c.ambienceLava, v -> c.ambienceLava = v)
                .setting("Fire", () -> c.ambienceFire, v -> c.ambienceFire = v));
        add(new Module("Emotes", "Hold a key for the emote wheel", Category.PREVIEW,
                () -> c.emotes, v -> c.emotes = v));
        add(new Module("No Esc Menu", "Alt-tab without the pause menu opening, keeps you sneaking", Category.MISC,
                () -> c.noEscMenu, v -> c.noEscMenu = v));
        add(new Module("Discord RPC", "Show Aero Client on your Discord status", Category.MISC,
                () -> c.discordRpc, v -> c.discordRpc = v)
                .settingText("Client ID", () -> c.discordClientId, v -> c.discordClientId = v));
        add(new Module("Screenshot", "Capture, copy and share", Category.MISC,
                () -> c.screenshotModule, v -> c.screenshotModule = v)
                .setting("Auto copy", () -> c.screenshotAutoCopy, v -> c.screenshotAutoCopy = v));
        add(new Module("Sound Controller", "Retune or silence any sound in the game", Category.MISC,
                () -> c.soundController, v -> c.soundController = v)
                .settingText("Sounds",
                        () -> c.soundControllerFilter, v -> c.soundControllerFilter = v));

        // Fights
        add(new Module("Target HUD", "Name and distance of whoever you hit last", Category.PVP,
                () -> c.targetHud, v -> c.targetHud = v)
                .setting("Players only", () -> c.targetPlayersOnly, v -> c.targetPlayersOnly = v)
                .setting("Seconds shown", () -> c.targetSeconds, v -> c.targetSeconds = v, 1, 15));
        add(new Module("Cooldown HUD", "Seconds until pearls, shields and other items are ready again", Category.PVP,
                () -> c.cooldownHud, v -> c.cooldownHud = v));
        add(new Module("Reach Display", "Distance of your last hit", Category.PVP,
                () -> c.reachHud, v -> c.reachHud = v));
        add(new Module("Killstreak", "Kills since you last died", Category.PVP,
                () -> c.killstreakHud, v -> c.killstreakHud = v));
        add(new Module("Fight Recap", "A card after each fight: hits, combo, reach, totems and time", Category.PVP,
                () -> c.fightRecap, v -> c.fightRecap = v)
                .setting("Players only", () -> c.recapPlayersOnly, v -> c.recapPlayersOnly = v)
                .setting("Seconds shown", () -> c.recapSeconds, v -> c.recapSeconds = v, 3, 30)
                .setting("Ends after seconds without a hit", () -> c.recapEndSeconds, v -> c.recapEndSeconds = v, 4, 30)
                .settingKey("Show last fight", () -> c.recapKey, v -> c.recapKey = v));
        add(new Module("Hit Sound", "Plays a sound when you hit something", Category.PVP,
                () -> c.hitSound, v -> c.hitSound = v)
                .setting("Sound", () -> c.hitSoundType, v -> c.hitSoundType = v, "Ding", "Pop", "Bell", "Click", "Anvil")
                .settingF("Volume", () -> (double) c.hitSoundVolume, v -> c.hitSoundVolume = (float) v, 5, 100)
                .settingF("Pitch", () -> (double) c.hitSoundPitch, v -> c.hitSoundPitch = (float) v, 0.5, 2));
        add(new Module("Hit Particles", "Extra particles on everything you hit", Category.PVP,
                () -> c.hitParticles, v -> c.hitParticles = v)
                .setting("Particle", () -> c.hitParticleType, v -> c.hitParticleType = v, "Crit", "Magic", "Hearts", "Flame", "Souls", "Sparks")
                .setting("Amount", () -> c.hitParticleAmount, v -> c.hitParticleAmount = v, 1, 40));
        add(new Module("TNT Timer", "Seconds left above primed TNT", Category.PVP,
                () -> c.tntTimer, v -> c.tntTimer = v));
        add(new Module("Low Health Warning", "Colored screen edges when your health is low", Category.PVP,
                () -> c.lowHealth, v -> c.lowHealth = v)
                .setting("Hearts left", () -> c.lowHealthAt, v -> c.lowHealthAt = v, 1, 9)
                .setting("Pulse", () -> c.lowHealthPulse, v -> c.lowHealthPulse = v)
                .settingColor("Color", () -> c.lowHealthColor, v -> c.lowHealthColor = v));
        // HUD
        add(new Module("Direction HUD", "Compass strip at the top of the screen", Category.HUD,
                () -> c.directionHud, v -> c.directionHud = v));
        add(new Module("Item Counter", "How many of the held item you still carry", Category.HUD,
                () -> c.itemCounter, v -> c.itemCounter = v));
        add(new Module("Frame Monitor", "Graph of your frame times with the 1% low", Category.HUD,
                () -> c.frameMonitor, v -> c.frameMonitor = v));
        add(new Module("Smooth Hotbar", "The slot frame glides instead of jumping", Category.HUD,
                () -> c.smoothHotbar, v -> c.smoothHotbar = v));
        add(new Module("AFK Screen", "Dims the game and counts the time while you are away", Category.HUD,
                () -> c.afkScreen, v -> c.afkScreen = v)
                .setting("After minutes", () -> c.afkMinutes, v -> c.afkMinutes = v, 1, 30));
        // Visuals
        add(new Module("Custom Fog", "Your own fog color and distance", Category.RENDER,
                () -> c.customFog, v -> c.customFog = v)
                .settingColor("Color", () -> c.customFogColor, v -> c.customFogColor = v)
                .setting("Distance", () -> c.customFogDistance, v -> c.customFogDistance = v, 16, 256));
        add(new Module("Item Physics", "Dropped items lie on the ground, in any size", Category.RENDER,
                () -> c.itemPhysics, v -> c.itemPhysics = v)
                .setting("Lie flat", () -> c.itemFlat, v -> c.itemFlat = v)
                .settingF("Size", () -> (double) c.itemScale, v -> c.itemScale = (float) v, 0.3, 2.5));
        add(new Module("Loot Beams", "A beam in the rarity's color on dropped items", Category.RENDER,
                () -> c.lootBeams, v -> c.lootBeams = v)
                .setting("Common items too", () -> c.lootBeamsAll, v -> c.lootBeamsAll = v)
                .settingF("Height", () -> (double) c.lootBeamHeight, v -> c.lootBeamHeight = (float) v, 1, 8));
        add(new Module("Hide Grass", "No grass and ferns in the way", Category.RENDER,
                () -> c.hideGrass, v -> c.hideGrass = v)
                .setting("Flowers too", () -> c.hideFlowers, v -> c.hideFlowers = v));
        add(new Module("Jump Circles", "A ring on the ground when you jump", Category.RENDER,
                () -> c.jumpCircles, v -> c.jumpCircles = v)
                .settingColor("Color", () -> c.jumpCircleColor, v -> c.jumpCircleColor = v)
                .settingF("Size", () -> (double) c.jumpCircleSize, v -> c.jumpCircleSize = (float) v, 0.5, 3));
        add(new Module("Numerical Enchantments", "Sharpness 5 instead of Sharpness V", Category.RENDER,
                () -> c.enchantNumbers, v -> c.enchantNumbers = v));
        // Player
        add(new Module("Command Keys", "Send a command or message with one key", Category.PLAYER,
                () -> c.commandKeys, v -> c.commandKeys = v)
                .settingKey("Key 1", () -> c.cmdKey1, v -> c.cmdKey1 = v)
                .settingText("Command 1", () -> c.cmdText1, v -> c.cmdText1 = v)
                .settingKey("Key 2", () -> c.cmdKey2, v -> c.cmdKey2 = v)
                .settingText("Command 2", () -> c.cmdText2, v -> c.cmdText2 = v)
                .settingKey("Key 3", () -> c.cmdKey3, v -> c.cmdKey3 = v)
                .settingText("Command 3", () -> c.cmdText3, v -> c.cmdText3 = v)
                .settingKey("Key 4", () -> c.cmdKey4, v -> c.cmdKey4 = v)
                .settingText("Command 4", () -> c.cmdText4, v -> c.cmdText4 = v));
        add(new Module("Drop Guard", "Tools, armor and totems need a second press to drop", Category.PLAYER,
                () -> c.dropGuard, v -> c.dropGuard = v)
                .setting("Every item", () -> c.dropGuardAll, v -> c.dropGuardAll = v));
        add(new Module("Chat Heads", "The player's face in front of chat messages", Category.PLAYER,
                () -> c.chatHeads, v -> c.chatHeads = v));
        add(new Module("Fight Presets", "Switches on the right PvP and HUD modules for one way of fighting", Category.PVP,
                () -> c.fightPresets, v -> {
                    c.fightPresets = v;
                    FightPresets.apply(c, all);
                })
                .setting("Preset", () -> c.fightPreset, v -> {
                    c.fightPreset = v;
                    FightPresets.apply(c, all);
                }, FightPresets.names())
                .settingKey("Next preset", () -> c.fightKey, v -> c.fightKey = v)
                .settingAction("Use what is on now", "Save", () -> FightPresets.save(c, all))
                .settingAction("Aero's own choice", "Restore", () -> {
                    if (c.fightSets != null) {
                        c.fightSets.remove(c.fightPreset);
                    }
                    FightPresets.apply(c, all);
                }));
        add(new Module("Lyrics", "Synced lyrics of the song you hear, from lrclib.net (it gets artist and title)", Category.HUD,
                () -> c.lyrics, v -> c.lyrics = v)
                .setting("Next line", () -> c.lyricsNext, v -> c.lyricsNext = v)
                .setting("Earlier / later (ms)", () -> c.lyricsOffset, v -> c.lyricsOffset = v, -3000, 3000));
        add(new Module("Dynamic Lights", "Held torches, burning mobs and glowing items light up the world", Category.RENDER,
                () -> c.dynamicLights, v -> c.dynamicLights = v)
                .setting("Held items", () -> c.dynamicLightHeld, v -> c.dynamicLightHeld = v)
                .setting("Dropped items", () -> c.dynamicLightDrops, v -> c.dynamicLightDrops = v)
                .setting("Fire, TNT and mobs", () -> c.dynamicLightMobs, v -> c.dynamicLightMobs = v)
                .setting("Range", () -> c.dynamicLightRange, v -> c.dynamicLightRange = v, 4, 12)
                .setting("Updates", () -> c.dynamicLightSpeed, v -> c.dynamicLightSpeed = v, "Slow", "Normal", "Fast"));
        add(new Module("Better Grass", "Grass blocks are green on the sides too", Category.RENDER,
                () -> c.betterGrass, v -> c.betterGrass = v)
                .setting("Mode", () -> c.betterGrassMode, v -> c.betterGrassMode = v, "Connected", "All sides"));
        add(new Module("3D Skin Layers", "Hats, jackets and sleeves of skins get real depth", Category.RENDER,
                () -> c.skinLayers, v -> c.skinLayers = v)
                .setting("Depth %", () -> c.skinLayersDepth, v -> c.skinLayersDepth = v, 50, 200)
                .setting("Distance", () -> c.skinLayersDistance, v -> c.skinLayersDistance = v, 4, 48));
        add(new Module("Clips", "Saves the last seconds as a video with one key; records all the time, so it costs a few FPS", Category.MISC,
                () -> c.clips, v -> c.clips = v)
                .settingKey("Clip key", () -> c.clipKey, v -> c.clipKey = v)
                .setting("Length (seconds)", () -> c.clipSeconds, v -> c.clipSeconds = v, 15, 60)
                .setting("Quality", () -> c.clipQuality, v -> c.clipQuality = v, "720p", "1080p", "1440p")
                .setting("FPS", () -> c.clipFps, v -> c.clipFps = v, "30", "60")
                .setting("Sound", () -> c.clipSound, v -> c.clipSound = v, "Game", "Whole PC", "None")
                .setting("Spotify too", () -> dev.aero.client.clip.Clips.app("spotify.exe"), v -> dev.aero.client.clip.Clips.app("spotify.exe", v))
                .setting("Discord too", () -> dev.aero.client.clip.Clips.app("discord.exe"), v -> dev.aero.client.clip.Clips.app("discord.exe", v))
                .settingAction("Other programs", "Choose", () -> {
                    var mc = net.minecraft.client.MinecraftClient.getInstance();
                    mc.setScreen(new dev.aero.client.ui.ClipScreen(mc.currentScreen).sound());
                })
                .settingKey("Library key", () -> c.clipLibraryKey, v -> c.clipLibraryKey = v)
                .settingAction("Library", "Open", () -> {
                    var mc = net.minecraft.client.MinecraftClient.getInstance();
                    mc.setScreen(new dev.aero.client.ui.ClipScreen(mc.currentScreen));
                }));
        add(new Module("Browser", "Websites inside the game, runs on the Edge or Chrome of this PC", Category.MISC,
                () -> c.browser, v -> c.browser = v)
                .settingKey("Open key", () -> c.browserKey, v -> c.browserKey = v)
                .settingText("Start page", () -> c.browserHome, v -> c.browserHome = v)
                .setting("Keep playing when closed", () -> c.browserKeep, v -> {
                    c.browserKeep = v;
                    if (!v) {
                        dev.aero.client.Browser.stopSoon();
                    }
                })
                .settingAction("Open it now", "Open", () -> {
                    var mc = net.minecraft.client.MinecraftClient.getInstance();
                    mc.setScreen(new dev.aero.client.ui.BrowserScreen(mc.currentScreen));
                }));
    }

    private void add(Module module) {
        all.add(module);
    }

    public List<Module> of(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module module : all) {
            if (module.category == category) {
                out.add(module);
            }
        }
        return out;
    }

    public int menuCount() {
        int n = 0;
        for (Module module : all) {
            if (module.category.inSidebar()) {
                n++;
            }
        }
        return n;
    }

    public int count(Category category) {
        int n = 0;
        for (Module module : all) {
            if (module.category == category) {
                n++;
            }
        }
        return n;
    }

    public List<Module> enabled() {
        List<Module> out = new ArrayList<>();
        enabledInto(out);
        return out;
    }

    public void enabledInto(List<Module> out) {
        out.clear();
        for (Module module : all) {
            if (module.enabled()) {
                out.add(module);
            }
        }
    }

    /** What FPS Boost turns on when there is nothing to bring back: cuts you hardly notice. */
    private static final java.util.Set<String> FPS_DEFAULT = java.util.Set.of("Unlock frame rate on start", "Limit particles",
            "No ambient particles", "No shadows", "Hide far XP orbs", "Skip screen overlays", "Skip toasts");

    private static boolean anySwitch(Module m) {
        for (Module.Setting s : m.settings) {
            if (s.kind == Module.Setting.Kind.BOOL && s.boolGet.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    /** Off: remembers which switches were on and turns them all off. On: brings them back. */
    private static void setSwitches(ClientConfig c, Module m, boolean on) {
        if (on == anySwitch(m)) {
            return;
        }
        java.util.Set<String> saved = new java.util.HashSet<>();
        java.util.Set<String> back = c.fpsSaved == null || c.fpsSaved.isEmpty() ? FPS_DEFAULT : c.fpsSaved;
        for (Module.Setting s : m.settings) {
            if (s.kind != Module.Setting.Kind.BOOL) {
                continue;
            }
            if (on) {
                s.boolSet.accept(back.contains(s.name));
            } else if (s.boolGet.getAsBoolean()) {
                saved.add(s.name);
                s.boolSet.accept(false);
            }
        }
        if (!on) {
            c.fpsSaved = saved;
        }
    }

    private static void uiBoost(ClientConfig c, boolean overlays, boolean toasts) {
        c.uiBoostOverlays = overlays;
        c.uiBoostToasts = toasts;
        c.uiBoost = overlays || toasts;
    }
}
