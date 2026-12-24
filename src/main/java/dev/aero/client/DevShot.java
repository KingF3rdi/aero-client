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
            } else if (System.getProperty("aero.host") != null) {
                six("host", 20 * 100, mc -> {
                    mc.options.pauseOnLostFocus = false;
                    AeroClient.CONFIG.fightRecap = true;
                    mc.getServer().setOnlineMode(false);
                    log(mc, "CHECK host open " + mc.getServer().openToLan(net.minecraft.world.GameMode.SURVIVAL, true, 25599));
                });
                ClientTickEvents.END_CLIENT_TICK.register(DevShot::hostTick);
            } else if (System.getProperty("aero.join") != null) {
                if ("shield".equals(System.getProperty("aero.join"))) {
                    buildShieldSteps();
                } else {
                    buildJoinSteps();
                }
                ClientTickEvents.END_CLIENT_TICK.register(DevShot::joinTick);
                return;
            } else if (System.getProperty("aero.film") != null) {
                buildFilmSteps();
            } else if (System.getProperty("aero.clip") != null) {
                buildClipSteps();
            } else if (System.getProperty("aero.keys") != null) {
                buildKeySteps();
            } else if (System.getProperty("aero.look") != null) {
                buildLookSteps();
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

    // ---- two clients: -Daero.world=1 -Daero.host=1 opens a world to LAN, -Daero.world=1 -Daero.join=1 plays on it ----

    private static final List<Object[]> JOIN = new ArrayList<>();
    private static int joinAt;
    private static int joinWait;
    private static int joinTicks;
    private static int hurtSeen;
    private static int hostHits;
    private static boolean attacking;
    private static boolean blankSent;
    private static FightRecap.Result seenCard;

    /** The host hits back every two seconds, and both sides count the hits that landed on them. */
    private static void hostTick(MinecraftClient mc) {
        if (mc.player == null) {
            return;
        }
        countHurt(mc);
        if (Files.exists(mc.runDirectory.toPath().resolve("stop"))) { // the other client is done
            mc.scheduleStop();
        }
        if (mc.player.isDead()) {
            if (!blankSent) { // like a PvP server: blank names in the tab list, then a kill message that ends in a letter
                blankSent = true;
                var server = mc.getServer();
                server.execute(() -> {
                    var real = server.getPlayerManager().getPlayerList().get(0);
                    var fake = new net.minecraft.server.network.ServerPlayerEntity(server, server.getOverworld(),
                            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), ""), net.minecraft.network.packet.c2s.common.SyncedClientOptions.createDefault());
                    fake.networkHandler = real.networkHandler;
                    server.getPlayerManager().sendToAll(new net.minecraft.network.packet.s2c.play.PlayerListS2CPacket(
                            java.util.EnumSet.of(net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.Action.ADD_PLAYER), List.of(fake)));
                    server.getPlayerManager().broadcast(net.minecraft.text.Text.literal("You killed Steve"), false);
                });
            }
            mc.player.requestRespawn();
            return;
        }
        boolean shield = mc.player.getMainHandStack().isOf(net.minecraft.item.Items.SHIELD);
        var off = mc.player.getOffHandStack();
        boolean eats = off.isOf(net.minecraft.item.Items.SHIELD); // apple or sword in the main hand
        mc.options.useKey.setPressed(shield || eats);
        if ((shield || eats) && mc.currentScreen != null) {
            mc.setScreen(null);
        }
        if (++joinTicks % 40 == 0 && !shield && !eats) {
            for (var p : mc.world.getPlayers()) {
                if (p != mc.player && p.distanceTo(mc.player) < 5 && !p.isDead() && hostHits > 0) {
                    mc.interactionManager.attackEntity(mc.player, p);
                }
            }
        }
    }

    private static void countHurt(MinecraftClient mc) {
        if (mc.player.hurtTime > hurtSeen) {
            hostHits++;
        }
        hurtSeen = mc.player.hurtTime;
        var card = FightRecap.card(mc);
        if (card != null && card != seenCard) {
            seenCard = card;
            log(mc, "CHECK card " + card.result() + " vs " + card.foe() + " hits=" + card.hits() + " taken=" + card.taken() + " combo=" + card.combo()
                    + " reach=" + card.reach() + " pops own=" + card.ownPops() + " foe=" + card.foePops() + " sec=" + card.seconds() + " | hurt counted here=" + hostHits);
        }
    }

    private static void join(String name, java.util.function.Predicate<MinecraftClient> ready, int settle, java.util.function.Consumer<MinecraftClient> run) {
        JOIN.add(new Object[]{name, ready, settle, run});
    }

    @SuppressWarnings("unchecked")
    private static void joinTick(MinecraftClient mc) {
        if (mc.player != null) {
            countHurt(mc);
            var foe = foe(mc);
            if (attacking && foe != null && ++joinTicks % 14 == 0 && !foe.isDead()) {
                mc.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, foe.getEyePos());
                mc.interactionManager.attackEntity(mc.player, foe);
                mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            }
        }
        if (joinAt >= JOIN.size()) {
            mc.scheduleStop();
            return;
        }
        Object[] step = JOIN.get(joinAt);
        joinWait++;
        if (joinWait > 700) {
            log(mc, "CHECK FAIL timeout before " + step[0]);
            mc.scheduleStop();
            joinAt = JOIN.size();
            return;
        }
        if (!((java.util.function.Predicate<MinecraftClient>) step[1]).test(mc)) {
            step[2] = Math.max((int) step[2], 1);
            return;
        }
        if ((int) step[2] > 0) {
            step[2] = (int) step[2] - 1;
            return;
        }
        if (joinAt > 0) {
            shot(mc, "join_" + JOIN.get(joinAt - 1)[0]);
        }
        ((java.util.function.Consumer<MinecraftClient>) step[3]).accept(mc);
        joinAt++;
        joinWait = 0;
    }

    private static net.minecraft.client.network.AbstractClientPlayerEntity foe(MinecraftClient mc) {
        return mc.world == null ? null : mc.world.getPlayers().stream().filter(p -> p != mc.player).findFirst().orElse(null);
    }

    private static void connect(MinecraftClient mc) {
        net.minecraft.client.gui.screen.multiplayer.ConnectScreen.connect(new TitleScreen(), mc, net.minecraft.client.network.ServerAddress.parse("localhost:25599"),
                new net.minecraft.client.network.ServerInfo("test", "localhost:25599", net.minecraft.client.network.ServerInfo.ServerType.OTHER), false, null);
    }

    private static void mouseKey(MinecraftClient mc, int button, boolean down) { // 4 or 5, as a real window message
        long hwnd = org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().getHandle());
        org.lwjgl.system.windows.User32.PostMessage(hwnd, down ? 0x20B : 0x20C, (long) (button - 3) << 16, 0);
    }

    private static String setup() {
        var c = AeroClient.CONFIG;
        return "zoom=" + c.zoom + " cps=" + c.cpsHud + " preset=" + (c.fightPresets ? c.fightPreset : "Off") + " cape=" + c.equippedCape;
    }

    private static void openPage(MinecraftClient mc, int page) {
        var gui = new dev.aero.client.ui.ClickGuiModern(null, false);
        mc.setScreen(gui);
        gui.debugTab(page, 0);
    }

    private static void buildJoinSteps() {
        java.util.function.Predicate<MinecraftClient> title = mc -> mc.player == null && mc.getOverlay() == null && mc.currentScreen != null;
        java.util.function.Predicate<MinecraftClient> game = mc -> mc.player != null && mc.world != null && mc.currentScreen == null && foe(mc) != null;
        java.util.function.Predicate<MinecraftClient> any = mc -> true;
        join("connect", title, 40, mc -> {
            var c = AeroClient.CONFIG;
            mc.getWindow().setWindowedSize(1600, 900);
            mc.options.pauseOnLostFocus = false;
            c.zoom = true;
            c.cpsHud = false;
            c.fightPresets = false;
            c.fightRecap = true;
            c.targetHud = true;
            c.equippedCape = "none";
            c.saveAsProfile("Aero Test");
            c.zoom = false; // the normal setup differs from the profile here
            c.save();
            log(mc, "CHECK normal " + setup());
            connect(mc);
        });
        join("profiles", game, 60, mc -> openPage(mc, 5));
        join("picked", any, 20, mc -> clickAt(mc, 500, 330)); // the first saved profile
        join("changed", any, 20, mc -> {
            log(mc, "CHECK picked on " + ServerProfiles.server() + " " + setup());
            var c = AeroClient.CONFIG;
            c.cpsHud = true; // a change made on the server
            c.equippedCape = "frost"; // belongs to the player
            dev.aero.client.module.FightPresets.next(c, AeroClient.MODULES.all);
            c.save();
        });
        join("left", any, 20, mc -> mc.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true)));
        join("left2", any, 10, mc -> { // the real Disconnect button
            for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(mc.currentScreen)) {
                if (w.getMessage().getString().equals(net.minecraft.text.Text.translatable("menu.disconnect").getString())) {
                    ((net.minecraft.client.gui.widget.PressableWidget) w).onPress(new net.minecraft.client.input.MouseInput(0, 0));
                    return;
                }
            }
            log(mc, "CHECK FAIL no disconnect button");
        });
        join("again", title, 40, mc -> {
            log(mc, "CHECK left " + setup() + " | profile keeps cps=" + dev.aero.client.config.ClientConfig.loadProfile("Aero Test").cpsHud);
            connect(mc);
        });
        join("back", game, 12, mc -> log(mc, "CHECK joined again " + setup()));
        join("mouse_wait", any, 10, mc -> openPage(mc, 6));
        join("keys", any, 20, mc -> { // zoom to mouse 4, freelook to the same, the menu to mouse 5
            var all = AeroClient.MODULES.all;
            AeroClient.CONFIG.freelook = true;
            ((dev.aero.client.ui.ClickGuiScreenLegacy) mc.currentScreen).debugKey("Zoom/Zoom key");
            mouseKey(mc, 4, true);
            mouseKey(mc, 4, false);
        });
        join("keys2", any, 10, mc -> {
            ((dev.aero.client.ui.ClickGuiScreenLegacy) mc.currentScreen).debugKey("Freelook/Freelook key");
            mouseKey(mc, 4, true);
            mouseKey(mc, 4, false);
        });
        join("keys3", any, 10, mc -> {
            ((dev.aero.client.ui.ClickGuiScreenLegacy) mc.currentScreen).debugKey("menu");
            mouseKey(mc, 5, true);
            mouseKey(mc, 5, false);
        });
        join("clash", any, 10, mc -> {
            var c = AeroClient.CONFIG;
            log(mc, "CHECK keys zoom=" + Keys.label(c.zoomKey) + " freelook=" + Keys.label(c.freelookKey) + " menu=" + Keys.label(AeroClient.menuKeyCode()));
        });
        join("closed", any, 10, mc -> {
            AeroClient.CONFIG.freelook = false;
            mc.setScreen(null);
            mouseKey(mc, 4, true);
        });
        join("zoomed", any, 20, mc -> {
            log(mc, "CHECK mouse 4 zooms " + Visuals.zooming());
            mouseKey(mc, 4, false);
            mouseKey(mc, 5, true);
        });
        join("opened", any, 10, mc -> {
            log(mc, "CHECK mouse 5 opens " + (mc.currentScreen == null ? "nothing" : mc.currentScreen.getClass().getSimpleName()));
            mouseKey(mc, 5, false);
            AeroClient.setMenuKey(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
            mc.setScreen(null);
        });
        join("ready", game, 10, mc -> {
            var n = mc.player.networkHandler;
            String foe = foe(mc).getName().getString();
            n.sendChatCommand("gamemode survival @a");
            n.sendChatCommand("time set noon");
            n.sendChatCommand("tp @s " + foe);
            n.sendChatCommand("execute at " + foe + " run fill ~-3 ~-1 ~-3 ~3 ~3 ~3 glass hollow"); // nobody gets knocked away
            n.sendChatCommand("item replace entity " + foe + " weapon.offhand with totem_of_undying");
            n.sendChatCommand("item replace entity @s hotbar.0 with iron_sword");
            n.sendChatCommand("effect give @s resistance 60 1 true");
            n.sendChatCommand("execute at " + foe + " run tp @s ~2 ~ ~");
            mc.player.getInventory().setSelectedSlot(0);
        });
        join("fight", any, 30, mc -> attacking = true);
        join("mid", any, 45, mc -> { });
        join("card", mc -> seenCard != null, 8, mc -> attacking = false);
        join("card_gone", any, 200, mc -> log(mc, "CHECK card gone " + (FightRecap.card(mc) == null)));
        join("end", any, 1, mc -> mc.scheduleStop());
    }

    private static final int[] SHIELD_SOUNDS = new int[2];

    private static String shieldState(MinecraftClient mc) {
        var f = foe(mc);
        String s = f == null ? "no foe" : "using=" + f.isUsingItem() + " active=" + f.getActiveItem() + " blocking=" + f.isBlocking()
                + " red=" + Visuals.shieldDisabled(f) + " pops=" + Visuals.totemPopsFor(f.getUuid());
        s += " | sounds block=" + SHIELD_SOUNDS[0] + " break=" + SHIELD_SOUNDS[1];
        SHIELD_SOUNDS[0] = SHIELD_SOUNDS[1] = 0;
        return s;
    }

    private static void hitFoe(MinecraftClient mc) {
        var f = foe(mc);
        mc.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, f.getEyePos());
        mc.interactionManager.attackEntity(mc.player, f);
        mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
    }

    /** -Daero.join=shield: the host holds a shield up; blocking pose, sounds, disabled color and totem pops as the other player sees them. */
    private static void buildShieldSteps() {
        java.util.function.Predicate<MinecraftClient> title = mc -> mc.player == null && mc.getOverlay() == null && mc.currentScreen != null;
        java.util.function.Predicate<MinecraftClient> game = mc -> mc.player != null && mc.world != null && mc.currentScreen == null && foe(mc) != null;
        java.util.function.Predicate<MinecraftClient> any = mc -> true;
        String[] foe = new String[1];
        java.util.function.BiConsumer<MinecraftClient, String> cmd = (mc, s) -> mc.player.networkHandler.sendChatCommand(s.replace("FOE", foe[0]));
        join("s_connect", title, 40, mc -> {
            var c = AeroClient.CONFIG;
            mc.getWindow().setWindowedSize(1600, 900);
            mc.options.pauseOnLostFocus = false;
            c.shieldTweaks = true;
            c.shieldReady = c.shieldBlocking = c.shieldDisabled = false;
            c.totemCounter = true;
            c.chatHeads = true;
            OptimizerMods.setEnabled("shieldfixes", false);
            mc.getSoundManager().registerListener((sound, set, range) -> {
                String id = sound.getId().getPath();
                if (id.startsWith("item.shield.b")) {
                    SHIELD_SOUNDS[id.endsWith("break") ? 1 : 0]++;
                }
            });
            connect(mc);
        });
        join("s_arena", game, 40, mc -> {
            foe[0] = foe(mc).getName().getString();
            cmd.accept(mc, "gamemode survival @a");
            cmd.accept(mc, "time set noon");
            cmd.accept(mc, "execute at FOE run fill ~-4 ~-1 ~-4 ~4 ~4 ~4 glass hollow");
            cmd.accept(mc, "effect give @a resistance 90 1 true");
            cmd.accept(mc, "item replace entity FOE weapon.mainhand with shield");
            cmd.accept(mc, "item replace entity FOE weapon.offhand with totem_of_undying");
            cmd.accept(mc, "item replace entity @s hotbar.0 with iron_sword");
            cmd.accept(mc, "item replace entity @s hotbar.1 with iron_axe");
            cmd.accept(mc, "execute as FOE at @s run tp @s ~ ~ ~ 0 0");
            cmd.accept(mc, "execute at FOE run tp @s ~ ~ ~2.5 180 0");
            mc.player.getInventory().setSelectedSlot(0);
        });
        join("s_off_hit", any, 40, mc -> { log(mc, "CHECK off, before hit " + shieldState(mc)); hitFoe(mc); });
        join("s_off_after", any, 25, mc -> { log(mc, "CHECK off, after hit " + shieldState(mc)); cmd.accept(mc, "gamemode creative @s"); cmd.accept(mc, "tp @s ~400 ~60 ~"); });
        join("s_away", any, 40, mc -> { log(mc, "CHECK away " + shieldState(mc)); cmd.accept(mc, "gamemode survival @s"); cmd.accept(mc, "execute at FOE run tp @s ~ ~ ~2.5 180 0"); });
        join("s_off_back", game, 40, mc -> { log(mc, "CHECK off, back in range " + shieldState(mc)); OptimizerMods.setEnabled("shieldfixes", true); });
        join("s_on_back", any, 10, mc -> { log(mc, "CHECK on, back in range " + shieldState(mc)); hitFoe(mc); });
        join("s_on_hit", any, 25, mc -> { log(mc, "CHECK on, after hit 1 " + shieldState(mc)); hitFoe(mc); });
        join("s_on_hit2", any, 25, mc -> {
            log(mc, "CHECK on, after hit 2 " + shieldState(mc));
            AeroClient.CONFIG.shieldDisabled = true;
        });
        for (int i = 0; i < 4; i++) { // half a second apart
            join("s_fast" + i, any, i == 0 ? 20 : 10, mc -> hitFoe(mc));
        }
        join("s_fast_end", any, 15, mc -> {
            log(mc, "CHECK 4 fast hits " + shieldState(mc));
            OptimizerMods.setEnabled("shieldfixes", false);
            cmd.accept(mc, "item replace entity FOE weapon.offhand with shield");
            cmd.accept(mc, "item replace entity FOE weapon.mainhand with golden_apple 4");
        });
        join("s_eat", any, 15, mc -> { log(mc, "CHECK eating " + shieldState(mc)); cmd.accept(mc, "item replace entity FOE weapon.mainhand with iron_sword"); });
        join("s_eat_off", any, 20, mc -> { log(mc, "CHECK apple to shield, off " + shieldState(mc)); OptimizerMods.setEnabled("shieldfixes", true); });
        join("s_eat_on", any, 10, mc -> {
            log(mc, "CHECK apple to shield, on " + shieldState(mc));
            ((dev.aero.client.mixin.ActiveItemAccessor) foe(mc)).aero$setLivingFlag(2, false); // a server naming the wrong hand
            ((dev.aero.client.mixin.ActiveItemAccessor) foe(mc)).aero$setActiveItem(net.minecraft.item.ItemStack.EMPTY);
        });
        join("s_wrong_hand", any, 5, mc -> {
            log(mc, "CHECK wrong hand, on " + shieldState(mc));
            cmd.accept(mc, "item replace entity FOE weapon.offhand with totem_of_undying");
            cmd.accept(mc, "item replace entity FOE weapon.mainhand with shield");
            mc.player.getInventory().setSelectedSlot(1);
        });
        join("s_axe", any, 30, mc -> hitFoe(mc));
        join("s_red", any, 15, mc -> { log(mc, "CHECK on, after axe " + shieldState(mc)); cmd.accept(mc, "damage FOE 500"); });
        join("s_pop1", any, 60, mc -> {
            log(mc, "CHECK after pop " + shieldState(mc));
            cmd.accept(mc, "item replace entity FOE weapon.offhand with totem_of_undying");
            cmd.accept(mc, "team add hidden");
            cmd.accept(mc, "team modify hidden nametagVisibility never");
            cmd.accept(mc, "team join hidden FOE");
            cmd.accept(mc, "execute at FOE run summon text_display ~ ~ ~ {text:'FOE',billboard:'center',Tags:['nt'],transformation:{translation:[0f,0.3f,0f],scale:[1f,1f,1f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
            cmd.accept(mc, "ride @e[tag=nt,limit=1] mount FOE");
        });
        join("s_float", any, 20, mc -> cmd.accept(mc, "damage FOE 500"));
        join("s_pop2", any, 60, mc -> { log(mc, "CHECK after pop 2, floating name " + shieldState(mc)); cmd.accept(mc, "damage FOE 500"); });
        join("s_dead", any, 30, mc -> log(mc, "CHECK after death " + shieldState(mc) + " | blank tab names="
                + mc.getNetworkHandler().getPlayerList().stream().filter(e -> e.getProfile().name().isEmpty()).count()));
        join("s_tier", game, 5, mc -> {
            var c = AeroClient.CONFIG;
            c.nametags = c.ownNametag = c.tierTagger = c.tierShowOwn = true;
            c.tierList = "Mctiers";
            c.tierGamemode = "vanilla";
            Visuals.tierTag(java.util.UUID.fromString("06ec3577-3299-45fa-bbdf-613b1f86c8ab")); // a public top player: really asks the site
            Visuals.debugTiers(mc.getSession().getUuidOrNull(), java.util.Map.of("sword", "LT3", "axe", "HT4"));
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
        });
        join("s_own", any, 40, mc -> {
            var t = Visuals.tierTag(java.util.UUID.fromString("06ec3577-3299-45fa-bbdf-613b1f86c8ab"));
            log(mc, "CHECK tier from site=" + (t == null ? null : t.getString()) + " own=" + Visuals.tierTag(mc.player.getUuid()).getString() + " own floats=" + Visuals.ownNameFloats());
            String me = mc.player.getName().getString();
            cmd.accept(mc, "execute at @s run summon text_display ~ ~2.3 ~ {text:'" + me + "',billboard:'center'}");
        });
        join("s_own_float", any, 20, mc -> log(mc, "CHECK with a server name: own floats=" + Visuals.ownNameFloats()));
        join("s_end", any, 1, mc -> mc.scheduleStop());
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
    private static double flyY, walkX, walkZ;

    /** Looks are photographed on a platform in the sky: nothing in the way, always the same light. */
    private static boolean stage() {
        return System.getProperty("aero.hats") != null || System.getProperty("aero.trails") != null || System.getProperty("aero.film") != null;
    }

    private static void buildStage(String time) {
        STEPS.add(new Step("stage", () -> {
            var net = MinecraftClient.getInstance().player.networkHandler;
            MinecraftClient.getInstance().options.pauseOnLostFocus = false;
            net.sendChatCommand("time set " + time);
            net.sendChatCommand("gamerule advance_time false");
            net.sendChatCommand("tp @s ~ 201 ~ 0 0");
            MinecraftClient.getInstance().player.getAbilities().flying = true;
        }, 30));
        STEPS.add(new Step("stage2", () -> {
            var net = MinecraftClient.getInstance().player.networkHandler;
            net.sendChatCommand("fill ~-15 200 ~-15 ~15 200 ~15 gray_concrete");
            net.sendChatCommand("tp @s ~ 201 ~ 0 0");
            log(MinecraftClient.getInstance(), "stage at " + MinecraftClient.getInstance().player.getEntityPos());
        }, 15));
    }

    /** -Daero.trails=1: walk forward in third person with each trail (and a few wings) equipped. */
    private static void buildTrailSteps() {
        String[] trails = System.getProperty("aero.trails").length() > 2 ? System.getProperty("aero.trails").split(",")
                : "silk,neonwall,comet,storm,flame,aurora,galaxy,butterflies,circle,rainbow,helix,steps,sakura,stars,heart,snow,aura,rings,magma,void,plasma,spirit,gold,spark".split(",");
        buildStage("13000");
        String[] wings = {"none", "none", "feather", "none", "none", "angel", "none", "none"};
        for (int i = 0; i < trails.length; i++) {
            String tr = trails[i];
            String wi = wings[i % wings.length];
            STEPS.add(new Step("trail_" + tr + "_" + wi, () -> {
                var mc = MinecraftClient.getInstance();
                WALK = true;
                mc.options.hudHidden = true;
                Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
                Cosmetics.equip(Cosmetics.Kind.PET, "none");
                Cosmetics.equip(Cosmetics.Kind.TRAIL, tr);
                Cosmetics.equip(Cosmetics.Kind.WINGS, wi);
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }, 34));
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
        buildStage("6000");
        // head,face per look
        String[] list = System.getProperty("aero.hats").length() > 2 ? System.getProperty("aero.hats").split(";") : ("straw,none;ronin,none;sunhat,round;kasa,none;halo,aviator;horns,none;"
                + "crown,star;cat,heart;tophat,pixel;wizard,none;party,threed;santa,none;cowboy,shades;beanie,goggles;cap,visor;headphones,shades;flower,heart;bunny,round").split(";");
        for (String one : list) {
            String[] look = one.split(",");
            STEPS.add(new Step("hat_" + look[0] + "_" + look[1], () -> {
                var mc = MinecraftClient.getInstance();
                mc.options.hudHidden = true;
                Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
                Cosmetics.equip(Cosmetics.Kind.WINGS, "none");
                Cosmetics.equip(Cosmetics.Kind.PET, "none");
                Cosmetics.equip(Cosmetics.Kind.HEAD, look[0]);
                Cosmetics.equip(Cosmetics.Kind.FACE, look[1]);
                Cosmetics.equip(Cosmetics.Kind.TRAIL, "none");
                mc.options.getFov().setValue(30);
                mc.player.setPitch(6);
                mc.player.setYaw(25);
                mc.player.setHeadYaw(50);
                mc.player.setBodyYaw(50);
                mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            }, 10));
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

    private static void clipClick(MinecraftClient mc, String label, String dragTo) {
        if (!(mc.currentScreen instanceof dev.aero.client.ui.ClipScreen s) || s.debugSpot(label) == null) {
            log(mc, "CHECK FAIL no button " + label);
            return;
        }
        var in = new net.minecraft.client.input.MouseInput(0, 0);
        int[] at = s.debugSpot(label);
        s.mouseClicked(new net.minecraft.client.gui.Click(at[0], at[1], in), false);
        if (dragTo != null) {
            at = s.debugSpot(dragTo);
            s.mouseDragged(new net.minecraft.client.gui.Click(at[0], at[1], in), 1, 0);
        }
        s.mouseReleased(new net.minecraft.client.gui.Click(at[0], at[1], in));
    }

    // ---- launch film (-Daero.world=1 -Daero.film=1): scenes recorded with the client's own clips ----

    private static java.util.function.DoubleConsumer FILM;
    private static long filmAt;

    /** One scene: set it up, then move the camera every frame (seconds since the scene began). */
    private static void film(String name, double seconds, java.util.function.Consumer<MinecraftClient> run, java.util.function.DoubleConsumer frame) {
        STEPS.add(new Step("film_" + name, () -> {
            var mc = MinecraftClient.getInstance();
            mc.inGameHud.getChatHud().clear(false);
            run.accept(mc);
            FILM = frame;
            filmAt = System.nanoTime();
            log(mc, "FILM " + name + " " + filmAt / 1_000_000);
        }, (int) Math.round(seconds * 20)));
    }

    private static void camera(double yaw, double pitch) {
        Freelook.active = true;
        Freelook.yaw = (float) yaw;
        Freelook.pitch = (float) pitch;
    }

    /** The direction the walking player looks, smooth between two ticks. */
    private static double walkYaw() {
        return flyY - 1.9 + 1.9 * MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false) - 78;
    }

    private static void wear(String head, String face, String wings, String trail, String pet) {
        Cosmetics.equip(Cosmetics.Kind.HEAD, head);
        Cosmetics.equip(Cosmetics.Kind.FACE, face);
        Cosmetics.equip(Cosmetics.Kind.WINGS, wings);
        Cosmetics.equip(Cosmetics.Kind.TRAIL, trail);
        Cosmetics.equip(Cosmetics.Kind.PET, pet);
        Cosmetics.equip(Cosmetics.Kind.CAPE, "none");
    }

    private static void filmSize(MinecraftClient mc, int w, int h, int gui) {
        mc.options.getGuiScale().setValue(gui);
        org.lwjgl.glfw.GLFW.glfwSetFramebufferSizeCallback(mc.getWindow().getHandle(), null); // moving or maximizing the window must not change the film
        mc.getWindow().setFramebufferWidth(w);
        mc.getWindow().setFramebufferHeight(h);
        mc.onResolutionChanged();
    }

    private static void saveFilm(MinecraftClient mc) {
        log(mc, "FILM save " + System.nanoTime() / 1_000_000);
        dev.aero.client.clip.Clips.save();
    }

    private static void buildFilmSteps() {
        boolean wide = "wide".equals(System.getProperty("aero.film"));
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(x -> {
            if (FILM != null) {
                FILM.accept((System.nanoTime() - filmAt) / 1e9);
            }
        });
        var c = AeroClient.CONFIG;
        film("night", 4, mc -> {
            mc.options.pauseOnLostFocus = false;
            c.unfocusedCpu = false;
            c.nametags = false;
            c.ownNametag = false;
            c.fpsHud = c.cpsHud = c.coordsHud = c.potionHud = false;
            c.freelook = c.freelookToggle = true;
            c.uiTheme = "Aero";
            c.timeChanger = c.handTweaks = false;
            c.fullbright = true;
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            var net = mc.player.networkHandler;
            for (String s : new String[]{"gamerule send_command_feedback false", "gamerule advance_time false", "time set 13050", "weather clear", "effect give @s night_vision infinite 0 true",
                    "tp @s 0 201 0 0 0", "forceload add -32 -32 32 32"}) {
                net.sendChatCommand(s);
            }
            mc.player.getAbilities().flying = true;
            wear("none", "none", "none", "none", "none");
            mc.options.getViewDistance().setValue(5);
            filmSize(mc, wide ? 1920 : 1088, wide ? 1080 : 1920, wide ? 3 : 2);
        }, t -> {});
        film("stage", 1.5, mc -> {
            var net = mc.player.networkHandler;
            for (int i = -24; i < 25; i += 7) {
                net.sendChatCommand("fill " + i + " 200 -24 " + (i + 6) + " 200 24 polished_blackstone");
            }
            for (String s : new String[]{"-24 200 -24 24 200 -24", "-24 200 24 24 200 24", "-24 200 -24 -24 200 24", "24 200 -24 24 200 24"}) {
                net.sendChatCommand("fill " + s + " pearlescent_froglight");
            }
            for (int i = 0; i < 8; i++) {
                int px = (int) Math.round(Math.cos(i * Math.PI / 4) * 21);
                int pz = (int) Math.round(Math.sin(i * Math.PI / 4) * 21);
                net.sendChatCommand("fill " + px + " 201 " + pz + " " + px + " 207 " + pz + " amethyst_block");
                net.sendChatCommand("setblock " + px + " 208 " + pz + " sea_lantern");
            }
            mc.options.hudHidden = true;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            mc.options.getFov().setValue(60);
            c.clipSeconds = 60;
            c.clipSound = "Game";
            c.clips = true;
        }, t -> {});
        film("plain", 4.5, mc -> {
            wear("none", "none", "none", "none", "none");
            mc.player.networkHandler.sendChatCommand("attribute @s minecraft:camera_distance base set 4");
            still(mc, 0);
        }, t -> camera(150 + t * 9, 8));
        film("hook", 4, mc -> {
            wear("straw", "shades", "none", "none", "none");
            mc.player.networkHandler.sendChatCommand("attribute @s minecraft:camera_distance base set 3");
            still(mc, 0);
        }, t -> camera(140 + t * 26, 8 - t));
        double[][] angle = {{70, 18, 8}, {35, -14, 14}, {-65, -16, 10}, {150, 24, 34}, {-30, 14, 12}, {190, -20, 10}, {80, -22, 6}, {-100, 20, 12}}; // side, turn per second, height
        String[] trails = {"flame", "aurora", "galaxy", "circle", "silk", "butterflies", "comet", "storm"};
        String[] hats = {"straw", "ronin", "wizard", "halo", "straw", "crown", "cowboy", "headphones"};
        String[] wings = {"none", "none", "none", "none", "seraph", "none", "none", "none"};
        for (int i = 0; i < trails.length; i++) {
            int n = i;
            film("trail_" + trails[i], 2.4, mc -> {
                WALK = true;
                mc.player.networkHandler.sendChatCommand("attribute @s minecraft:camera_distance base set 6");
                wear(hats[n], n % 2 == 0 ? "shades" : "none", wings[n], trails[n], "none");
            }, t -> camera(walkYaw() + angle[n][0] + angle[n][1] * t, angle[n][2]));
        }
        String[] looks = {"straw,shades", "ronin,visor", "crown,star", "headphones,goggles", "tophat,pixel", "cowboy,aviator", "cat,heart", "sunhat,round"};
        for (int i = 0; i < looks.length; i++) {
            String[] look = looks[i].split(",");
            int turn = i % 2 == 0 ? 1 : -1;
            film("hat_" + look[0], 1.3, mc -> {
                WALK = false;
                flyY = 0;
                mc.options.getFov().setValue(36);
                mc.player.networkHandler.sendChatCommand("attribute @s minecraft:camera_distance base set 3");
                still(mc, 0);
                wear(look[0], look[1], "none", "none", "none");
            }, t -> camera(180 + turn * (34 - t * 40), 6));
        }
        for (String w : new String[]{"dragon", "phoenix", "seraph"}) {
            film("wings_" + w, 1.8, mc -> {
                WALK = true;
                mc.options.getFov().setValue(60);
                mc.player.networkHandler.sendChatCommand("attribute @s minecraft:camera_distance base set 5");
                wear("halo", "none", w, w.equals("phoenix") ? "flame" : "aura", w.equals("dragon") ? "fox" : "none");
            }, t -> camera(walkYaw() + 25 - t * 40, 16));
        }
        film("fightprep", 1.2, mc -> {
            WALK = false;
            flyY = 0;
            still(mc, 0);
            wear("none", "none", "none", "none", "none");
            c.freelook = false;
            mc.options.hudHidden = false;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.options.getFov().setValue(80);
            if (!wide) { // the sword would be outside an upright picture
                c.handTweaks = true;
                c.handStyle = "Custom";
                c.customX = 0.24f;
                c.customY = -0.5f;
                c.mainScale = 1;
            }
            c.keystrokesX = 8;
            c.keystrokesY = 8;
            c.keystrokes = c.armorHud = c.damageTint = c.totemCounter = c.saturationOverlay = true;
            var chat = mc.player.networkHandler;
            c.keyCps = false;
            chat.sendChatCommand("gamemode survival");
            chat.sendChatCommand("attribute @s minecraft:attack_speed base set 1000"); // or the sword stays lowered at this pace
            chat.sendChatCommand("effect give @s regeneration 200 5 true");
            chat.sendChatCommand("summon minecraft:mannequin 0 201 3 {Rotation:[180f,0f],immovable:1b,hide_description:1b,Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000},{id:\"minecraft:knockback_resistance\",base:1}],"
                    + "equipment:{head:{id:\"minecraft:netherite_helmet\"},chest:{id:\"minecraft:netherite_chestplate\"},legs:{id:\"minecraft:netherite_leggings\"},feet:{id:\"minecraft:netherite_boots\"},mainhand:{id:\"minecraft:netherite_sword\"}}}");
            int slot = 0;
            for (var it : new net.minecraft.item.Item[]{net.minecraft.item.Items.NETHERITE_SWORD, net.minecraft.item.Items.END_CRYSTAL, net.minecraft.item.Items.OBSIDIAN,
                    net.minecraft.item.Items.GOLDEN_APPLE, net.minecraft.item.Items.ENDER_PEARL, net.minecraft.item.Items.RESPAWN_ANCHOR, net.minecraft.item.Items.GLOWSTONE,
                    net.minecraft.item.Items.TOTEM_OF_UNDYING, net.minecraft.item.Items.MACE}) {
                chat.sendChatCommand("item replace entity @s hotbar." + slot++ + " with " + net.minecraft.registry.Registries.ITEM.getId(it) + (it.getMaxCount() == 1 ? "" : " " + it.getMaxCount()));
            }
            String[] armor = {"head netherite_helmet", "chest netherite_chestplate", "legs netherite_leggings", "feet netherite_boots"};
            for (String a : armor) {
                chat.sendChatCommand("item replace entity @s armor." + a.replace(" ", " with "));
            }
            chat.sendChatCommand("item replace entity @s weapon.offhand with totem_of_undying");
            mc.player.getInventory().setSelectedSlot(0);
        }, t -> look(0, 6));
        film("fight", 5, mc -> filmHit = 0, t -> {
            var mc = MinecraftClient.getInstance();
            look(Math.sin(t * 2.2) * 9, 5 + Math.sin(t * 3.1) * 3);
            if (t > filmHit) { // on the beat of the film: 144 a minute
                filmHit += 25 / 60.0;
                mc.world.getOtherEntities(mc.player, mc.player.getBoundingBox().expand(6), e -> e instanceof net.minecraft.entity.LivingEntity).stream().findFirst().ifPresent(e -> {
                    mc.interactionManager.attackEntity(mc.player, e);
                    mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                    mc.particleManager.addEmitter(e, net.minecraft.particle.ParticleTypes.CRIT);
                    mc.particleManager.addEmitter(e, net.minecraft.particle.ParticleTypes.ENCHANTED_HIT);
                });
            }
        });
        film("totem", 2.5, mc -> {
            Visuals.onTotemPop(mc.player);
            mc.gameRenderer.showFloatingItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING));
            mc.particleManager.addEmitter(mc.player, net.minecraft.particle.ParticleTypes.TOTEM_OF_UNDYING, 30);
        }, t -> look(0, 4));
        film("save", 3, DevShot::saveFilm, t -> look(t * 5, 3));
        film("settle", 3, mc -> {}, t -> look(15, 3)); // the file is written, the next recording starts to fill
        film("grid", 6, mc -> mc.setScreen(new dev.aero.client.ui.ClipScreen(null)), t -> {});
        film("play", 3.5, mc -> {
            clipClick(mc, clipName(0), null);
            filmHit = 1;
        }, t -> {
            if (t > 0.35 && filmHit == 1) { // to the flame trail
                filmHit = 0;
                clipClick(MinecraftClient.getInstance(), "bar22", null);
            }
        });
        film("trim", 2.6, mc -> filmHit = 0, t -> {
            var mc = MinecraftClient.getInstance();
            int at = (int) Math.min(30, t * 26);
            if (mc.currentScreen instanceof dev.aero.client.ui.ClipScreen && at > filmHit) {
                clipClick(mc, "bar" + (int) filmHit, "bar" + at);
                clipClick(mc, "bar" + (100 - (int) filmHit), "bar" + (100 - at));
                filmHit = at;
            }
        });
        film("cut", 2.2, mc -> clipClick(mc, "Save cut", null), t -> {});
        film("home", 2, mc -> {
            gui = new ClickGuiModern(null, false);
            if (!wide) {
                filmSize(mc, 1088, 1920, 3);
            }
            mc.setScreen(gui);
        }, t -> {});
        for (String m : new String[]{"Totem Counter", "Fight Recap", "Keystrokes", "Shield Fixes", "Optimizer", "Clips"}) {
            film("mod_" + m.replace(' ', '_'), 1.2, mc -> gui.debugSelectByName(m), t -> {});
        }
        for (String m : new String[]{"Aurora", "Nether", "Galaxy", "Cherry Grove", "Hacker", "Gold"}) {
            film("theme_" + m.replace(' ', '_'), 0.9, mc -> c.uiTheme = m, t -> {});
        }
        film("wardrobe", 3, mc -> {
            c.uiTheme = "Aero";
            wear("straw", "shades", "none", "none", "none");
            gui.debugTab(1, 2);
        }, t -> gui.debugWardrobeYaw((float) (200 + t * 60)));
        film("glasses", 2.4, mc -> gui.debugTab(1, 11), t -> gui.debugWardrobeYaw((float) (160 + t * 30)));
        film("trailtab", 2.4, mc -> {
            Cosmetics.equip(Cosmetics.Kind.TRAIL, "flame");
            gui.debugTab(1, 3);
        }, t -> gui.debugWardrobeYaw((float) (20 + t * 40)));
        film("end", 0.2, DevShot::saveFilm, t -> {});
        film("bye", 5, mc -> {}, t -> {});
    }

    private static double filmHit;

    private static void still(MinecraftClient mc, float yaw) {
        var p = mc.player;
        p.setVelocity(0, 0, 0);
        p.setPosition(0.5, 201, 0.5);
        p.setYaw(yaw);
        p.setHeadYaw(yaw);
        p.setBodyYaw(yaw);
        p.setPitch(4);
    }

    private static void look(double yaw, double pitch) {
        var p = MinecraftClient.getInstance().player;
        p.setYaw((float) yaw);
        p.setHeadYaw((float) yaw);
        p.setPitch((float) pitch);
    }

    private static String clipFiles() {
        return dev.aero.client.clip.Library.list().stream().map(p -> p.getFileName() + "=" + p.toFile().length()).toList().toString();
    }

    private static int clipFps;

    /** Records a run, saves it with the real key, and uses every button of the library. */
    private static void buildClipSteps() {
        var c = AeroClient.CONFIG;
        buildStage("6000");
        six("clip_off", 50, mc -> {
            c.fullbright = true;
            c.unfocusedCpu = false;
            mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED);
            c.clips = false;
            c.clipSeconds = 15;
            c.clipApps = new ArrayList<>();
            WALK = true;
            Cosmetics.equip(Cosmetics.Kind.HEAD, "straw");
            Cosmetics.equip(Cosmetics.Kind.FACE, "shades");
            Cosmetics.equip(Cosmetics.Kind.TRAIL, "flame");
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            mc.getWindow().setWindowedSize(1600, 900);
        });
        six("clip_on", 40, mc -> {
            log(mc, "CHECK fps without clips " + mc.getCurrentFps());
            c.clips = true;
        });
        for (int i = 0; i < 9; i++) {
            six("clip_run" + i, 22, mc -> {
                clipFps += mc.getCurrentFps();
                mc.player.networkHandler.sendChatCommand("playsound minecraft:block.note_block.bell master @s ~ ~ ~ 1 1");
            });
        }
        six("clip_key", 40, mc -> {
            log(mc, "CHECK fps with clips " + clipFps / 9 + " error='" + dev.aero.client.clip.Clips.error + "' sound='" + dev.aero.client.clip.Clips.soundError + "'");
            key(mc, 0x78, 0x43, true);
        });
        six("clip_saved", 20, mc -> {
            key(mc, 0x78, 0x43, false);
            log(mc, "CHECK saved " + clipFiles());
        });
        six("clip_grid", 60, mc -> mc.setScreen(new dev.aero.client.ui.ClipScreen(null)));
        six("clip_open", 50, mc -> clipClick(mc, clipName(0), null));
        six("clip_from", 10, mc -> clipClick(mc, "bar0", "bar30"));
        six("clip_to", 20, mc -> clipClick(mc, "bar100", "bar70"));
        six("clip_cut", 100, mc -> clipClick(mc, "Save cut", null));
        six("clip_small", 120, mc -> clipClick(mc, "Copy under 10 MB", null));
        six("clip_name", 8, mc -> clipClick(mc, "Rename", null));
        six("clip_type", 10, mc -> {
            for (char ch : " x".toCharArray()) {
                mc.currentScreen.charTyped(new net.minecraft.client.input.CharInput(ch, 0));
            }
        });
        six("clip_named", 30, mc -> clipClick(mc, "Save", null));
        six("clip_all", 20, mc -> log(mc, "CHECK files " + clipFiles()));
        six("clip_sound", 40, mc -> clipClick(mc, "Sound", null));
        six("clip_spotify", 10, mc -> {
            clipClick(mc, "Spotify", null);
            log(mc, "CHECK apps " + c.clipApps);
        });
        for (int i = 0; i < 6; i++) { // what recording costs: off and on in turns
            boolean on = i % 2 == 1;
            six("clip_cost" + i, 50, mc -> {
                if (mc.currentScreen != null) {
                    mc.setScreen(null);
                } else {
                    log(mc, "CHECK cost clips " + !on + " fps " + mc.getCurrentFps());
                }
                c.clips = on;
            });
        }
        six("clip_menu", 30, mc -> {
            var gui = new dev.aero.client.ui.ClickGuiModern(null, false);
            mc.setScreen(gui);
            gui.debugSelectByName("Clips");
        });
        six("clip_end", 20, mc -> {
            log(mc, "CHECK end error='" + dev.aero.client.clip.Clips.error + "'");
            mc.scheduleStop();
        });
    }

    private static String clipName(int i) {
        String n = dev.aero.client.clip.Library.list().get(i).getFileName().toString();
        return n.substring(0, n.length() - 4);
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

    private static void buildLookSteps() {
        STEPS.add(new Step("look_items", () -> {
            var mc = MinecraftClient.getInstance();
            var c = AeroClient.CONFIG;
            c.itemHighlighter = c.highlightInventories = c.highlightTotem = c.totemCounter = c.totemHud = true;
            c.highlightAllItems = false;
            c.itemHighlighterFilter = c.highlightCustom = "";
            var n = mc.player.networkHandler;
            n.sendChatCommand("gamemode survival");
            n.sendChatCommand("clear @s");
            n.sendChatCommand("item replace entity @s hotbar.0 with totem_of_undying");
            n.sendChatCommand("item replace entity @s hotbar.2 with heart_of_the_sea[item_model='minecraft:totem_of_undying']");
            n.sendChatCommand("item replace entity @s hotbar.4 with heart_of_the_sea");
            n.sendChatCommand("item replace entity @s hotbar.6 with diamond_sword[item_model='some_server:blade']");
        }, 40));
        STEPS.add(new Step("look_inventory", () -> {
            var mc = MinecraftClient.getInstance();
            for (int i = 0; i < 7; i += 2) {
                var st = mc.player.getInventory().getStack(i);
                log(mc, "CHECK " + st.getItem() + " drawn as " + st.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL)
                        + " marked=" + (dev.aero.client.hud.OverlayHud.highlightBg(AeroClient.CONFIG, st) != 0));
            }
            mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
        }, 20));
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
        var p = mc.player; // in a circle on the stage, seen from the side
        if (flyY == 0) {
            walkX = p.getX();
            walkZ = p.getZ();
        }
        flyY += 1.9;
        double a = Math.toRadians(flyY);
        p.setYaw((float) flyY - 78f);
        p.setPitch(16f);
        p.getAbilities().flying = true;
        p.setVelocity(0, 0, 0);
        p.setPosition(walkX - Math.cos(a) * 7.5, 201, walkZ - Math.sin(a) * 7.5);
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
            if (ticks > 60 && mc.currentScreen instanceof net.minecraft.client.gui.screen.ConfirmScreen ask) { // another mod asks something at the start: leave it unanswered
                log(mc, "CHECK asked: " + ask.getTitle().getString());
                mc.setScreen(new TitleScreen());
            }
            if (ticks >= (stage() ? 60 : 300) && (mc.currentScreen instanceof TitleScreen || mc.currentScreen instanceof dev.aero.client.ui.AeroTitleScreen)) {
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
        if (worldReady++ < (stage() ? 40 : 260)) {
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
            case "d_head" -> gui.debugTab(1, 2);
            case "d_glasses" -> gui.debugTab(1, 11);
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
