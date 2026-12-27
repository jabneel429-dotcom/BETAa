package cpvp;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class PanelScreen extends Screen {
    private Module open;
    private boolean binding;

    public PanelScreen() { super(Component.literal("Macros")); }

    private void button(String text, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> {
            action.run();
            rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 40;
        if (open == null) {
            int left = 0, right = 0;
            for (Module m : Module.ALL) {
                boolean c = m.group.equals("CPVP");
                int x = c ? cx - 145 : cx + 5;
                int row = y + 24 * (c ? left++ : right++);
                button(m.name, x, row, 100, () -> open = m);
                button(m.enabled ? "§aON" : "§cOFF", x + 102, row, 38, () -> m.enabled = !m.enabled);
            }
            return;
        }
        Module m = open;
        if (!(m instanceof Module.Totem || m instanceof Module.Aura
                || m instanceof Module.Trigger || m instanceof Module.Clicker
                || m instanceof Module.Tap)) {
            String k = m.key == Module.RIGHT_CLICK ? "Click derecho"
                    : InputConstants.getKey(m.key, 0).getDisplayName().getString();
            button(binding ? "Tecla o click derecho..." : "Tecla: " + k, cx - 80, y, 160, () -> binding = true);
        }
        button("-", cx - 80, y + 24, 20, () -> m.delay = Math.max(0, m.delay - 1));
        button("Delay: " + m.delay * 50 + " ms", cx - 58, y + 24, 116, () -> {});
        button("+", cx + 60, y + 24, 20, () -> m.delay = Math.min(20, m.delay + 1));
        if (m instanceof Module.Anchor a) {
            button("Slot del totem: " + a.totemSlot, cx - 80, y + 48, 160,
                    () -> a.totemSlot = a.totemSlot % 9 + 1);
        }
        button("Volver", cx - 80, y + 72, 160, () -> { open = null; binding = false; });
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (binding && button == 1) {
            open.key = Module.RIGHT_CLICK;
            binding = false;
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding) {
            if (key != GLFW.GLFW_KEY_ESCAPE) open.key = key;
            binding = false;
            rebuildWidgets();
            return true;
        }
        if (CpvpClient.menuKey.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = width / 2, y = height / 2 - 56;
        if (open == null) {
            g.drawCenteredString(font, "§dCPVP", cx - 75, y, 0xFFFFFF);
            g.drawCenteredString(font, "§bSPVP", cx + 75, y, 0xFFFFFF);
        } else {
            g.drawCenteredString(font, open.name, cx, y, 0xFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
