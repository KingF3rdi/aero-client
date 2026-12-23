package dev.aero.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Aero's key numbers: a GLFW key code, or MOUSE + button for a mouse button, or -1 for none. */
public final class Keys {
    public static final int MOUSE = 1000;

    private Keys() {}

    public static boolean isMouse(int key) {
        return key >= MOUSE && key <= MOUSE + GLFW.GLFW_MOUSE_BUTTON_LAST;
    }

    public static boolean down(MinecraftClient mc, int key) {
        if (mc.getWindow() == null) {
            return false;
        }
        long window = mc.getWindow().getHandle();
        if (isMouse(key)) {
            return GLFW.glfwGetMouseButton(window, key - MOUSE) == GLFW.GLFW_PRESS;
        }
        return key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_LAST && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    public static String label(int key) {
        if (isMouse(key)) {
            return "Mouse " + (key - MOUSE + 1);
        }
        if (key < GLFW.GLFW_KEY_SPACE || key > GLFW.GLFW_KEY_LAST) {
            return "None";
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        }
        String n = GLFW.glfwGetKeyName(key, 0);
        return n != null ? n.toUpperCase(Locale.ROOT) // Alt, Ctrl, Tab and the like have no printed letter
                : InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }

    static int of(InputUtil.Key key) {
        return switch (key.getCategory()) {
            case KEYSYM -> key.getCode() > 0 ? key.getCode() : -1;
            case MOUSE -> MOUSE + key.getCode();
            default -> -1;
        };
    }

    static InputUtil.Key toMinecraft(int key) {
        return key < 0 ? InputUtil.UNKNOWN_KEY : isMouse(key) ? InputUtil.Type.MOUSE.createFromCode(key - MOUSE)
                : InputUtil.Type.KEYSYM.createFromCode(key);
    }

    /** The key a Minecraft (or other mod's) binding uses, in Aero's numbers. */
    public static int of(net.minecraft.client.option.KeyBinding binding) {
        return of(net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(binding));
    }
}
