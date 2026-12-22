package dev.aero.client.ui;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.HashMap;
import java.util.Map;

/** The Minecraft item shown next to each module in the menu. */
final class ModuleIcons {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();

    private ModuleIcons() {}

    /** Empty for a module without an item; the menu then draws the category's line icon. */
    static ItemStack of(String module) {
        return CACHE.computeIfAbsent(module, m -> {
            Item item = item(m);
            return item == null ? ItemStack.EMPTY : new ItemStack(item);
        });
    }

    private static Item item(String module) {
        return switch (module) {
            // PvP
            case "Totem Tweaks", "Totem Counter", "Pop Chams" -> Items.TOTEM_OF_UNDYING;
            case "Crossbow Tweaks" -> Items.CROSSBOW;
            case "Crosshair" -> Items.TARGET;
            case "Crosshair Addons" -> Items.SPECTRAL_ARROW;
            case "Damage Tint" -> Items.REDSTONE;
            case "Optimizer" -> Items.RESPAWN_ANCHOR;
            case "Shield Tweaks" -> Items.SHIELD;
            // HUD
            case "Toggle Sprint" -> Items.GOLDEN_BOOTS;
            case "Combo" -> Items.BLAZE_ROD;
            case "CPS" -> Items.IRON_SWORD;
            case "Armor HUD" -> Items.NETHERITE_CHESTPLATE;
            case "Coordinates", "Render Distance Override" -> Items.COMPASS;
            case "FPS", "Max FPS" -> Items.FEATHER;
            case "GUI Tweaks" -> Items.COMPARATOR;
            case "Keystrokes" -> Items.LEVER;
            case "Ping", "Ping Boost" -> Items.REPEATER;
            case "Potion HUD" -> Items.POTION;
            case "Saturation Overlay" -> Items.COOKED_BEEF;
            case "Watermark" -> Items.SPRUCE_SIGN;
            case "Arraylist" -> Items.BOOKSHELF;
            case "Sprint" -> Items.RABBIT_FOOT;
            case "Item Highlighter" -> Items.GLOWSTONE_DUST;
            // Visuals
            case "Interface Color" -> Items.MAGENTA_DYE;
            case "Fullbright" -> Items.TORCH;
            case "No Hurtcam" -> Items.GOLDEN_APPLE;
            case "Low Fire" -> Items.FLINT_AND_STEEL;
            case "No Vignette" -> Items.TINTED_GLASS;
            case "Hide Scoreboard" -> Items.OAK_SIGN;
            case "Clear Water" -> Items.PRISMARINE_CRYSTALS;
            case "Hand Tweaks" -> Items.DIAMOND_SWORD;
            case "Nametags" -> Items.NAME_TAG;
            case "Client Badge" -> Items.DIAMOND;
            case "Time Changer" -> Items.CLOCK;
            case "Weather Changer" -> Items.SNOWBALL;
            case "Block Overlay" -> Items.GRASS_BLOCK;
            case "Cobweb Tweaks" -> Items.COBWEB;
            case "Custom End Crystals" -> Items.END_CRYSTAL;
            case "Death Animation" -> Items.BONE;
            case "Hitboxes" -> Items.LIME_STAINED_GLASS;
            case "Sky Changer" -> Items.LIGHT_BLUE_DYE;
            case "Loading Screen" -> Items.BOOK;
            case "Color Saturation" -> Items.RED_DYE;
            case "Nostalgia" -> Items.JUKEBOX;
            case "TierTagger" -> Items.NETHERITE_SWORD;
            case "Transparent Players" -> Items.GLASS_PANE;
            case "Ambience" -> Items.LAVA_BUCKET;
            // Player
            case "Hide Armor" -> Items.IRON_CHESTPLATE;
            case "Clean View" -> Items.MILK_BUCKET;
            case "Freelook" -> Items.ENDER_EYE;
            case "Zoom", "Entity Distance" -> Items.SPYGLASS;
            case "Hide Inventory Model" -> Items.CRAFTING_TABLE;
            case "Shulker Tooltips" -> Items.SHULKER_BOX;
            case "Auto Text" -> Items.WRITABLE_BOOK;
            // Misc
            case "Chat", "No Chat BG" -> Items.PAPER;
            case "No Esc Menu" -> Items.BARRIER;
            case "Discord RPC" -> Items.BELL;
            case "Screenshot", "UI Boost" -> Items.PAINTING;
            case "Sound Controller", "Sound Cut" -> Items.NOTE_BLOCK;
            // Preview
            case "Motion Blur" -> Items.PHANTOM_MEMBRANE;
            case "Renders" -> Items.AMETHYST_SHARD;
            case "Music Player" -> Items.MUSIC_DISC_CAT;
            case "Emotes" -> Items.FIREWORK_STAR;
            // Performance
            case "FPS Boost" -> Items.SUGAR;
            case "Particle Limit" -> Items.BLAZE_POWDER;
            case "No Explosions" -> Items.TNT;
            case "No Fireworks" -> Items.FIREWORK_ROCKET;
            case "Aggressive Culling" -> Items.SHEARS;
            case "No Weather" -> Items.WATER_BUCKET;
            case "No Clouds" -> Items.WHITE_WOOL;
            case "No Fog" -> Items.GLASS;
            case "No Shadows" -> Items.BLACK_DYE;
            case "No Glint" -> Items.BOOK;
            case "No Beacons" -> Items.BEACON;
            case "Hide Frames" -> Items.ITEM_FRAME;
            case "Hide Falling" -> Items.SAND;
            case "Hide XP Orbs" -> Items.EXPERIENCE_BOTTLE;
            case "No Lightning" -> Items.LIGHTNING_ROD;
            case "Unfocused CPU" -> Items.DAYLIGHT_DETECTOR;
            case "Hide Armor Stands" -> Items.ARMOR_STAND;
            case "Item Limit" -> Items.HOPPER;
            case "Fast HUD" -> Items.MAP;
            case "No Bobbing" -> Items.LEATHER_BOOTS;
            case "Hide Boss Bar" -> Items.DRAGON_BREATH;
            case "Hide Other Players" -> Items.ENDER_PEARL;
            case "Hide Dropped Items" -> Items.BUNDLE;
            case "Hide TNT" -> Items.TNT_MINECART;
            case "Hide Projectiles" -> Items.ARROW;
            case "Hide Passive Mobs" -> Items.EGG;
            case "Hide Tile Entities" -> Items.CHEST;
            case "Hide Sky" -> Items.LAPIS_BLOCK;
            case "Hide Stars" -> Items.NETHER_STAR;
            case "No Break Particles" -> Items.IRON_PICKAXE;
            case "No Potion Particles" -> Items.GLASS_BOTTLE;
            case "No Enchant Particles" -> Items.ENCHANTING_TABLE;
            case "Fast Graphics" -> Items.OAK_LEAVES;
            default -> null;
        };
    }
}
