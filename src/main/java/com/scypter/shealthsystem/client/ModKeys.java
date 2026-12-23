package com.scypter.shealthsystem.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.scypter.shealthsystem.SHealthSystem;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ModKeys {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(SHealthSystem.id("main"));
    public static final KeyMapping OPEN_HEALTH = new KeyMapping("key.shealthsystem.health", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping SHOW_STATUS = new KeyMapping("key.shealthsystem.show_status", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);

    public static final KeyMapping GIVE_UP = new KeyMapping("key.shealthsystem.give_up", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    private ModKeys() {}
}
