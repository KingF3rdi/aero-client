package dev.aero.client;

import dev.aero.client.auth.AccountManager;
import dev.aero.client.config.ClientConfig;
import dev.aero.client.social.FriendStore;
import dev.aero.client.hud.HudStats;
import dev.aero.client.hud.OverlayHud;
import dev.aero.client.module.Modules;
import dev.aero.client.ui.Menus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public class AeroClient implements ClientModInitializer {
    public static final String MOD_ID = "aero";
    public static final String VERSION = "1.0";
    public static ClientConfig CONFIG = new ClientConfig();
    public static Modules MODULES;

    /**
     * Swaps in a whole different config (e.g. loading a profile). Modules close over the
     * ClientConfig instance they were built with, so MODULES must be rebuilt too - otherwise the
     * GUI would keep toggling the old, now-orphaned config while everything else reads the new one.
     */
    public static void switchConfig(ClientConfig config) {
        config.renderDistancePrev = CONFIG.renderDistancePrev; // Minecraft's own value, not part of a setup
        CONFIG = config;
        MODULES = new Modules();
        CONFIG.save();
    }

    private static KeyBinding guiKey;
    private static boolean wasAttackDown;
    private static final java.util.Map<String, Boolean> moduleKeyWasDown = new java.util.HashMap<>();

    @Override
    public void onInitializeClient() {
        CONFIG = ClientConfig.load();
        MODULES = new Modules();
        ServerProfiles.register();
        AccountManager.load();
        FriendStore.load();
        guiKey = registerMenuKey();
        registerHud();
        registerCobwebTweaks();
        registerOptimizers();
        WorldOverlayRenderer.register();
        registerCosmeticRenderer();
        BetterGrass.register();
        DevShot.register();
        AutoTextCommand.register();
        ModUpdater.cleanup();
        dev.aero.client.cosmetic.CosmeticEffects.register();
        ClientTickEvents.END_CLIENT_TICK.register(AeroClient::tick);
        registerScreenExtras();
    }

    /** Sky button on the title screen, texture preview on the resource pack screen. */
    private static void registerScreenExtras() {
        // Saturation Overlay: hunger and saturation a food restores, in its tooltip (like AppleSkin).
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            var food = stack.get(net.minecraft.component.DataComponentTypes.FOOD);
            if (food == null || CONFIG == null || !CONFIG.saturationOverlay || !CONFIG.satFoodTooltip) {
                return;
            }
            lines.add(net.minecraft.text.Text.literal("Hunger +" + food.nutrition() + "  ·  Saturation +"
                    + String.format(java.util.Locale.ROOT, "%.1f", food.saturation())).formatted(net.minecraft.util.Formatting.GOLD));
        });
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof net.minecraft.client.gui.screen.TitleScreen) {
                net.minecraft.client.gui.widget.ButtonWidget[] ref = new net.minecraft.client.gui.widget.ButtonWidget[1];
                ref[0] = net.minecraft.client.gui.widget.ButtonWidget.builder(
                                net.minecraft.text.Text.literal("Sky: " + dev.aero.client.ui.TitleSky.current()), b -> {
                                    dev.aero.client.ui.TitleSky.cycle();
                                    b.setMessage(net.minecraft.text.Text.literal("Sky: " + dev.aero.client.ui.TitleSky.current()));
                                })
                        .dimensions(w - 92, 6, 86, 20).build();
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(ref[0]);
            }
            if (screen instanceof net.minecraft.client.gui.screen.pack.PackScreen) {
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) ->
                        dev.aero.client.ui.PackPreview.draw(ctx, s.width, s.height));
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerCosmeticRenderer() {
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (type, renderer, helper, context) -> {
                    if (type == net.minecraft.entity.EntityType.PLAYER) {
                        helper.register(new dev.aero.client.cosmetic.CosmeticFeatureRenderer((net.minecraft.client.render.entity.feature.FeatureRendererContext) renderer));
                    }
                });
    }

    /** Cobweb Tweaks: recolor/see-through cobwebs via Fabric's own block color + render-layer APIs, no mixin needed. */
    private static void registerCobwebTweaks() {
        try {
            net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register(
                    (state, world, pos, tintIndex) -> {
                        if (CONFIG == null || !CONFIG.cobwebTweaks) {
                            return -1;
                        }
                        return CONFIG.cobwebColor;
                    },
                    net.minecraft.block.Blocks.COBWEB);
        } catch (Throwable ignored) {
        }
    }

    private static void registerOptimizers() {
        try {
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
                Optimizer.onUseBlock(player, world, hand, hit);
                return net.minecraft.util.ActionResult.PASS;
            });
        } catch (Throwable ignored) {
        }
    }

    private static KeyBinding registerMenuKey() {
        try {
            // direct calls: looked up by name this failed in the released jar, where the names are intermediary ones
            return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aero.clickgui", InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.create(Identifier.of(MOD_ID, "main"))));
        } catch (Throwable ignored) {
        }
        try {
            Constructor<?> ctor = KeyBinding.class.getConstructor(
                    String.class, InputUtil.Type.class, int.class, String.class);
            KeyBinding binding = (KeyBinding) ctor.newInstance(
                    "key.aero.clickgui",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT,
                    "key.category.aero");
            return KeyBindingHelper.registerKeyBinding(binding);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void registerHud() {
        try {
            HudElementRegistry.addLast(Identifier.of(MOD_ID, "overlay"), OverlayHud::render);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Class<?> cb = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback");
            Object event = cb.getField("EVENT").get(null);
            Method register = null;
            for (Method m : event.getClass().getMethods()) {
                if ("register".equals(m.getName()) && m.getParameterCount() == 1) {
                    register = m;
                    break;
                }
            }
            if (register != null) {
                Class<?> fn = register.getParameterTypes()[0];
                Object proxy = Proxy.newProxyInstance(fn.getClassLoader(), new Class<?>[]{fn},
                        (p, method, args) -> {
                            if (args != null && args.length >= 1) {
                                OverlayHud.renderAny(args[0], args.length > 1 ? args[1] : null);
                            }
                            return null;
                        });
                register.invoke(event, proxy);
            }
        } catch (Throwable ignored) {
        }
    }

    /** The menu key binding (Right Shift by default). */
    public static KeyBinding menuKey() {
        return guiKey;
    }

    /** The menu key in Aero's numbers (see Keys), -1 for none. */
    public static int menuKeyCode() {
        return guiKey == null ? -1 : Keys.of(guiKey);
    }

    public static void setMenuKey(int key) {
        if (guiKey != null) {
            guiKey.setBoundKey(Keys.toMinecraft(key));
            KeyBinding.updateKeysByCode();
            MinecraftClient.getInstance().options.write();
        }
    }

    /** Whether the player's own menu key (a key or a mouse button) is held down. */
    public static boolean menuKeyDown(MinecraftClient mc) {
        return Keys.down(mc, menuKeyCode());
    }

    private static int externalConfigPoll;

    private static void tick(MinecraftClient client) {
        dev.aero.client.social.FriendAlerts.tick(client);
        if (CONFIG != null && ++externalConfigPoll % 40 == 0) {
            CONFIG.pollExternalCosmetics();
        }
        try {
            Screen screen = client.currentScreen;
            if (screen != null && screen.getClass() == net.minecraft.client.gui.screen.TitleScreen.class && (CONFIG == null || CONFIG.aeroTitleScreen)) {
                client.setScreen(new dev.aero.client.ui.AeroTitleScreen());
            }
            if (client.currentScreen == null && client.options != null) {
                boolean down = client.options.attackKey.isPressed();
                if (down && !wasAttackDown) {
                    HudStats.click();
                    if (CONFIG != null && CONFIG.crosshairAddons && CONFIG.addonHitmarker
                            && CONFIG.addonHitmarkerToggleOnAttack) {
                        HudStats.onAttackPress();
                    }
                }
                wasAttackDown = down;
            } else {
                wasAttackDown = false;
            }
            HudStats.tick(client);
            tickModuleToggleKeys(client);
            tickTotemReset(client);
            dev.aero.client.ui.ConflictScreen.tick(client);
            dev.aero.client.social.AeroApi.tick(client);
            ChatTranslate.tick(client);
            Freelook.tick(client);
            applyMaxFps(client);
            tickRenderDistanceOverride(client);
            tickUnfocusedCpu(client);
            tickEmoteWheel(client);
            dev.aero.client.Visuals.tickZoom();
            dev.aero.client.Visuals.tickAutoText(client);
            SaturationFx.tick(client);
            Extras.tick(client);
            ServerProfiles.tick();
            FightRecap.tick(client);
            ShieldFixes.tick(client);
            dev.aero.client.Visuals.tickTotemPops(client);
            DynamicLights.tick(client);
            DiscordRpc.tick();
        } catch (Throwable ignored) {
        }
    }

    private static boolean maxFpsApplied;

    /** Once per launch: unlock the frame cap and turn V-Sync off so the client runs as fast as the PC allows. */
    private static void applyMaxFps(MinecraftClient client) {
        if (maxFpsApplied || client.options == null || CONFIG == null) {
            return;
        }
        maxFpsApplied = true;
        if (!CONFIG.autoMaxFps) {
            return;
        }
        try {
            client.options.getMaxFps().setValue(260);
            client.options.getEnableVsync().setValue(false);
            // Cheap-to-cut video options that cost frames without changing how the game plays.
            client.options.getBiomeBlendRadius().setValue(Math.min(client.options.getBiomeBlendRadius().getValue(), 3));
            client.options.getEntityShadows().setValue(false);
        } catch (Throwable ignored) {
        }
    }

    private static boolean totemResetWasDown;

    private static void tickTotemReset(MinecraftClient client) {
        if (CONFIG == null || !CONFIG.totemCounter || client.currentScreen != null || client.getWindow() == null) {
            totemResetWasDown = false;
            return;
        }
        boolean down = Keys.down(client, CONFIG.totemResetKey);
        if (down && !totemResetWasDown) {
            dev.aero.client.Visuals.resetTotemPops();
        }
        totemResetWasDown = down;
    }

    /** Generic Toggle Key support: works for every module, present or future, with no per-module wiring. */
    private static void tickModuleToggleKeys(MinecraftClient client) {
        if (MODULES == null || client.currentScreen != null || client.getWindow() == null) {
            return;
        }
        for (dev.aero.client.module.Module module : MODULES.all) {
            int key = module.style().toggleKey;
            if (key < 0) {
                continue;
            }
            boolean down = Keys.down(client, key);
            boolean was = Boolean.TRUE.equals(moduleKeyWasDown.get(module.name));
            if (down && !was) {
                if ("Screenshot".equals(module.name)) {
                    if (module.enabled()) {
                        Screenshots.capture(client);
                    }
                } else if (!"Emotes".equals(module.name)) {
                    module.toggle();
                    CONFIG.save();
                    dev.aero.client.ui.Notifications.toggled(module);
                }
            }
            moduleKeyWasDown.put(module.name, down);
        }
    }

    private static final boolean[] emoteKeyWasDown = new boolean[9];

    private static void tickEmoteWheel(MinecraftClient client) {
        if (!dev.aero.client.Visuals.emoteWheelOpen() || client.getWindow() == null) {
            java.util.Arrays.fill(emoteKeyWasDown, false);
            return;
        }
        long handle = client.getWindow().getHandle();
        String[] presets = dev.aero.client.Visuals.EMOTE_PRESETS;
        for (int i = 0; i < presets.length && i < 9; i++) {
            boolean down;
            try {
                down = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_1 + i) == GLFW.GLFW_PRESS;
            } catch (Throwable ignored) {
                continue;
            }
            if (down && !emoteKeyWasDown[i] && client.getNetworkHandler() != null) {
                try {
                    client.getNetworkHandler().sendChatMessage(presets[i]);
                } catch (Throwable ignored) {
                }
            }
            emoteKeyWasDown[i] = down;
        }
    }

    private static int unfocusedFpsPrev = -1;

    private static void tickUnfocusedCpu(MinecraftClient client) {
        if (CONFIG == null || client.options == null) {
            return;
        }
        try {
            var maxFps = client.options.getMaxFps();
            boolean unfocused = !client.isWindowFocused();
            if (CONFIG.unfocusedCpu && unfocused) {
                if (unfocusedFpsPrev < 0) {
                    unfocusedFpsPrev = maxFps.getValue();
                }
                int wanted = Math.max(5, Math.min(60, CONFIG.unfocusedFps));
                if (maxFps.getValue() != wanted) {
                    maxFps.setValue(wanted);
                }
            } else if (unfocusedFpsPrev >= 0) {
                maxFps.setValue(unfocusedFpsPrev);
                unfocusedFpsPrev = -1;
            }
        } catch (Throwable ignored) {
        }
    }

    private static void tickRenderDistanceOverride(MinecraftClient client) {
        if (CONFIG == null || client.options == null) {
            return;
        }
        try {
            var viewDistance = client.options.getViewDistance();
            if (CONFIG.renderDistanceOverride) {
                if (CONFIG.renderDistancePrev < 0) {
                    CONFIG.renderDistancePrev = viewDistance.getValue();
                }
                int wanted = Math.max(2, Math.min(32, CONFIG.renderDistanceValue));
                if (viewDistance.getValue() != wanted) {
                    viewDistance.setValue(wanted);
                }
            } else if (CONFIG.renderDistancePrev >= 0) {
                viewDistance.setValue(CONFIG.renderDistancePrev);
                CONFIG.renderDistancePrev = -1;
            }
        } catch (Throwable ignored) {
        }
    }

}
