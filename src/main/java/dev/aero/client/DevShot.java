package dev.aero.client;

import dev.aero.client.cosmetic.Cosmetics;
import dev.aero.client.ui.ClickGuiModern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev-only test harness. -Daero.shot=1 opens the ClickGUI on several tabs; -Daero.world=1 creates a
 * throwaway demo world and screenshots first/third person views. Saves PNGs to run/shots, then quits.
 */
public final class DevShot {
    private record Step(String name, Runnable setup, int waitTicks) {}

    private static int ticks;
    private static boolean worldStarted;
    private static int worldReady;
    private static int index;
    private static int wait;
    private static boolean primed;
    private static boolean HURT;
    private static final List<Step> STEPS = new ArrayList<>();

    private DevShot() {}

    public static void register() {
        if (System.getProperty("aero.world") != null) {
            if (System.getProperty("aero.rec") != null) {
                buildRecSteps();
            } else if (System.getProperty("aero.fight") != null) {
                buildFightSteps();
            } else if (System.getProperty("aero.cull") != null) {
                buildCullSteps();
            } else if (System.getProperty("aero.bench") != null) {
                buildBenchSteps();
            } else if (System.getProperty("aero.six") != null) {
                buildSixSteps();
            } else if (System.getProperty("aero.keys") != null) {
                buildKeySteps();
            } else if (System.getProperty("aero.extras") != null) {
                buildExtraSteps();
            } else if (System.getProperty("aero.hats") != null) {
                buildHatSteps();
            } else if (System.getProperty("aero.trails") != null) {
                buildTrailSteps();
            } else {
                buildWorldSteps();
            }
            ClientTickEvents.END_CLIENT_TICK.register(DevShot::worldTick);
        } else if (System.getProperty("aero.shot") != null) {
            ClientTickEvents.END_CLIENT_TICK.register(DevShot::guiTick);
        }
    }

