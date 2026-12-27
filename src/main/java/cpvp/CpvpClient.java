package cpvp;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class CpvpClient implements ClientModInitializer {
    public static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Abrir panel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "CPVP"));
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            while (menuKey.consumeClick()) mc.setScreen(new PanelScreen());
            Module.ALL.forEach(m -> m.tick(mc));
        });
    }
}
