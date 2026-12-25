package dev.autoattack.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Entry point for the standalone BONK Client utility build. */
public final class BonkClientUtilities implements ClientModInitializer {
    private static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("bonkclient", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.bonkclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        BonkClientFeatures.initialize();
        ClientTickEvents.END_CLIENT_TICK.register(BonkClientUtilities::onTick);
    }

    private static void onTick(Minecraft mc) {
        BonkClientFeatures.onTick(mc);
        while (menuKey.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new BonkClientScreen());
        }
    }
}