    private static void log(MinecraftClient mc, String msg) {
        try {
            Path f = mc.runDirectory.toPath().resolve("devshot.log");
            Files.writeString(f, msg + System.lineSeparator(), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    private static void shot(MinecraftClient mc, String name) {
        try {
            Path dir = mc.runDirectory.toPath().resolve("shots");
            Files.createDirectories(dir);
            Path out = dir.resolve(name + ".png");
            ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> {
                try {
                    img.writeTo(out);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---- world mode -------------------------------------------------------------------------

    private static boolean WALK;
    private static double flyY;

    /** -Daero.trails=1: walk forward in third person with each trail (and a few wings) equipped. */
    private static void buildTrailSteps() {
        String[] trails = {"rainbow", "steps", "helix", "sakura", "stars", "spark"};
        String[] wings = {"phoenix", "mech", "crystal", "butterfly", "seraph", "neon"};
        for (int i = 0; i < trails.length; i++) {
            String tr = trails[i];
            String wi = wings[i];
            STEPS.add(new Step("trail_" + tr + "_" + wi, () -> {
                var mc = MinecraftClient.getInstance();
                WALK = true;
                mc.options.hudHidden = true;
                Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
                Cosmetics.equip(Cosmetics.Kind.PET, "none");
                Cosmetics.equip(Cosmetics.Kind.TRAIL, tr);
                Cosmetics.equip(Cosmetics.Kind.WINGS, wi);
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }, 50));
        }
    }

    // ---- website preview recording (-Daero.world=1 -Daero.rec=1) ----------------------------------
    // "rec_*" steps save one frame per tick to run/rec/<step>/ (encoded to video afterwards), "still_*" one picture.

    private static int recFrame;
    private static float recYaw;

    private static void recSetup(MinecraftClient mc) {
        var c = AeroClient.CONFIG;
        var p = mc.player;
        c.timeChanger = true;
        c.timePreset = "Sunset";
        c.hitboxes = false;
        mc.options.hudHidden = false;
        mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED); // no AFK frame cap
        c.ownNametag = false;
        // clear a meadow around the demo spawn (it is inside a forest); the trees further out stay as a backdrop
        int x = (int) Math.floor(p.getX());
        int z = (int) Math.floor(p.getZ());
        int top = mc.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        p.getAbilities().flying = false;
        p.setPosition(x + 0.5, top, z + 0.5);
        var net = p.networkHandler;
        net.sendChatCommand("fill " + (x - 14) + " " + top + " " + (z - 14) + " " + (x + 14) + " " + (top + 14) + " " + (z + 14) + " air");
        net.sendChatCommand("fill " + (x - 14) + " " + (top - 1) + " " + (z - 14) + " " + (x + 14) + " " + (top - 1) + " " + (z + 14) + " grass_block");
        boolean spot = true;
        log(mc, "rec spot " + spot + " at " + x + "," + top + "," + z);
    }

    private static void buildRecSteps() {
        STEPS.add(new Step("prep", () -> recSetup(MinecraftClient.getInstance()), 40));
        STEPS.add(new Step("rec_hud", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            c.fpsHud = false; // saving a frame every tick drags the counter down to a number that isn't real
            c.cpsHud = false;
            c.keystrokes = true;
            c.armorHud = true;
            c.potionHud = true;
            c.coordsHud = false;
            c.fpsX = 4;
            c.fpsY = 4;
            c.keystrokesX = 4;
            c.keystrokesY = 4;
            c.potionX = 4;
            c.potionY = 68;
            mc.inGameHud.getChatHud().clear(false); // the meadow /fill messages
            var p = mc.player;
            p.getInventory().setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_SWORD));
            p.getInventory().setStack(1, new net.minecraft.item.ItemStack(net.minecraft.item.Items.END_CRYSTAL, 64));
            p.getInventory().setStack(2, new net.minecraft.item.ItemStack(net.minecraft.item.Items.OBSIDIAN, 64));
            p.getInventory().setStack(3, new net.minecraft.item.ItemStack(net.minecraft.item.Items.GOLDEN_APPLE, 32));
            p.getInventory().setStack(4, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ENDER_PEARL, 16));
            p.getInventory().setStack(8, new net.minecraft.item.ItemStack(net.minecraft.item.Items.MACE));
            p.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_HELMET));
            p.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
            p.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_LEGGINGS));
            p.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_BOOTS));
            p.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING));
            p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 20 * 90, 1));
            p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 20 * 45, 1));
            p.getInventory().setSelectedSlot(0);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            recYaw = p.getYaw();
            p.setPitch(8f);
        }, 120));
        STEPS.add(new Step("rec_world", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            c.fpsHud = false;
            c.cpsHud = false;
            c.keystrokes = false;
            c.armorHud = false;
            c.potionHud = false;
            mc.options.hudHidden = true;
            var p = mc.player;
            for (var slot : new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST,
                    net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET}) {
                p.equipStack(slot, net.minecraft.item.ItemStack.EMPTY);
            }
            Cosmetics.equip(Cosmetics.Kind.HEAD, "kasa");
            Cosmetics.equip(Cosmetics.Kind.WINGS, "seraph");
            Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
            Cosmetics.equip(Cosmetics.Kind.TRAIL, "aura");
            Cosmetics.equip(Cosmetics.Kind.PET, "fox");
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            recYaw = p.getYaw();
            p.setPitch(12f);
        }, 140));
        STEPS.add(new Step("rec_menu", () -> {
            var mc = MinecraftClient.getInstance();
            mc.options.hudHidden = false;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            gui = new ClickGuiModern(null, false);
            mc.setScreen(gui);
            gui.debugSelectByName("Totem Counter");
        }, 130));
        STEPS.add(new Step("rec_wardrobe", () -> {
            Cosmetics.equip(Cosmetics.Kind.WINGS, "none");
            Cosmetics.equip(Cosmetics.Kind.PET, "none");
            Cosmetics.equip(Cosmetics.Kind.HEAD, "kasa");
            gui.debugTab(1, 2);
        }, 140));
        STEPS.add(new Step("still_store", () -> gui.debugTab(1, 101), 30));
    }

    private static final String[] REC_MENU = {"Totem Counter", "Keystrokes", "Fullbright", "Freelook", "Chat", "Optimizer"};
    private static final String[] REC_HATS = {"kasa", "wizard", "tophat", "headphones", "santa", "cowboy", "flower"};

    /** Per tick while a rec_ step runs: animate the scene, then save the frame. */
    private static void recTick(MinecraftClient mc, String step) {
        var p = mc.player;
        switch (step) {
            case "rec_hud" -> {
                recYaw += 0.45f;
                p.setYaw(recYaw);
                p.setHeadYaw(recYaw);
            }
            case "rec_world" -> {
                recYaw += 1.6f; // the player turns, so the front camera circles around the cosmetics
                p.setYaw(recYaw);
                p.setBodyYaw(recYaw);
                p.setHeadYaw(recYaw);
                if (recFrame == 70) {
                    Cosmetics.equip(Cosmetics.Kind.HEAD, "wizard");
                    Cosmetics.equip(Cosmetics.Kind.WINGS, "dragon");
                    Cosmetics.equip(Cosmetics.Kind.TRAIL, "rings");
                }
                if (recFrame >= 70 && recFrame % 18 == 0 && p.isOnGround()) {
                    p.jump();
                }
            }
            case "rec_menu" -> {
                if (recFrame > 0 && recFrame % 22 == 0) {
                    gui.debugSelectByName(REC_MENU[(recFrame / 22) % REC_MENU.length]);
                }
            }
            case "rec_wardrobe" -> {
                gui.debugWardrobeYaw(200f + recFrame * 2.6f);
                if (recFrame > 0 && recFrame % 20 == 0) {
                    Cosmetics.equip(Cosmetics.Kind.HEAD, REC_HATS[(recFrame / 20) % REC_HATS.length]);
                }
            }
            default -> {
            }
        }
        try {
            Path dir = mc.runDirectory.toPath().resolve("rec").resolve(step);
            Files.createDirectories(dir);
            Path out = dir.resolve(String.format("%04d.png", recFrame));
            ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> {
                try {
                    img.writeTo(out);
                } catch (Exception ignored) {
                } finally {
                    img.close();
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
        recFrame++;
    }

    /** -Daero.hats=1: third-person shots of hats with the aura and jump-ring trails. */
    private static void buildHatSteps() {
        String[][] looks = {{"kasa", "aura"}, {"tophat", "rings"}, {"santa", "aura"}, {"cowboy", "rings"}};
        for (String[] look : looks) {
            STEPS.add(new Step("hat_" + look[0] + "_" + look[1], () -> {
                var mc = MinecraftClient.getInstance();
                mc.options.hudHidden = true;
                Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
                Cosmetics.equip(Cosmetics.Kind.WINGS, "none");
                Cosmetics.equip(Cosmetics.Kind.PET, "none");
                Cosmetics.equip(Cosmetics.Kind.HEAD, look[0]);
                Cosmetics.equip(Cosmetics.Kind.TRAIL, look[1]);
                mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                if (mc.player.isOnGround()) {
                    mc.player.jump();
                }
            }, 14));
        }
    }

    /** -Daero.bench=1: FPS in a world with no menu, then with the client menu open (logged to devshot.log). */
    /** -Daero.fight=1: armored totem-holding mobs around the player, hit every tick and popped every 15 ticks; logs FPS per step. */
    /** -Daero.cull=1: a cow 15 blocks ahead in the open must stay drawn, then hidden once a stone wall is between. */
    private static void buildCullSteps() {
        STEPS.add(new Step("cull_open", () -> {
            var mc = MinecraftClient.getInstance();
            AeroClient.CONFIG.aggressiveCulling = true;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.player.setYaw(0f);
            mc.player.setPitch(0f);
            mc.player.networkHandler.sendChatCommand("fill ~-4 ~ ~1 ~4 ~5 ~18 air");
            mc.player.networkHandler.sendChatCommand("fill ~-4 ~-1 ~1 ~4 ~-1 ~18 stone");
            mc.player.networkHandler.sendChatCommand("summon cow ~ ~ ~15 {NoAI:1b,PersistenceRequired:1b}");
            cullSpot = mc.player.getEntityPos().add(0, 0, 15);
        }, 60));
        STEPS.add(new Step("cull_wall", () -> {
            var mc = MinecraftClient.getInstance();
            log(mc, "CULL open hidden=" + cullTarget(mc));
            mc.player.networkHandler.sendChatCommand("fill ~-4 ~-1 ~8 ~4 ~5 ~8 stone");
        }, 40));
        STEPS.add(new Step("cull_done", () -> {
            var mc = MinecraftClient.getInstance();
            log(mc, "CULL wall hidden=" + cullTarget(mc));
        }, 20));
    }

    private static net.minecraft.util.math.Vec3d cullSpot;

    /** The test cow: the one standing where it was summoned (the demo world has its own cows elsewhere). */
    private static String cullTarget(MinecraftClient mc) {
        for (var e : mc.world.getEntities()) {
            if (e instanceof net.minecraft.entity.passive.CowEntity && e.getEntityPos().squaredDistanceTo(cullSpot) < 4) {
                return String.valueOf(Culling.hideEntity(e));
            }
        }
        return "no cow";
    }

    private static void buildFightSteps() {
        STEPS.add(new Step("fight_setup", () -> {
            var mc = MinecraftClient.getInstance();
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            mc.options.getMaxFps().setValue(260);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            var c = AeroClient.CONFIG;
            c.popChams = true;
            c.damageTint = true;
            c.nametags = true;
            c.totemCounter = true;
            c.totemPopsOnNametag = true;
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                mc.player.networkHandler.sendChatCommand(String.format(java.util.Locale.ROOT,
                        "summon zombie ~%.1f ~ ~%.1f {NoAI:1b,PersistenceRequired:1b,equipment:{mainhand:{id:\"minecraft:totem_of_undying\"},"
                                + "head:{id:\"minecraft:diamond_helmet\"},chest:{id:\"minecraft:diamond_chestplate\"},legs:{id:\"minecraft:diamond_leggings\"},feet:{id:\"minecraft:diamond_boots\"}}}",
                        Math.cos(a) * 2.2, Math.sin(a) * 2.2));
            }
        }, 60));
        STEPS.add(new Step("fight_idle", () -> {}, 200));
        STEPS.add(new Step("fight_on", () -> FIGHT = true, 300));
        STEPS.add(new Step("fight_players", () -> {
            // Client-side fake players listed as Aero users with cosmetics: nametags, badges, capes, wings,
            // hats, trails, pop chams and damage tint all run like against real players.
            var mc = MinecraftClient.getInstance();
            mc.player.networkHandler.sendChatCommand("kill @e[type=zombie]");
            String[][] fits = {{"blossom", "dragon", "tophat", "rainbow"}, {"samurai", "phoenix", "santa", "helix"},
                    {"frost", "angel", "wizard", "sakura"}};
            for (int i = 0; i < 6; i++) {
                var id = java.util.UUID.randomUUID();
                var e = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(id, "Fighter" + i));
                double a = i * Math.PI / 3;
                e.refreshPositionAndAngles(mc.player.getX() + Math.cos(a) * 2.4, mc.player.getY(), mc.player.getZ() + Math.sin(a) * 2.4, 0f, 0f);
                e.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_HELMET));
                e.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
                e.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_LEGGINGS));
                e.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_BOOTS));
                e.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_SWORD));
                e.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING));
                String[] f = fits[i % fits.length];
                dev.aero.client.social.ClientUsers.devAdd(id, "Fighter" + i, "beta",
                        java.util.Map.of("cape", f[0], "wings", f[1], "head", f[2], "trail", f[3]));
                mc.world.addEntity(e);
                FAKES.add(e);
            }
        }, 300));
        STEPS.add(new Step("fight_players_fx_off", () -> {
            var c = AeroClient.CONFIG;
            c.popChams = false;
            c.damageTint = false;
            c.nametags = false;
        }, 300));
    }

    private static final List<net.minecraft.client.network.OtherClientPlayerEntity> FAKES = new ArrayList<>();

    private static boolean FIGHT;
    private static double fpsSum;
    private static int fpsN;

    private static void fightTick(MinecraftClient mc) {
        var p = mc.player;
        if (!FAKES.isEmpty()) {
            for (int i = 0; i < FAKES.size(); i++) {
                var e = FAKES.get(i);
                e.hurtTime = 8;
                e.maxHurtTime = 10;
                e.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                e.setYaw(e.getYaw() + 9f); // strafing in place, so trails and wings move
                mc.particleManager.addEmitter(e, net.minecraft.particle.ParticleTypes.CRIT);
                if ((ticks + i * 5) % 30 == 0) {
                    mc.particleManager.addEmitter(e, net.minecraft.particle.ParticleTypes.TOTEM_OF_UNDYING, 30);
                }
            }
            p.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, FAKES.get((ticks / 20) % FAKES.size()).getEyePos());
            return;
        }
        net.minecraft.entity.Entity target = null;
        double best = 16;
        for (var e : mc.world.getEntities()) {
            if (e instanceof net.minecraft.entity.mob.ZombieEntity && e.isAlive() && e.squaredDistanceTo(p) < best) {
                best = e.squaredDistanceTo(p);
                target = e;
            }
        }
        if (target != null) {
            p.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, target.getEyePos());
            mc.interactionManager.attackEntity(p, target);
            p.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        }
        if (ticks % 15 == 0) {
            p.networkHandler.sendChatCommand("item replace entity @e[type=zombie] weapon.mainhand with totem_of_undying");
            p.networkHandler.sendChatCommand("damage @e[type=zombie,limit=2,sort=random] 1000 minecraft:generic");
        }
    }

    /** The modules drawn by ExtraHud and Extras: -Daero.world=1 -Daero.extras=1. */
    private static void six(String name, int wait, java.util.function.Consumer<MinecraftClient> run) {
        STEPS.add(new Step("six_" + name, () -> run.accept(MinecraftClient.getInstance()), wait));
    }

    /** Presses or releases a key of this window only, as if it came from the keyboard. */
    private static void key(MinecraftClient mc, int vk, int scan, boolean down) {
        long hwnd = org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().getHandle());
        org.lwjgl.system.windows.User32.PostMessage(hwnd, down ? 0x100 : 0x101, vk, (down ? 1L : 0xC0000001L) | (long) scan << 16);
    }

    private static void clickAt(MinecraftClient mc, int x, int y) { // in 1600x900 screenshot pixels
        if (mc.currentScreen == null) {
            log(mc, "CHECK FAIL no screen to click");
            return;
        }
        mc.currentScreen.mouseClicked(new net.minecraft.client.gui.Click(x / 1600.0 * mc.getWindow().getScaledWidth(),
                y / 900.0 * mc.getWindow().getScaledHeight(), new net.minecraft.client.input.MouseInput(0, 0)), false);
    }

    /** Setting the zoom key by click and key press, zooming with it, and the game menu with and without Aero's look. */
    private static void buildKeySteps() {
        var c = AeroClient.CONFIG;
        six("k_setup", 60, mc -> {
            mc.getWindow().setWindowedSize(1600, 900);
            mc.options.pauseOnLostFocus = false;
            AeroClient.menuKey().setBoundKey(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT));
            c.zoom = true;
            c.vanillaUi = true;
            c.vanillaGameMenu = false;
        });
        six("k_menu", 30, mc -> {
            var gui = new dev.aero.client.ui.ClickGuiModern(null, false);
            mc.setScreen(gui);
            gui.debugSelectByName("Zoom");
        });
        six("k_wait", 20, mc -> clickAt(mc, 1420, 261));
        six("k_alt", 20, mc -> {
            key(mc, 0x12, 0x38, true);
            key(mc, 0x12, 0x38, false);
        });
        six("k_set", 20, mc -> {
            log(mc, "CHECK zoom key after Alt = " + c.zoomKey);
            clickAt(mc, 1420, 261);
            key(mc, 0x56, 0x2F, true);
            key(mc, 0x56, 0x2F, false);
        });
        six("k_game", 30, mc -> {
            log(mc, "CHECK zoom key after V = " + c.zoomKey);
            mc.setScreen(null);
        });
        six("k_zoomed", 40, mc -> key(mc, 0x56, 0x2F, true));
        six("k_released", 20, mc -> {
            log(mc, "CHECK zooming while held = " + Visuals.zooming() + " x" + Visuals.zoomFactor());
            org.lwjgl.system.windows.User32.PostMessage(org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().getHandle()), 0x20A, 360L << 16, 0); // wheel up 3 steps
        });
        six("k_unzoom", 20, mc -> {
            log(mc, "CHECK after 3 wheel steps x" + Visuals.zoomFactor() + " slot=" + mc.player.getInventory().getSelectedSlot());
            key(mc, 0x56, 0x2F, false);
        });
        six("k_esc_aero", 20, mc -> {
            log(mc, "CHECK zooming after release = " + Visuals.zooming() + " x" + Visuals.zoomFactor() + " wheel taken = " + Visuals.scrollZoom(1));
            mc.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true));
        });
        six("k_settings", 30, mc -> {
            var gui = new dev.aero.client.ui.ClickGuiModern(null, false);
            mc.setScreen(gui);
            gui.debugTab(4, 0);
        });
        six("k_menukey", 20, mc -> { // Settings page: menu key to M
            clickAt(mc, 800, 170);
            key(mc, 0x4D, 0x32, true);
            key(mc, 0x4D, 0x32, false);
        });
        six("k_closed", 20, mc -> {
            log(mc, "CHECK menu key = " + AeroClient.menuKey().getBoundKeyLocalizedText().getString());
            mc.setScreen(null);
        });
        six("k_opened", 20, mc -> key(mc, 0x4D, 0x32, true));
        six("k_esc_vanilla", 20, mc -> {
            log(mc, "CHECK M opened " + mc.currentScreen);
            key(mc, 0x4D, 0x32, false);
            c.vanillaGameMenu = true;
            mc.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true));
        });
        six("k_options_vanilla", 20, mc -> mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(mc.currentScreen, mc.options)));
        six("k_end", 5, mc -> mc.scheduleStop());
    }

    /** Fight Presets, lyrics, Dynamic Lights, Better Grass, 3D Skin Layers and the browser. */
    private static void buildSixSteps() {
        var c = AeroClient.CONFIG;
        six("setup", 60, mc -> {
            for (var set : dev.aero.client.module.FightPresets.SETS.values()) {
                for (String n : set) {
                    if (AeroClient.MODULES.all.stream().noneMatch(m -> m.name.equals(n))) {
                        log(mc, "CHECK FAIL unknown module in preset: " + n);
                    }
                }
            }
            var all = AeroClient.MODULES.all;
            var preset = all.stream().filter(m -> m.name.equals("Fight Presets")).findFirst().orElseThrow();
            c.targetHud = true; // the player's own: must survive
            c.reachHud = c.tntTimer = false;
            c.fightPreset = "Sword";
            preset.setEnabled(true);
            boolean a = c.reachHud && !c.tntTimer && c.targetHud;
            c.fightPreset = "Axe";
            dev.aero.client.module.FightPresets.next(c, all); // Crystal
            boolean b = !c.reachHud && c.cooldownHud && c.targetHud;
            preset.setEnabled(false);
            boolean d = !c.reachHud && !c.cooldownHud && c.targetHud && c.fightOn.isEmpty();
            log(mc, "CHECK presets sword=" + a + " next=" + c.fightPreset + " " + b + " off=" + d);
            c.targetHud = false;
            var lrc = dev.aero.client.hud.Lyrics.parse("[00:01.50]one\n[00:03.00][00:05.25]two\n[ar:x]\nplain");
            log(mc, "CHECK lrc " + (lrc.size() == 3 && lrc.get(0).at() == 1500 && lrc.get(2).at() == 5250
                    && dev.aero.client.hud.Lyrics.indexAt(lrc, 3100) == 1 && dev.aero.client.hud.Lyrics.indexAt(lrc, 0) == -1));
            c.hideDroppedItems = false;
            c.timeChanger = false;
            c.fullbright = false;
            c.musicPlayer = true;
            c.lyrics = true;
            var n = mc.player.networkHandler;
            n.sendChatCommand("gamemode creative");
            n.sendChatCommand("time set midnight");
            n.sendChatCommand("fill ~-9 ~-1 ~-3 ~9 ~-1 ~16 grass_block");
            n.sendChatCommand("fill ~-9 ~ ~-3 ~9 ~8 ~16 air");
            n.sendChatCommand("fill ~-9 ~ ~8 ~9 ~ ~16 grass_block");
            n.sendChatCommand("fill ~-9 ~1 ~11 ~9 ~1 ~16 grass_block");
            n.sendChatCommand("fill ~-9 ~2 ~14 ~9 ~3 ~16 grass_block");
            n.sendChatCommand("summon mannequin ~-1 ~ ~3 {Rotation:[160f,0f],profile:{name:\"jeb_\"}}");
            n.sendChatCommand("summon mannequin ~1 ~ ~3 {Rotation:[20f,0f],profile:{name:\"Dinnerbone\"}}");
            n.sendChatCommand("item replace entity @s hotbar.0 with torch");
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setYaw(0);
            mc.player.setPitch(12);
        });
        six("dark", 40, mc -> mc.inGameHud.getChatHud().clear(false));
        six("lights", 60, mc -> c.dynamicLights = true);
        six("lights_drop", 60, mc -> {
            mc.player.networkHandler.sendChatCommand("item replace entity @s hotbar.0 with air");
            mc.player.networkHandler.sendChatCommand("summon item ~3 ~ ~5 {Item:{id:\"minecraft:glowstone\",count:1},PickupDelay:32767}");
        });
        six("lights_off", 40, mc -> {
            c.dynamicLights = false;
            mc.player.networkHandler.sendChatCommand("kill @e[type=item]");
        });
        six("day", 60, mc -> mc.player.networkHandler.sendChatCommand("time set noon"));
        six("grass", 80, mc -> {
            c.betterGrass = true;
            c.betterGrassMode = "Connected";
        });
        six("grass_all", 80, mc -> c.betterGrassMode = "All sides");
        six("skin_flat", 10, mc -> {
            mc.player.networkHandler.sendChatCommand("tp @s ~ ~ ~1.2");
            mc.player.setPitch(5);
        });
        six("skin_3d", 10, mc -> c.skinLayers = true);
        six("skin_self", 10, mc -> {
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            c.skinLayersDepth = 200;
        });
        six("music", 60, mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            c.skinLayersDepth = 100;
            var t = dev.aero.client.hud.MediaSession.track();
            log(mc, "CHECK track=" + t + " art=" + dev.aero.client.hud.MediaSession.hasArt(t) + " now=" + (t == null ? -1 : t.now()));
            Thread net = new Thread(() -> {
                try {
                    var load = dev.aero.client.hud.Lyrics.class.getDeclaredMethod("load", dev.aero.client.hud.MediaSession.Track.class);
                    load.setAccessible(true);
                    for (var q : new String[][]{{"Queen", "Bohemian Rhapsody (Official Video)"}, {"Some Channel", "Queen - Bohemian Rhapsody [HD]"}, {"Nobody", "zzqqxx"}}) {
                        log(mc, "CHECK lrclib " + q[1] + " lines=" + ((List<?>) load.invoke(null,
                                new dev.aero.client.hud.MediaSession.Track(q[0], q[1], 0, 354000, 0))).size());
                    }
                } catch (Exception e) {
                    log(mc, "CHECK FAIL " + e);
                }
            });
            net.setDaemon(true);
            net.start();
        });
        six("lyrics", 10, mc -> {
            var t = dev.aero.client.hud.MediaSession.track();
            try {
                var cur = dev.aero.client.hud.Lyrics.class.getDeclaredField("current");
                var lines = dev.aero.client.hud.Lyrics.class.getDeclaredField("lines");
                cur.setAccessible(true);
                lines.setAccessible(true);
                if (t != null) {
                    cur.set(null, t.id());
                    lines.set(null, dev.aero.client.hud.Lyrics.parse("[00:00.10]This is the line being sung right now\n[59:00.00]and this one comes next"));
                }
            } catch (ReflectiveOperationException e) {
                log(mc, "CHECK FAIL " + e);
            }
        });
        six("paused", 60, mc -> {
            log(mc, "CHECK before pause " + (dev.aero.client.hud.MediaSession.track() != null));
            dev.aero.client.hud.MediaSession.command('P');
        });
        six("browser_start", 160, mc -> {
            log(mc, "CHECK after pause playing=" + (dev.aero.client.hud.MediaSession.track() != null));
            c.browserHome = "example.com";
            mc.setScreen(new dev.aero.client.ui.BrowserScreen(null));
        });
        six("browser_page", 40, mc -> {
            log(mc, "CHECK browser url=" + Browser.url + " status=" + Browser.status);
            Browser.run("document.body.innerHTML='<div style=\"position:fixed;left:0;top:0;width:100%;height:100%;background:#fff\">"
                    + "<input id=i style=\"position:absolute;left:100px;top:100px;width:400px;font-size:30px\">"
                    + "<a id=l target=_blank href=\"https://example.org/\" style=\"position:absolute;left:100px;top:200px;font-size:40px\">link</a></div>"
                    + "<div style=\"height:4000px\"></div>'", null);
        });
        six("browser_typed", 40, mc -> {
            double s = mc.getWindow().getScaleFactor();
            var at = new net.minecraft.client.gui.Click(14 + 200 / s, 40 + 120 / s, new net.minecraft.client.input.MouseInput(0, 0));
            mc.currentScreen.mouseClicked(at, false);
            mc.currentScreen.mouseReleased(at);
            for (char ch : "Hellö wörldx".toCharArray()) {
                mc.currentScreen.charTyped(new net.minecraft.client.input.CharInput(ch, 0));
            }
            mc.currentScreen.keyPressed(new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE, 0, 0));
            mc.currentScreen.keyReleased(new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE, 0, 0));
            mc.currentScreen.mouseScrolled(14 + 200 / s, 40 + 300 / s, 0, -3);
        });
        six("browser_link", 100, mc -> {
            Browser.run("document.getElementById('i').value+' scroll='+scrollY", v -> log(mc, "CHECK typed=" + v));
            double s = mc.getWindow().getScaleFactor();
            var at = new net.minecraft.client.gui.Click(14 + 120 / s, 40 + 225 / s, new net.minecraft.client.input.MouseInput(0, 0));
            mc.currentScreen.mouseClicked(at, false);
            mc.currentScreen.mouseReleased(at);
        });
        six("browser_closed", 130, mc -> {
            log(mc, "CHECK link url=" + Browser.url);
            mc.setScreen(null);
        });
        six("run_off", 100, mc -> {
            c.unfocusedCpu = false;
            mc.setScreen(null);
            c.dynamicLights = c.skinLayers = false;
            mc.options.getMaxFps().setValue(260);
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            mc.player.networkHandler.sendChatCommand("item replace entity @s hotbar.0 with torch");
            mc.player.networkHandler.sendChatCommand("time set midnight");
            mc.player.getAbilities().flying = true;
            mc.player.setPitch(20);
            mc.options.forwardKey.setPressed(true);
        });
        six("run_lights", 100, mc -> {
            log(mc, "CHECK running, both off fps=" + mc.getCurrentFps() + " screen=" + mc.currentScreen + " z=" + (int) mc.player.getZ());
            c.dynamicLights = true;
            mc.player.setYaw(180);
        });
        six("run_layers", 100, mc -> {
            log(mc, "CHECK running, lights fps=" + mc.getCurrentFps() + " screen=" + mc.currentScreen + " z=" + (int) mc.player.getZ());
            c.dynamicLights = false;
            c.skinLayers = true;
            mc.options.forwardKey.setPressed(false);
            for (int i = 0; i < 12; i++) {
                mc.player.networkHandler.sendChatCommand("summon mannequin ~" + (i % 4 - 2) + " ~ ~-" + (3 + i / 4) + " {profile:{name:\"jeb_\"}}");
            }
        });
        six("run_flat", 60, mc -> {
            log(mc, "CHECK 12 players 3D fps=" + mc.getCurrentFps() + " screen=" + mc.currentScreen + " z=" + (int) mc.player.getZ());
            c.skinLayers = false;
        });
        six("end", 5, mc -> {
            log(mc, "CHECK 12 players flat fps=" + mc.getCurrentFps() + " screen=" + mc.currentScreen + " z=" + (int) mc.player.getZ());
        });
        six("end2", 5, mc -> log(mc, "CHECK browser children=" + ProcessHandle.current().children()
                .filter(h -> h.info().command().orElse("").contains("msedge")).count()));
    }

    private static void buildExtraSteps() {
        STEPS.add(new Step("extra_setup", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            var p = mc.player;
            boolean before = AeroClient.MODULES.all.get(0).enabled();
            var boost = AeroClient.MODULES.all.get(0);
            boost.setEnabled(true);
            c.noFog = true;
            boost.setEnabled(false);
            boolean off = !boost.enabled() && !c.noFog && !c.uiBoost && !c.autoMaxFps;
            boost.setEnabled(true);
            log(mc, "CHECK fps toggle: before=" + before + " off=" + off + " restored=" + (boost.enabled() && c.noFog && c.uiBoost && c.autoMaxFps));
            c.noFog = false;
            c.hideDroppedItems = false;
            c.hideTnt = false;
            p.setYaw(0);
            p.setPitch(25);
            p.networkHandler.sendChatCommand("gamemode survival");
            p.networkHandler.sendChatCommand("time set noon");
            p.networkHandler.sendChatCommand("fill ~-5 ~-1 ~-3 ~5 ~-1 ~10 grass_block");
            p.networkHandler.sendChatCommand("fill ~-5 ~ ~-3 ~5 ~6 ~10 air");
            p.networkHandler.sendChatCommand("summon villager ~ ~ ~3 {NoAI:1b}");
            p.networkHandler.sendChatCommand("give @s ender_pearl 40");
            p.networkHandler.sendChatCommand("give @s diamond_sword[enchantments={sharpness:5}]");
        }, 60));
        STEPS.add(new Step("extra_hud", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            for (var w : dev.aero.client.hud.ExtraHud.Widget.values()) {
                w.set(c, true);
            }
            c.hitSound = true;
            c.hitParticles = true;
            c.particleLimiter = false;
            c.hitParticleType = "Hearts";
            c.lowHealth = true;
            c.smoothHotbar = true;
            Extras.streak = 3;
            for (var e : mc.world.getEntities()) {
                if (e instanceof net.minecraft.entity.passive.VillagerEntity) {
                    mc.interactionManager.attackEntity(mc.player, e);
                }
            }
            mc.player.getItemCooldownManager().set(new net.minecraft.item.ItemStack(net.minecraft.item.Items.ENDER_PEARL), 100);
            mc.player.setHealth(4f);
            mc.player.networkHandler.sendChatCommand("damage @s 14");
            log(mc, "CHECK particles=" + mc.particleManager.getDebugString());
            log(mc, "CHECK reach=" + Extras.lastReach + " target=" + Extras.target());
        }, 6));
        STEPS.add(new Step("extra_hotbar_mid", () -> MinecraftClient.getInstance().player.getInventory().setSelectedSlot(8), 1));
        STEPS.add(new Step("extra_drops", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            c.lowHealth = false;
            c.itemPhysics = true;
            c.lootBeams = true;
            c.tntTimer = true;
            c.enchantNumbers = true;
            var n = mc.player.networkHandler;
            for (var w : dev.aero.client.hud.ExtraHud.Widget.values()) {
                w.set(c, false);
            }
            n.sendChatCommand("kill @e[type=villager]");
            n.sendChatCommand("gamemode creative");
            n.sendChatCommand("fill ~-6 ~-1 ~-3 ~6 ~-1 ~12 grass_block");
            n.sendChatCommand("fill ~-6 ~ ~-3 ~6 ~8 ~12 air");
            n.sendChatCommand("fill ~-6 ~ ~7 ~6 ~ ~8 short_grass");
            n.sendChatCommand("fill ~-6 ~ ~9 ~6 ~ ~9 poppy");
            n.sendChatCommand("summon item ~1 ~1 ~3 {Item:{id:\"minecraft:totem_of_undying\",count:1}}");
            n.sendChatCommand("summon item ~-1 ~1 ~3 {Item:{id:\"minecraft:diamond_sword\",count:1}}");
            n.sendChatCommand("summon item ~ ~1 ~3 {Item:{id:\"minecraft:enchanted_golden_apple\",count:40}}");
            n.sendChatCommand("summon item ~-2 ~1 ~3 {Item:{id:\"minecraft:obsidian\",count:1}}");
            n.sendChatCommand("summon tnt ~2 ~ ~4 {fuse:95}");
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).isOf(net.minecraft.item.Items.DIAMOND_SWORD)) {
                    mc.player.getInventory().setSelectedSlot(i);
                }
            }
            mc.player.setPitch(30);
            var st = mc.player.getMainHandStack();
            log(mc, "CHECK tooltip " + st.getTooltip(net.minecraft.item.Item.TooltipContext.create(mc.world), mc.player,
                    net.minecraft.item.tooltip.TooltipType.BASIC));
            c.dropGuard = true;
            log(mc, "CHECK drop 1st=" + mc.player.dropSelectedItem(false) + " 2nd=" + mc.player.dropSelectedItem(false));
        }, 40));
        STEPS.add(new Step("extra_drops2", () -> MinecraftClient.getInstance().inGameHud.getChatHud().clear(false), 10));
        STEPS.add(new Step("extra_drops_vanilla", () -> AeroClient.CONFIG.itemPhysics = false, 5));
        STEPS.add(new Step("extra_drops_big", () -> {
            AeroClient.CONFIG.itemPhysics = true;
            AeroClient.CONFIG.itemScale = 2.5f;
            AeroClient.CONFIG.lootBeams = false;
        }, 5));
        STEPS.add(new Step("extra_grass_before", () -> MinecraftClient.getInstance().player.setPitch(10), 90));
        STEPS.add(new Step("extra_grass_fog", () -> {
            var c = AeroClient.CONFIG;
            c.hideGrass = true;
            c.hideFlowers = true;
            c.customFog = true;
            c.customFogColor = 0xFFB060E0;
            c.customFogDistance = 60;
            c.chatHeads = true;
            c.jumpCircles = true;
            MinecraftClient.getInstance().player.networkHandler.sendChatMessage("hello chat heads");
        }, 60));
        STEPS.add(new Step("extra_jump", () -> {
            var mc = MinecraftClient.getInstance();
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            mc.player.setPitch(35);
            mc.player.getAbilities().flying = false;
            mc.player.jump();
        }, 7));
        STEPS.add(new Step("extra_afk", () -> {
            var c = AeroClient.CONFIG;
            c.afkScreen = true;
            c.afkMinutes = 0;
        }, 60));
    }

    private static void buildBenchSteps() {
        STEPS.add(new Step("bench_world", () -> {
            var mc = MinecraftClient.getInstance();
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED); // no AFK cap while benchmarking
            mc.setScreen(null);
        }, Integer.getInteger("aero.benchWorldTicks", 200)));
        STEPS.add(new Step("bench_menu", () -> MinecraftClient.getInstance().setScreen(dev.aero.client.ui.Menus.clickGui(null, false)),
                Integer.getInteger("aero.benchMenuTicks", 200)));
        STEPS.add(new Step("bench_world2", () -> MinecraftClient.getInstance().setScreen(null), 200));
    }

    private static void walk(MinecraftClient mc) {
        var p = mc.player;
        p.setYaw(-60f);
        p.setPitch(20f);
        double nx = p.getX() + Math.sin(Math.toRadians(60)) * 0.22;
        double nz = p.getZ() + Math.cos(Math.toRadians(60)) * 0.22;
        if (flyY == 0) { // above the trees, so the third-person camera never clips into leaves
            flyY = mc.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(nx), (int) Math.floor(nz)) + 14;
        }
        p.getAbilities().flying = true;
        p.setVelocity(0, 0, 0);
        p.setPosition(nx, flyY, nz);
    }

    private static void buildWorldSteps() {
        STEPS.add(new Step("hud_survival", () -> {
            var mc = MinecraftClient.getInstance();
            mc.player.networkHandler.sendChatCommand("gamemode survival");
            var c = AeroClient.CONFIG;
            c.saturationOverlay = true;
            c.totemCounter = true;
            c.armorHud = true;
            mc.player.getInventory().setStack(1, new net.minecraft.item.ItemStack(net.minecraft.item.Items.OBSIDIAN, 64));
            mc.player.getInventory().setStack(2, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ENDER_PEARL, 16));
        }, 60));
        STEPS.add(new Step("fp_default", () -> {
            var mc = MinecraftClient.getInstance();
            mc.player.getInventory().setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
            mc.player.getInventory().setSelectedSlot(0);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        }, 40));
        STEPS.add(new Step("fp_hand_custom", () -> {
            var c = AeroClient.CONFIG;
            c.handTweaks = true;
            c.handStyle = "Custom";
            c.customX = 0.8f;
            c.customY = -0.45f;
            c.mainScale = 1.0f;
        }, 40));
        STEPS.add(new Step("fp_hand_mini", () -> AeroClient.CONFIG.handStyle = "Mini", 40));
        STEPS.add(new Step("tp_damage_on", () -> {
            var mc = MinecraftClient.getInstance();
            AeroClient.CONFIG.handTweaks = false;
            AeroClient.CONFIG.damageTint = true;
            var p = mc.player;
            p.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
            p.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE));
            p.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_LEGGINGS));
            p.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BOOTS));
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            HURT = true;
        }, 30));
        STEPS.add(new Step("tp_damage_off", () -> AeroClient.CONFIG.damageTint = false, 30));
        STEPS.add(new Step("tp_hurt_clear", () -> HURT = false, 5));
        STEPS.add(new Step("tp_nametag", () -> {
            var c = AeroClient.CONFIG;
            var mc = MinecraftClient.getInstance();
            c.nametags = true;
            c.ownNametag = true;
            c.nametagPing = true;
            c.nametagYOffset = 0.15f;
            c.totemPopsOnNametag = true;
            Visuals.onTotemPop(mc.player);
            Visuals.onTotemPop(mc.player);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        }, 40));
        STEPS.add(new Step("fp_shield", () -> {
            var mc = MinecraftClient.getInstance();
            mc.player.equipStack(net.minecraft.entity.EquipmentSlot.OFFHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD));
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        }, 40));
        STEPS.add(new Step("tp_back_cosmetics", () -> {
            var c = AeroClient.CONFIG;
            c.handTweaks = false;
            Cosmetics.equip(Cosmetics.Kind.CAPE, "frost");
            Cosmetics.equip(Cosmetics.Kind.WINGS, "dragon");
            Cosmetics.equip(Cosmetics.Kind.HEAD, "crown");
            Cosmetics.equip(Cosmetics.Kind.PET, "fox");
            MinecraftClient.getInstance().options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }, 60));
        STEPS.add(new Step("tp_front", () -> MinecraftClient.getInstance().options.setPerspective(Perspective.THIRD_PERSON_FRONT), 40));
        STEPS.add(new Step("tp_back_wings_angel_cape", () -> {
            Cosmetics.equip(Cosmetics.Kind.WINGS, "angel");
            Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
            Cosmetics.equip(Cosmetics.Kind.HEAD, "halo");
            Cosmetics.equip(Cosmetics.Kind.PET, "axolotl");
            MinecraftClient.getInstance().options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }, 40));
    }

    private static void worldTick(MinecraftClient mc) {
        ticks++;
        if (ticks % 100 == 0) {
            log(mc, "tick " + ticks + " screen=" + (mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName())
                    + " player=" + (mc.player != null) + " started=" + worldStarted + " ready=" + worldReady + " idx=" + index);
        }
        if (ticks == 20 && System.getProperty("aero.rec") != null) {
            mc.getWindow().setWindowedSize(1600, 900); // website previews
        }
        if (!worldStarted) {
            if (ticks >= 300 && (mc.currentScreen instanceof TitleScreen || mc.currentScreen instanceof dev.aero.client.ui.AeroTitleScreen)) {
                worldStarted = true;
                var info = new net.minecraft.world.level.LevelInfo("AeroDev" + (System.currentTimeMillis() % 100000),
                        net.minecraft.world.GameMode.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true,
                        new net.minecraft.world.rule.GameRules(net.minecraft.resource.featuretoggle.FeatureFlags.DEFAULT_ENABLED_FEATURES),
                        net.minecraft.resource.DataConfiguration.SAFE_MODE);
                try {
                    mc.createIntegratedServerLoader().createAndStart("AeroDev" + (System.currentTimeMillis() % 100000), info,
                            net.minecraft.world.gen.GeneratorOptions.DEMO_OPTIONS,
                            net.minecraft.world.gen.WorldPresets::createDemoOptions, new TitleScreen());
                    log(mc, "creating world");
                } catch (Throwable t) {
                    log(mc, "create failed: " + t);
                }
            }
            return;
        }
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (worldReady++ < 260) {
            return;
        }
        if (!primed) {
            primed = true;
            STEPS.get(0).setup().run();
            wait = STEPS.get(0).waitTicks();
            return;
        }
        if (WALK && mc.player != null) {
            walk(mc);
        }
        if (FIGHT && mc.player != null) {
            fightTick(mc);
        }
        if (STEPS.get(index).name().startsWith("fight")) {
            fpsSum += mc.getCurrentFps();
            fpsN++;
        }
        if (HURT && mc.player != null) {
            mc.player.hurtTime = 8;
            mc.player.maxHurtTime = 10;
        }
        if (STEPS.get(index).name().startsWith("rec_")) {
            recTick(mc, STEPS.get(index).name());
        }
        if (--wait > 0) {
            return;
        }
        recFrame = 0;
        Step cur = STEPS.get(index);
        log(mc, "shot " + cur.name() + " armorBegin=" + DamageTintState.armorBegin + " equipHits=" + DamageTintState.equipHits + " equipHurt=" + DamageTintState.equipHurtHits);
        if (cur.name().startsWith("fight")) {
            log(mc, "FIGHT " + cur.name() + " avgFps=" + Math.round(fpsSum / Math.max(1, fpsN)));
            fpsSum = 0;
            fpsN = 0;
        }
        if (cur.name().startsWith("bench")) {
            log(mc, "BENCH " + cur.name() + " fps=" + mc.getCurrentFps());
        }
        shot(mc, cur.name());
        index++;
        if (index >= STEPS.size()) {
            mc.scheduleStop();
            return;
        }
        Step next = STEPS.get(index);
        next.setup().run();
        wait = next.waitTicks();
    }

    // ---- gui mode ---------------------------------------------------------------------------

    private static int stage = -1;
    private static ClickGuiModern gui;
    private static final String[] NAMES = System.getProperty("aero.names") != null ? System.getProperty("aero.names").split(",") : new String[]{"a_modules", "b_totem", "b2_crosshair", "b3_active", "c_search", "d_wardrobe", "d2_wings", "w_bat", "w_butterfly", "w_mech", "w_crystal",
            "w_neon", "w_phoenix", "w_seraph", "w_phantom", "x_kasa", "x_wizard", "x_tophat", "x_santa", "x_headphones", "d3_trails", "e_store", "f_rewards",
            "g_badges", "h_friends", "i_profiles", "i2_settings", "i3_design", "i4_rainy", "j_title", "k_conflicts", "l_items"};

    private static void packsTick(MinecraftClient mc) {
        if (ticks == 300) {
            mc.setScreen(new net.minecraft.client.gui.screen.option.OptionsScreen(new TitleScreen(), mc.options));
        } else if (ticks == 330) {
            for (var child : mc.currentScreen.children()) {
                if (child instanceof net.minecraft.client.gui.widget.ButtonWidget b && b.getMessage().getString().startsWith("Resource Packs")) {
                    b.onPress(null);
                    log(mc, "pressed Resource Packs");
                }
            }
        } else if (ticks == 400) {
            log(mc, "packs screen=" + (mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getName()));
            shot(mc, "l_packs");
        } else if (ticks == 440) {
            mc.scheduleStop();
        }
    }

    private static void guiTick(MinecraftClient mc) {
        if (++ticks == 20 && System.getProperty("aero.big") != null) {
            mc.getWindow().setWindowedSize(1600, 900);
        }
        if (ticks < 300) {
            return;
        }
        if (System.getProperty("aero.packs") != null) { // Options -> Resource Packs, as a player clicks it
            packsTick(mc);
            return;
        }
        if (stage == -1 && (mc.currentScreen instanceof TitleScreen || mc.currentScreen instanceof dev.aero.client.ui.AeroTitleScreen)) {
            String tk = System.getProperty("aero.token");
            if (tk != null) {
                dev.aero.client.social.AeroApi.devToken(tk);
            }
            dev.aero.client.social.Shards.refresh(true);
            gui = new ClickGuiModern(null, false);
            mc.setScreen(gui);
            stage = 0;
            wait = 40;
            return;
        }
        if (stage == -1) {
            return; // still loading
        }
        if (--wait > 0) {
            return;
        }
        System.out.println("[DevShot] shot " + NAMES[stage]);
        shot(mc, NAMES[stage]);
        stage++;
        wait = 40;
        if (stage >= NAMES.length) {
            mc.scheduleStop();
            return;
        }
        String step = NAMES[stage];
        if (mc.currentScreen != gui && !step.matches("[jkl]_.*")) { // a stray real click may have left the menu
            mc.setScreen(gui);
        }
        if (step.startsWith("m_")) { // any module by name, with _ for spaces
            gui.debugSelectByName(step.substring(2).replace('_', ' '));
            return;
        }
        if (step.startsWith("th_")) {
            for (var t : dev.aero.client.ui.Themes.THEMES) {
                if (t.name().equals(step.substring(3).replace('_', ' '))) {
                    AeroClient.CONFIG.uiTheme = t.name();
                    AeroClient.CONFIG.uiAccent = t.accent();
                    AeroClient.CONFIG.uiAccent2 = 0;
                }
            }
            return;
        }
        if (step.startsWith("fx_")) { // only the named effects, e.g. fx_Snow+Stars
            var on = List.of(step.substring(3).replace('_', ' ').split("\\+"));
            for (var e : dev.aero.client.ui.MenuEffects.EFFECTS) {
                e.set().accept(AeroClient.CONFIG, on.contains(e.name()));
            }
            AeroClient.CONFIG.menuEffects = !on.contains("Off");
            return;
        }
        if (step.startsWith("j_sky_")) { // Aero title screen with a sky, e.g. j_sky_Dusk
            AeroClient.CONFIG.titleSky = step.substring(6);
            AeroClient.CONFIG.menuEffects = AeroClient.CONFIG.menuEffectsTitle = true;
            AeroClient.CONFIG.aeroTitleScreen = true;
            mc.setScreen(new dev.aero.client.ui.AeroTitleScreen());
            return;
        }
        if (step.startsWith("j_van_")) { // the vanilla title screen
            AeroClient.CONFIG.titleSky = step.substring(6);
            AeroClient.CONFIG.menuEffects = AeroClient.CONFIG.menuEffectsTitle = true;
            AeroClient.CONFIG.aeroTitleScreen = false;
            mc.setScreen(new TitleScreen());
            return;
        }
        if (step.equals("j_titleoff")) {
            AeroClient.CONFIG.menuEffectsTitle = false;
            return;
        }
        if (step.startsWith("scroll")) {
            gui.mouseScrolled(mc.getWindow().getScaledWidth() * 0.6, mc.getWindow().getScaledHeight() * 0.5, 0, -Integer.parseInt(step.substring(6)));
            return;
        }
        if (step.startsWith("click_")) { // click_x_y in 1600x900 screenshot pixels
            String[] p = step.split("_");
            gui.mouseClicked(new net.minecraft.client.gui.Click(Integer.parseInt(p[1]) / 1600.0 * mc.getWindow().getScaledWidth(),
                    Integer.parseInt(p[2]) / 900.0 * mc.getWindow().getScaledHeight(), new net.minecraft.client.input.MouseInput(0, 0)), false);
            var on = new StringBuilder();
            for (var e : dev.aero.client.ui.MenuEffects.EFFECTS) {
                on.append(e.get().apply(AeroClient.CONFIG) ? e.name() + " " : "");
            }
            log(mc, "CHECK click " + step + " effects=" + AeroClient.CONFIG.menuEffects + " title=" + AeroClient.CONFIG.menuEffectsTitle + " on: " + on);
            return;
        }
        if (step.startsWith("style_")) {
            AeroClient.CONFIG.buttonStyle = step.substring(6);
            gui.debugTab(3, 0);
            return;
        }
        if (step.startsWith("x_")) { // hats
            Cosmetics.equip(Cosmetics.Kind.WINGS, "none");
            Cosmetics.equip(Cosmetics.Kind.HEAD, step.substring(2));
            gui.debugTab(1, 2);
            return;
        }
        if (step.startsWith("w_")) {
            Cosmetics.equip(Cosmetics.Kind.WINGS, step.substring(2));
            gui.debugTab(1, 1);
            return;
        }
        switch (step) {
            case "b_totem" -> gui.debugSelectByName("Totem Counter");
            case "b2_crosshair" -> gui.debugSelectByName("Crosshair");
            case "b3_active" -> gui.debugFilter(1);
            case "c_search" -> gui.debugSearch("totem");
            case "d_wardrobe" -> gui.debugTab(1, 0);
            case "d2_wings" -> {
                Cosmetics.equip(Cosmetics.Kind.WINGS, System.getProperty("aero.wings", "dragon"));
                gui.debugTab(1, 1);
            }
            case "d3_trails" -> {
                Cosmetics.equip(Cosmetics.Kind.TRAIL, "rainbow");
                gui.debugTab(1, 3);
            }
            case "e_store" -> gui.debugTab(1, 101);
            case "f_rewards" -> gui.debugTab(1, 102);
            case "g_badges" -> gui.debugTab(1, 103);
            case "h_friends" -> gui.debugTab(2, 0);
            case "i_profiles" -> gui.debugTab(5, 0);
            case "i2_settings" -> gui.debugTab(4, 0);
            case "i3_design" -> gui.debugTab(3, 0);
            case "i4_rainy" -> {
                AeroClient.CONFIG.uiTheme = "Rainy";
                AeroClient.CONFIG.uiAccent = 0xFF7AA7E0;
                gui.debugFilter(0);
            }
            case "j_title" -> mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
            case "k_conflicts" -> {
                java.nio.file.Path p = java.nio.file.Path.of("x.jar");
                mc.setScreen(dev.aero.client.ui.ConflictScreen.preview(mc.currentScreen, java.util.List.of(
                        new ModConflicts.Conflict("Marlow's Crystal Optimizer", "marlowcrystal", "Optimizer", p),
                        new ModConflicts.Conflict("Anchor Optimizer", "anchoroptimizer", "Optimizer", p),
                        new ModConflicts.Conflict("Shield Status", "shieldstatus", "Shield Tweaks", p),
                        new ModConflicts.Conflict("TierTagger", "tier-tagger", "TierTagger", p),
                        new ModConflicts.Conflict("AppleSkin", "appleskin", "Saturation Overlay", p))));
            }
            case "l_items" -> {
                AeroClient.CONFIG.highlightCustom = "minecraft:totem_of_undying=FFD93D,minecraft:end_crystal=FF6BD5,minecraft:diamond_sword=4FD8FF,minecraft:cobweb=FFFFFF";
                mc.setScreen(new dev.aero.client.ui.ItemHighlightScreen(null));
            }
            default -> {
            }
        }
    }
}
