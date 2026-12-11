package com.ufuk.tryitout.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Keys, all rebindable in Controls and only handled inside screens: hold W over an item to open the pocket scene
 * (like Create's Ponder; items with a Ponder scene keep Ponder's own W); in the scene T rotates the block under the
 * mouse and R resets the camera. The Ponder shortcuts have no key by default (Ponder shows buttons for them).
 */
public final class SandboxKeys {
    public static final KeyMapping OPEN = new KeyMapping("key.tryitout.hold_open", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_W, "key.categories.tryitout");
    public static final KeyMapping PONDER_TEST = new KeyMapping("key.tryitout.ponder_test_world",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.tryitout");
    public static final KeyMapping PONDER_SCENE = new KeyMapping("key.tryitout.ponder_scene",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.tryitout");
    public static final KeyMapping ROTATE = new KeyMapping("key.tryitout.rotate", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_T, "key.categories.tryitout");
    public static final KeyMapping CAMERA = new KeyMapping("key.tryitout.camera_reset", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R, "key.categories.tryitout");

    private SandboxKeys() {
    }

    public static void init() {
        KeyMappingRegistry.register(OPEN);
        KeyMappingRegistry.register(PONDER_TEST);
        KeyMappingRegistry.register(PONDER_SCENE);
        KeyMappingRegistry.register(ROTATE);
        KeyMappingRegistry.register(CAMERA);
    }

    /** True while the key bound to {@code mapping} is physically held (works inside screens, unlike isDown). */
    public static boolean held(KeyMapping mapping) {
        InputConstants.Key key = InputConstants.getKey(mapping.saveString());
        if (key == InputConstants.UNKNOWN) {
            return false;
        }
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }
}
