package dev.aero.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.aero.client.module.Module;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class ClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** Bump this whenever defaults change in a way that should override an old saved config on disk. */
    private static final int CURRENT_VERSION = 3;

    public int configVersion = CURRENT_VERSION;

    public boolean fpsHud = false;
    public boolean pingHud = false;
    public boolean cpsHud = false;
    public boolean coordsHud = false;
    public boolean potionHud = true;
    public boolean comboHud = false;
    public boolean keystrokes = false;
    public boolean armorHud = false;
    public boolean watermark = false;
    public boolean arraylist = false;

    public boolean particleLimiter = false;
    public int maxParticles = 80;
    public boolean entityDistance = false;
    public int entityRange = 48;
    public boolean noWeather = false;
    public boolean noFog = false;
    public boolean unfocusedCpu = false;
    public boolean noEscMenu = false;
    public int unfocusedFps = 15;
    public boolean hideArmorStands = false;
    public boolean itemLimiter = false;

    public boolean fullbright = false;
    public boolean noHurtcam = false;
    public boolean lowFire = false;
    public boolean noVignette = false;
    public boolean uiBoost = true;
    public boolean uiBoostOverlays = true;
    public boolean uiBoostToasts = true;
    public boolean hideScoreboard = false;
    public boolean cleanWater = false;

    public boolean toggleSprint = false;
    public boolean customCrosshair = false;
    public boolean crosshairAddons = false;
    public boolean damageTint = false;
    public boolean shieldTweaks = false;
    public boolean crossbowTweaks = false;
    public boolean guiTweaks = false;
    public boolean musicPlayer = false;
    public boolean saturationOverlay = false;
    public boolean skyGradient = false;
    public boolean netherSky = false;
    public int netherColor = -10551296;
    public boolean endSky = false;
    public int endColor = -15198172;
    public boolean cloudsOff = false;

    public boolean hideArmor = false;
    public boolean hideArmorSelf = true;
    public boolean hideArmorOthers = true;
    public boolean hideHelmet = false;
    public boolean hideChestplate = false;
    public boolean hideLeggings = false;
    public boolean hideBoots = false;
    public boolean cleanView = false;
    public boolean cleanArrows = true;
    public boolean hideFireOverlay = true;
    public boolean cleanPotionSwirls = false;
    public boolean cleanSprintDust = false;
    public boolean hideHands = false;
    public boolean noSwing = false;
    public boolean handTweaks = false;
    public String handStyle = "Normal";
    public float handSpeed = 1.0f;
    public boolean handRestart = false;
    public float customX = 0.56f;
    public float customY = -0.32f;
    public float customZ = -0.72f;
    public float customPitch = 0f;
    public float customYaw = 0f;
    public float customRoll = 0f;
    public float swingPitch = -60f;
    public float swingYaw = 0f;
    public float swingRoll = 0f;
    public float mainX = 0f;
    public float mainY = 0f;
    public float mainZ = 0f;
    public float mainPitch = 0f;
    public float mainYaw = 0f;
    public float mainRoll = 0f;
    public float mainScale = 1.0f;
    public float offX = 0f;
    public float offY = 0f;
    public float offZ = 0f;
    public float offPitch = 0f;
    public float offYaw = 0f;
    public float offRoll = 0f;
    public float offScale = 1.0f;
    public int handX = 0;
    public int handY = 0;
    public int handZ = 0;
    public int handScale = 100;
    public boolean nametags = false;
    public float nametagScale = 1.0f;
    public boolean nametagPing = false;
    public String pingSide = "Right";
    public boolean pingDivider = false;
    public boolean ownNametag = false;
    public boolean nametagBadge = true;
    public boolean timeChanger = false;
    public String timePreset = "Day";
    public int timeHour = 12;
    public float customTicks = 6000f;
    public boolean weatherChanger = false;
    public String weatherMode = "Clear";
    public boolean weatherClear = true;
    public boolean zoom = false;
    public int zoomKey = 67;
    public boolean zoomToggle = false;
    public float zoomInitial = 4.0f;
    public float zoomInTime = 1.0f;
    public float zoomOutTime = 0.5f;
    public boolean zoomScroll = true;
    public float zoomSteps = 10f;
    public float zoomPerStep = 150f;
    public float zoomSmooth = 70f;
    public boolean zoomHands = true;
    public int zoomFov = 30;
    public boolean chatTimestamps = false;
    public boolean chatMentionPing = true;
    public boolean hideInvModel = false;
    public boolean hideInvTransparent = false;
    public boolean totemCounter = false;
    public boolean totemAutoColor = true;
    public int totemResetKey = 291;
    public boolean totemHud = true;
    public boolean totemOwnOnly = true;
    public boolean totemUseColor = true;
    public int totemColor = -6267649;
    public String totemStyle = "Boxed";
    public boolean totemPopsOnNametag = true;
    public boolean totemTweaks = false;
    public float totemSize = 1.0f;
    public float totemOpacity = 100f;
    public boolean totemNoEquip = false;
    public float totemPopSize = 1.0f;
    public float totemPopDuration = 40f;
    public boolean totemPopCentre = false;
    public float totemPopOpacity = 100f;
    public boolean totemPopNoParticles = false;
    public float totemPopParticleCount = 1.0f;
    public boolean sprintHud = false;
    public String sprintStyle = "Short";
    public boolean sprintShowSprint = true;
    public boolean sprintShowSneak = false;
    public boolean sprintShowSwim = true;
    public boolean alwaysSprint = false;
    public boolean itemHighlighter = false;
    public boolean highlightInventories = true;
    public boolean highlightTotem = true;
    public boolean highlightCrystal = true;
    public boolean highlightGapple = true;
    public boolean highlightPearl = true;
    public boolean highlightObsidian = true;
    public boolean highlightXp = true;
    public boolean highlightShield = false;
    public boolean highlightSword = true;
    public boolean highlightAxe = true;
    public boolean highlightMace = true;
    public boolean highlightAnchor = true;
    public boolean highlightGlowstone = false;
    public boolean highlightWeb = false;
    public boolean highlightPotion = false;
    public boolean highlightEnchanted = false;
    public int highlightColor = 0xFF4F8EFF;
    public int highlightAlpha = 45;
    public boolean highlightAllItems = false;
    public String highlightCustom = "";
    public String itemHighlighterFilter = "";
    public boolean ambience = false;
    public boolean overworldSky = false;
    public int skyColor = -8869889;
    public int gradientColor = -4138753;
    public boolean ambienceClouds = false;
    public int cloudColor = -1;
    public boolean ambienceWater = false;
    public int waterColor = -12618012;
    public boolean ambienceLava = false;
    public int lavaColor = -42496;
    public boolean ambienceFire = false;
    public int fireColor = -33024;
    public float brightness = 10.0f;
    public boolean damageTintChroma = false;
    /** Damage Tint: only the armor flashes (skin keeps no flash); off = skin and armor both flash. */
    public boolean damageTintArmorOnly = true;
    /** Fullbright: "Gamma" (brightness boost) or "Night vision"; fade in/out instead of snapping. */
    public String fullbrightMode = "Gamma";
    /** Saturation Overlay (AppleSkin-style): flashing preview of what held food restores, food values in tooltips. */
    public boolean satFoodPreview = true;
    public boolean satFoodTooltip = true;
    /** Toggle Sprint: sneak toggles too (vanilla toggle option under the hood). */
    public boolean toggleSneak = false;
    /** Potion HUD: remaining time under the vanilla effect icons (top right). */
    public boolean potionVanillaTimers = true;
    /** Ping: latency as a colored number in the tab list instead of bars. */
    public boolean pingTabNumbers = true;
    /** Armor HUD: also the held item; durability percent on damaged items everywhere. */
    public boolean armorHeldItem = true;
    public boolean durabilityOnItems = false;
    /** Freelook: hold a key to look around your character in third person without turning. */
    public boolean freelook = false;
    public int freelookKey = 342; // Left Alt
    public boolean freelookToggle = false;
    /** Unfocused CPU: also mute the game while the window is in the background. */
    public boolean unfocusedMute = false;
    public boolean fullbrightFade = true;
    /** GUI Tweaks: darkening behind container screens and tooltip background, 0-100 %. */
    public float guiContainerOpacity = 100f;
    public float guiTooltipOpacity = 100f;
    public float damageTintSpeed = 0.25f;
    public int damageTintColor = 1308557312;
    public boolean crosshairHover = true;
    public int crosshairHoverColor = -44976;
    public float crosshairHoverRange = 6.0f;
    public int crosshairArm = 5;
    public int crosshairGap = 2;
    public int crosshairColor = 0xFFF6F2FF;
    public boolean crosshairUseDrawing = false;
    public String crosshairPixels = "";
    public String crosshairStyle = "Cross";
    public float crosshairThickness = 1f;
    public boolean crosshairOutline = true;
    public int crosshairOutlineColor = 0xCC120E1A;
    public boolean crosshairDot = false;
    public int crosshairDotColor = 0xFFF6F2FF;
    public boolean crosshairRainbow = false;
    public float crosshairRainbowSpeed = 1f;
    public boolean crosshairDynamicAttack = false;
    public boolean crosshairThirdPerson = false;
    public boolean crosshairWhenHidden = false;
    public boolean crosshairHighlightHostiles = false;
    public int crosshairHostileColor = 0xFFE05555;
    public boolean crosshairHighlightPassives = false;
    public int crosshairPassiveColor = 0xFF4CD964;
    public boolean crosshairCooldown = false;
    public int crosshairCooldownColor = 0x88FFFFFF;
    public boolean addonElytra = true;
    public boolean addonEntity = false;
    public boolean addonEntityShowAll = false;
    public String addonEntityList = "";
    public boolean addonShield = false;
    public boolean addonShieldFactorDelay = true;
    public boolean addonEnvBlend = true;
    public boolean addonThirdPerson = false;
    public int addonGap = 3;
    public boolean addonHitmarkerToggleOnAttack = true;
    public boolean addonHitmarkerStopOnAnimEnd = true;
    public int addonHitmarkerDuration = 6;
    public boolean addonShieldBreakStopOnAnimEnd = true;
    public int addonShieldBreakDuration = 6;
    public boolean crossbowInInv = true;
    public boolean crossbowInHotbar = false;
    public float crossbowOpacity = 10f;
    public int crossbowArrowColor = -1183753;
    public boolean shieldReady = true;
    public int shieldReadyColor = 0xFF4CD964;
    public boolean shieldBlocking = false;
    public int shieldBlockingColor = -4745994;
    public boolean shieldDisabled = true;
    public int shieldDisabledColor = 0xFFE05555;
    public float shieldOpacity = 100f;
    public boolean shieldOwnOnly = false;
    public boolean shieldFixAnim = true;
    public boolean potionIcons = true;
    public boolean potionName = true;
    public boolean potionLevel = true;
    public boolean potionTimer = true;
    public boolean potionHideVanilla = true;
    public boolean armorDurabilityColor = true;
    public String armorLayout = "Horizontal";
    public String armorDurabilityStyle = "Bars";
    public boolean armorBreakWarning = true;
    public float satOpacity = 85f;
    public boolean satHideFull = false;
    public int satColor = -469926;
    public boolean guiHudTweaks = true;
    public boolean guiNoItemName = false;
    public boolean guiHideSelector = false;
    public boolean guiHideActionBar = false;
    public boolean guiInventoryTweaks = true;
    public float guiInventoryScale = 1.0f;
    public float escHudScale = 1.0f;
    /** Esc menu offset from the screen center, in scaled pixels (positive = lower). */
    public int escMenuOffsetY = 40;
    public boolean guiHotbar = true;
    public boolean guiHealth = true;
    public boolean guiArmor = true;
    public boolean guiHunger = true;
    public boolean guiScoreboard = true;
    public boolean guiChat = true;
    public boolean guiBossBar = true;
    public boolean guiStatus = true;
    public boolean guiXp = true;
    public boolean guiAir = true;
    public boolean guiMount = true;
    public String watermarkText = "Aero";
    public String watermarkSubtitle = "";
    public boolean watermarkRainbow = false;
    public boolean watermarkBg = true;
    public boolean watermarkShadow = true;
    public boolean keyShowKeys = true;
    public boolean keyShowMouse = true;
    public boolean keyCps = true;
    public float keySize = 20f;
    public float keyGap = 0f;
    public float keyScale = 0.9f;
    public int fpsX = 4;
    public int fpsY = 4;
    public int pingX = 4;
    public int pingY = 28;
    public int coordsX = 4;
    public int coordsY = 16;
    public int potionX = 4;
    public int potionY = 44;
    public int sprintX = 4;
    public int sprintY = 40;
    public int watermarkX = 4;
    public int watermarkY = 30;
    public int totemX = 0;
    public int totemY = 0;
    public int armorHudX = 600;
    public int armorHudY = 649;
    public int keystrokesX = 8;
    public int keystrokesY = 8;
    public int musicX = 4;
    public int musicY = 40;
    public boolean musicAlbum = true;
    public boolean musicBg = true;
    public boolean musicBar = true;
    public int panelAccent = -4745994;
    public boolean panelShadow = true;
    public String panelStyle = "Glass";
    // Coordinates/FPS/Ping each show their own "Shadow" checkbox in the ClickGUI -
    // used to all read/write panelShadow, so toggling one silently flipped the other two.
    public boolean coordsShadow = true;
    public boolean fpsShadow = true;
    public boolean pingShadow = true;

    public String equippedCape = "none";
    public String equippedWings = "none";
    public String equippedHead = "none";
    public String equippedFace = "none";
    public String equippedTrail = "none";
    public String equippedPet = "none";
    public String equippedEmote = "wave";
    public String equippedTag = "none";
    public String equippedBadge = "none";
    public String equippedKillEffect = "none";
    public String equippedMace = "none";
    public boolean showOthersCosmetics = true;
    public int uiAccent = 0xFF7AA7E0;
    /** Aero server (Cloudflare Worker) base URL; empty = use the public GitHub user list only. */
    public String apiBase = "https://aero.gamekni9ht.workers.dev";
    /** Send equipped cosmetics to the Aero server so other players see them. */
    public boolean shareProfile = true;
    public boolean vanillaUi = true;
    /** Esc menu and the options behind it keep Minecraft's own buttons and sliders, even with vanillaUi on. */
    public boolean vanillaGameMenu = false;
    /** Esc opens the Aero pause menu; off = the vanilla game menu. */
    public boolean aeroTitleScreen = true;
    /** Menu panels and cards, % opaque (the rest shows the blurred game). Renamed from menuOpacity so the lower default reaches existing configs. */
    public float menuGlass = 30f;
    /** Settings page: menu theme (see ui/Themes), second accent color for gradient accents (0 = solid), menu size. */
    public String uiTheme = "Rainy";
    public int uiAccent2 = 0;
    public String menuSize = "Normal";
    /** Animated effects behind the menu's glass (ui/MenuEffects): all of them, then one switch each. */
    public boolean menuEffects = true;
    public boolean menuEffectsTitle = true;
    public boolean menuRain = true;
    public boolean menuSnow = false;
    public boolean menuStars = false;
    public boolean menuAurora = false;
    public boolean menuEmbers = false;
    public boolean menuPetals = false;
    public boolean menuFireflies = false;
    public boolean menuBubbles = false;
    public boolean menuCode = false;
    /** Names of the modules starred in the menu. */
    public java.util.List<String> favorites = new java.util.ArrayList<>();
    public boolean notifyFriendOnline = true;
    public boolean notifySound = true;
    public int totemColGood = 0xFF55FF55;
    public int totemColWarn = 0xFFFFA030;
    public int totemColBad = 0xFFFF5555;
    public boolean pingColorByLatency = true;
    public int pingColGood = 0xFF55FF55;
    public int pingColWarn = 0xFFFFA030;
    public int pingColBad = 0xFFFF5555;
    public int pingWarnMs = 80;
    public int pingBadMs = 150;
    public boolean badgeEnabled = true;
    public String badgeMode = "All clients";
    public boolean badgeNametag = true;
    public boolean badgeTab = true;
    public boolean badgeChat = true;
    public float nametagYOffset = 0f;
    public boolean autoMaxFps = true;
    /** Shape style of the menu's buttons, switches and sliders: "Pixel" or "Smooth". */
    public String buttonStyle = "Pixel";
    public java.util.Map<String, Integer> cosmeticVariant = new java.util.HashMap<>();

    /** Switches that were on when FPS Boost was last turned off, so turning it on brings them back. */
    public java.util.Set<String> fpsSaved = new java.util.HashSet<>();

    // Modules drawn by ExtraHud; hudPos holds the dragged positions by Widget name.
    public java.util.Map<String, int[]> hudPos = new java.util.HashMap<>();
    public boolean targetHud = false;
    public boolean targetPlayersOnly = false;
    public int targetSeconds = 4;
    public boolean cooldownHud = false;
    public boolean reachHud = false;
    public boolean killstreakHud = false;
    public boolean fightRecap = true;
    public boolean recapPlayersOnly = true;
    public int recapSeconds = 8;
    public int recapEndSeconds = 10;
    public int recapKey = -1;
    public boolean directionHud = false;
    public boolean itemCounter = false;
    public boolean frameMonitor = false;
    public boolean lowHealth = false;
    public int lowHealthAt = 3;
    public boolean lowHealthPulse = true;
    public int lowHealthColor = 0xFFFF2020;
    public boolean afkScreen = false;
    public int afkMinutes = 3;

    public boolean tntTimer = false;
    public boolean hitSound = false;
    public String hitSoundType = "Ding";
    public float hitSoundVolume = 60f;
    public float hitSoundPitch = 1f;
    public boolean hitParticles = false;
    public String hitParticleType = "Crit";
    public int hitParticleAmount = 10;
    public boolean smoothHotbar = false;
    public boolean customFog = false;
    public int customFogColor = 0xFF8FB4E0;
    public int customFogDistance = 96;
    public boolean itemPhysics = false;
    public boolean itemFlat = true;
    public float itemScale = 1f;
    public boolean lootBeams = false;
    public boolean lootBeamsAll = false;
    public float lootBeamHeight = 3f;
    public boolean hideGrass = false;
    public boolean hideFlowers = false;
    public boolean jumpCircles = false;
    public int jumpCircleColor = 0xFF4F8EFF;
    public float jumpCircleSize = 1.2f;
    public boolean enchantNumbers = false;
    public boolean dropGuard = false;
    public boolean dropGuardAll = false;
    public boolean chatHeads = false;
    // Fight Presets: fightOn = what the running preset switched on, fightSets = presets the player changed.
    public boolean fightPresets = false;
    public String fightPreset = "Sword";
    public int fightKey = -1;
    public java.util.List<String> fightOn = new java.util.ArrayList<>();
    public java.util.Map<String, java.util.List<String>> fightSets = new java.util.HashMap<>();
    public boolean dynamicLights = false;
    public boolean dynamicLightHeld = true;
    public boolean dynamicLightDrops = true;
    public boolean dynamicLightMobs = true;
    public int dynamicLightRange = 9;
    public String dynamicLightSpeed = "Normal";
    public boolean betterGrass = false;
    public String betterGrassMode = "Connected";
    public boolean skinLayers = false;
    public int skinLayersDepth = 100;
    public int skinLayersDistance = 16;
    public boolean lyrics = false;
    public boolean lyricsNext = true;
    public int lyricsOffset = 0;
    public int musicPlayKey = -1;
    public int musicNextKey = -1;
    public int musicPrevKey = -1;
    public boolean browser = false;
    public int browserKey = -1;
    public String browserHome = "https://www.google.com";
    public boolean browserKeep = false;
    public boolean clips = false;
    public int clipKey = org.lwjgl.glfw.GLFW.GLFW_KEY_F9;
    public int clipLibraryKey = -1;
    public int clipSeconds = 30;
    public String clipQuality = "1080p";
    public String clipFps = "60";
    /** "Game" (with clipApps), "Whole PC" or "None". */
    public String clipSound = "Game";
    /** Other programs to hear, like "spotify.exe". */
    public java.util.List<String> clipApps = new java.util.ArrayList<>();
    public float clipVolume = 0.8f;

    public boolean commandKeys = false;
    public int cmdKey1 = -1;
    public int cmdKey2 = -1;
    public int cmdKey3 = -1;
    public int cmdKey4 = -1;
    public String cmdText1 = "/spawn";
    public String cmdText2 = "/home";
    public String cmdText3 = "/tpaccept";
    public String cmdText4 = "";

    /** FPS Boost "No ambient particles" (drips, ash, spores, bubbles, campfire smoke). */
    public boolean fpsBoost = false;
    public boolean noShadows = false;
    public boolean noGlint = false;
    public boolean noBeacons = false;
    public boolean hideFrames = false;
    public boolean hideFalling = false;
    public boolean fastHud = false;
    public boolean noBobbing = false;
    public boolean noChatBg = false;
    public boolean hideBossBar = false;
    public boolean noLightning = false;
    public boolean noExplosions = false;
    public boolean noFireworks = false;
    public boolean hideXpOrbs = false;
    public boolean soundCut = false;
    public boolean hideDroppedItems = false;
    public boolean hideTnt = false;
    public boolean hideProjectiles = false;
    public boolean hidePassiveMobs = false;
    public boolean hideTileEntities = false;
    /** Aggressive Culling: skip entities and block entities hidden behind solid blocks. */
    public boolean aggressiveCulling = false;
    /** Ping Boost: low-delay socket and a high-priority network thread (see ClientConnectionMixin). */
    public boolean pingBoost = false;
    public boolean cullBlockEntities = true;
    public boolean cullKeepPlayers = true;
    public int cullMinDistance = 8;
    public boolean hideSky = false;
    public boolean hideStars = false;
    public boolean noBreakParticles = false;
    public boolean noPotionParticles = false;
    public boolean hideEnchantParticles = false;
    public boolean fastGraphics = false;

    public Map<String, Module.ModuleStyle> moduleStyles = new HashMap<>();

    public boolean blockOverlay = false;
    public boolean blockOverlayOutline = true;
    public boolean blockOverlayFaces = true;
    public boolean blockOverlayThroughWalls = false;
    public int blockOverlayColor = -6740657;

    public boolean cobwebTweaks = false;
    public float cobwebOpacity = 35f;
    public int cobwebColor = -1;

    public boolean customEndCrystals = false;
    public String crystalMode = "Default";
    public float crystalScale = 1.0f;
    public float crystalRotationSpeed = 1.0f;
    public float crystalBounceHeight = 1.0f;
    public float crystalBounceSpeed = 1.0f;
    public float crystalHeightOffset = 0f;
    public float crystalOpacity = 100f;

    public boolean deathAnimation = false;
    public String deathAnimationEntities = "player";
    public float deathTime = 22f;
    public float deathOverlayTime = 22f;
    public float deathOpacity = 100f;

    public boolean renderDistanceOverride = false;
    public int renderDistanceValue = 8;
    public int renderDistancePrev = -1;

    public boolean hideOtherPlayers = false;

    public boolean crystalOptimizer = false;
    public boolean crystalOptimizerParticles = true;
    public boolean crystalOptimizerSound = true;
    public boolean crystalZeroDelay = true;
    public boolean crystalOptimizerRange = false;
    public int crystalOptimizerRangeValue = 24;

    public boolean anchorOptimizer = false;
    public boolean anchorOptimizerSwing = true;
    public boolean anchorOptimizerParticles = true;
    public boolean anchorOptimizerSound = true;

    public boolean pearlOptimizer = false;
    public boolean pearlOptimizerSwing = true;
    public boolean pearlOptimizerParticles = true;

    public boolean shieldOptimizer = false;
    public boolean shieldOptimizerInstant = true;
    public boolean shieldOptimizerSound = true;

    public boolean crossbowOptimizer = false;
    public boolean crossbowOptimizerSwing = true;
    public boolean crossbowOptimizerParticles = true;

    public boolean hitboxes = false;
    public boolean hitboxPlayers = false;
    public boolean hitboxEndCrystals = true;
    public boolean hitboxPearls = true;
    public boolean hitboxArrows = false;
    public boolean hitboxEntities = false;
    public boolean hitboxTeams = false;
    public int hitboxColor = -1;

    public boolean motionBlur = false;
    public int motionBlurAmount = 50;
    public boolean colorSaturation = false;
    public boolean shulkerTooltips = false;
    public boolean shulkerTooltipsShift = false;
    public boolean shulkerTooltipsEmptySlots = true;
    public boolean shulkerTooltipsHideList = true;
    public boolean conflictsIgnored = false;
    /** Off = vanilla loading screen. Renamed from customLoadingScreen (was on by default) so existing configs get vanilla back. */
    public boolean aeroLoadingScreen = false;
    public boolean skyChanger = false;
    public String skyPreset = "Sunset";
    public int skyChangerColor = 0xFF7FB2FF;
    public int skyChangerHorizon = 0xFFFF8A4D;
    public int skyBrightness = 100;
    public boolean skyStars = false;
    public boolean skyGlowAlways = false;
    public boolean skyFogMatch = true;
    public int colorSaturationAmount = 150;
    public String motionBlurStyle = "Blur";
    public String motionBlurStrength = "Medium";

    public boolean nostalgia = false;
    public boolean nostalgiaOldCrystals = false;
    public boolean nostalgiaOldLighting = false;
    public boolean nostalgiaOldGlint = false;
    public boolean nostalgiaOldHurtCamera = false;
    public boolean nostalgiaPotionGlint = false;
    public boolean nostalgiaOldPotions = false;
    public boolean nostalgiaOldWalk = false;

    public boolean popChams = false;
    public boolean popChamsShowOwn = false;
    public boolean popChamsFadeOverTime = true;
    public boolean popChamsDisperse = false;
    public boolean popChamsFilledModel = true;
    public boolean popChamsWireframe = true;

    public boolean renders = false;
    public String rendersHandShader = "None";
    public boolean rendersPlayersGlow = false;
    public boolean rendersEndCrystalsGlow = false;
    public float crystalGlowStrength = 60f;
    public int crystalGlowColor = 0xFFFF6BFF;
    public float popChamsSeconds = 1.4f;
    public int popChamsColor = 0xFF4F8EFF;

    public boolean tierTagger = false;
    public String tierList = "Mctiers";
    public String tierGamemode = "vanilla";
    public String tierSide = "Left";
    public boolean tierGamemodeIcon = true;
    public boolean tierShowOwn = true;
    public boolean tierShowChat = true;
    public boolean tierShowTab = true;

    public boolean transparentPlayers = false;
    public float transparentBodyOpacity = 55f;
    public float transparentArmorOpacity = 100f;
    public boolean transparentSelf = false;
    public boolean transparentOnlyDamaged = false;

    public boolean autoText = false;
    public String autoTextMessage = "gg";
    public float autoTextDelayTicks = 2f;
    public String autoTextPresets = "gg=gg; ez=ez; gf=good fight; wp=well played";
    public float autoTextCooldown = 3f;
    public float autoTextKillRange = 24f;
    public String autoTextChatTrigger = "";

    public boolean emotes = false;

    public boolean discordRpc = false;
    public String discordClientId = "";

    public boolean optimizersModule = false;

    public boolean addonShieldBreak = false;
    public boolean addonHitmarker = false;

    /** Per-entry preference for each detected companion mod row shown in the Optimizers module. */
    public Map<String, Boolean> optimizerEnabled = new HashMap<>();

    public boolean screenshotModule = false;
    public boolean screenshotAutoCopy = false;

    public boolean soundController = false;
    public String soundControllerFilter = "";

    /** HUD editor: elements locked in place (L). Hiding (H) switches the element itself off. */
    public java.util.Set<String> hudLocked = new java.util.HashSet<>();
    /** Title screen background: Panorama (vanilla), Polar, Glacier, Dusk or Mono. */
    public String titleSky = "Polar";

    /** Chat translation: a translated line under other players' messages. */
    public boolean chatTranslate = false;
    public String chatTranslateLang = "English";
    /** Key that switches translating incoming messages on/off (-1 = none). */
    public int chatTranslateToggleKey = -1;
    /** Key in the chat box that translates your own message before sending. */
    public int chatTranslateOwnKey = 297; // F8
    public String chatTranslateOwnLang = "English";

    public static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("aero-client.json");
    }

    public static Path profilesDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("aero-client-profiles");
    }

    public static java.util.List<String> listProfiles() {
        java.util.List<String> names = new java.util.ArrayList<>();
        try {
            Path dir = profilesDir();
            if (Files.isDirectory(dir)) {
                try (var stream = Files.list(dir)) {
                    stream.filter(p -> p.toString().endsWith(".json"))
                            .forEach(p -> {
                                String n = p.getFileName().toString();
                                names.add(n.substring(0, n.length() - 5));
                            });
                }
            }
        } catch (IOException ignored) {
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public void saveAsProfile(String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        String safe = name.trim().replaceAll("[^A-Za-z0-9 _-]", "");
        if (safe.isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(profilesDir());
            Files.writeString(profilesDir().resolve(safe + ".json"), GSON.toJson(this));
        } catch (IOException ignored) {
        }
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    /** This config for sharing as a public preset, without anything personal in it. */
    public String publicJson() {
        ClientConfig copy = GSON.fromJson(GSON.toJson(this), ClientConfig.class);
        copy.apiBase = "";
        copy.discordClientId = "";
        copy.autoTextMessage = "gg";
        copy.autoTextChatTrigger = "";
        copy.cmdText1 = copy.cmdText2 = copy.cmdText3 = copy.cmdText4 = "";
        copy.soundControllerFilter = "";
        copy.browserHome = "https://www.google.com";
        copy.equippedCape = "none";
        copy.equippedBadge = "none";
        return new Gson().toJson(copy);
    }

    /**
     * A shared (public) preset applied on top of this config. Things that belong to this player and
     * this install are kept: server URL, profile sharing, Discord ID, owned/equipped cosmetics, HUD locks.
     */
    public ClientConfig withPublicPreset(String json) {
        ClientConfig cfg = GSON.fromJson(json, ClientConfig.class);
        if (cfg == null) {
            return null;
        }
        cfg.takePersonal(this);
        cfg.commandKeys = commandKeys;
        cfg.cmdKey1 = cmdKey1;
        cfg.cmdKey2 = cmdKey2;
        cfg.cmdKey3 = cmdKey3;
        cfg.cmdKey4 = cmdKey4;
        cfg.cmdText1 = cmdText1; // never run commands somebody else wrote
        cfg.cmdText2 = cmdText2;
        cfg.cmdText3 = cmdText3;
        cfg.cmdText4 = cmdText4;
        cfg.browser = browser;
        cfg.browserKey = browserKey;
        cfg.browserHome = browserHome; // never open a page somebody else chose
        cfg.browserKeep = browserKeep;
        if (cfg.hudPos == null) {
            cfg.hudPos = new HashMap<>();
        }
        if (cfg.moduleStyles == null) {
            cfg.moduleStyles = new HashMap<>();
        }
        if (cfg.optimizerEnabled == null) {
            cfg.optimizerEnabled = new HashMap<>();
        }
        if (cfg.hudLocked == null) {
            cfg.hudLocked = new java.util.HashSet<>();
        }
        cfg.configVersion = CURRENT_VERSION;
        return cfg;
    }

    /** Takes over what belongs to the player and this install, whichever setup is loaded. */
    public void takePersonal(ClientConfig from) {
        apiBase = from.apiBase;
        shareProfile = from.shareProfile;
        discordClientId = from.discordClientId;
        discordRpc = from.discordRpc;
        equippedCape = from.equippedCape;
        equippedWings = from.equippedWings;
        equippedHead = from.equippedHead;
        equippedFace = from.equippedFace;
        equippedTrail = from.equippedTrail;
        equippedPet = from.equippedPet;
        equippedEmote = from.equippedEmote;
        equippedTag = from.equippedTag;
        equippedBadge = from.equippedBadge;
        equippedKillEffect = from.equippedKillEffect;
        equippedMace = from.equippedMace;
        cosmeticVariant = from.cosmeticVariant;
        conflictsIgnored = from.conflictsIgnored;
        clips = from.clips; // nobody else's setup decides what gets recorded
        clipKey = from.clipKey;
        clipLibraryKey = from.clipLibraryKey;
        clipSeconds = from.clipSeconds;
        clipQuality = from.clipQuality;
        clipFps = from.clipFps;
        clipSound = from.clipSound;
        clipApps = from.clipApps;
        clipVolume = from.clipVolume;
    }

    public static ClientConfig loadProfile(String name) {
        return read(profilesDir().resolve(name + ".json"));
    }

    /** A saved setup from its file, or null when it is missing or broken. */
    public static ClientConfig read(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                ClientConfig cfg = GSON.fromJson(Files.readString(file), ClientConfig.class);
                if (cfg != null) {
                    if (cfg.moduleStyles == null) {
                        cfg.moduleStyles = new HashMap<>();
                    }
                    if (cfg.optimizerEnabled == null) {
                        cfg.optimizerEnabled = new HashMap<>();
                    }
                    cfg.configVersion = CURRENT_VERSION;
                    return cfg;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static void deleteProfile(String name) {
        try {
            Files.deleteIfExists(profilesDir().resolve(name + ".json"));
        } catch (IOException ignored) {
        }
    }

    public static ClientConfig load() {
        Path file = path();
        if (Files.isRegularFile(file)) {
            try {
                String text = Files.readString(file);
                // Check the raw JSON (not the deserialized object) for the version marker - a
                // missing/older configVersion means this file predates a defaults change and must
                // be discarded, since Gson would otherwise silently keep old saved "true" values
                // that a Java-side default change can no longer override.
                com.google.gson.JsonObject raw = com.google.gson.JsonParser.parseString(text).getAsJsonObject();
                int savedVersion = raw.has("configVersion") ? raw.get("configVersion").getAsInt() : 0;
                if (savedVersion >= CURRENT_VERSION) {
                    ClientConfig cfg = GSON.fromJson(text, ClientConfig.class);
                    if (cfg != null) {
                        if (cfg.moduleStyles == null) {
                            cfg.moduleStyles = new HashMap<>();
                        }
                        if (cfg.optimizerEnabled == null) {
                            cfg.optimizerEnabled = new HashMap<>();
                        }
                        return cfg;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        ClientConfig cfg = new ClientConfig();
        if (!Files.isRegularFile(file)) {
            ForeignConfigs.apply(cfg); // first start: take over settings from mods Aero replaces
        }
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(this));
            knownMtime = mtime();
        } catch (IOException ignored) {
        }
    }

    private static long knownMtime;

    private static long mtime() {
        try {
            return Files.getLastModifiedTime(path()).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * The launcher's Cosmetics page writes the equipped cosmetics straight into this file. Called every couple of
     * seconds: when someone else changed the file since our last read or save, take over just those fields, so
     * picking a cape in the launcher shows in-game right away (and our next save doesn't write the old one back).
     */
    public void pollExternalCosmetics() {
        long m = mtime();
        if (m == 0 || m == knownMtime) {
            return;
        }
        boolean first = knownMtime == 0;
        knownMtime = m;
        if (first) {
            return; // load() just read this very file
        }
        try {
            com.google.gson.JsonObject raw = com.google.gson.JsonParser.parseString(Files.readString(path())).getAsJsonObject();
            equippedCape = external(raw, "equippedCape", equippedCape);
            equippedWings = external(raw, "equippedWings", equippedWings);
            equippedHead = external(raw, "equippedHead", equippedHead);
            equippedFace = external(raw, "equippedFace", equippedFace);
            equippedTrail = external(raw, "equippedTrail", equippedTrail);
            equippedPet = external(raw, "equippedPet", equippedPet);
        } catch (Exception ignored) {
            // half-written or broken file: keep what we have, the next change is picked up again
        }
    }

    private static String external(com.google.gson.JsonObject raw, String key, String current) {
        var v = raw.get(key);
        return v != null && v.isJsonPrimitive() ? v.getAsString() : current;
    }
}
