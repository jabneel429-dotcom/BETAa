package cpvp;

import java.util.List;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public abstract class Module {
    public static final int RIGHT_CLICK = -2;
    public static final List<Module> ALL = List.of(new Anchor(), new Totem(), new Elytra(), new Mace(), new Aura(), new Trigger(), new Crystal(),
            new Clicker("AutoClick izq", 0), new Clicker("AutoClick der", 1), new Tap());

    public final String name, group;
    public boolean enabled;
    public int key, delay = 2;
    boolean wasDown;

    Module(String name, String group, int key) { this.name = name; this.group = group; this.key = key; }

    public void tick(Minecraft mc) {
        boolean down = key == RIGHT_CLICK ? mc.options.keyUse.isDown()
                : key > 0 && GLFW.glfwGetKey(mc.getWindow().getWindow(), key) == GLFW.GLFW_PRESS;
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (enabled && mc.player != null && mc.screen == null) run(mc, pressed);
        else reset();
    }

    abstract void run(Minecraft mc, boolean pressed);
    void reset() {}

    static int find(Minecraft mc, java.util.function.Predicate<ItemStack> p) {
        for (int i = 0; i < 36; i++) if (p.test(mc.player.getInventory().getItem(i))) return i;
        return -1;
    }

    static void swap(Minecraft mc, int menuSlot, int button) {
        mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId,
                menuSlot, button, ClickType.SWAP, mc.player);
    }

    static boolean equip(Minecraft mc, Item item) {
        int s = find(mc, st -> st.is(item));
        if (s < 0) return false;
        if (s < 9) mc.player.getInventory().selected = s;
        else swap(mc, s, mc.player.getInventory().selected);
        return true;
    }

    public static class Anchor extends Module {
        public int totemSlot = 1; // 1-9
        private int step, wait;
        private BlockHitResult hit;
        private BlockPos pos;

        Anchor() { super("AnchorMacro", "CPVP", RIGHT_CLICK); }

        @Override void reset() { step = 0; }

        @Override void run(Minecraft mc, boolean pressed) {
            if (step == 0) {
                if (!pressed || !(mc.hitResult instanceof BlockHitResult h)
                        || h.getType() != HitResult.Type.BLOCK) return;
                boolean right = key == RIGHT_CLICK;
                // con click derecho, el juego pone el nexo si lo llevas en la mano
                if (right && !mc.player.getMainHandItem().is(Items.RESPAWN_ANCHOR)) return;
                hit = h;
                pos = mc.level.getBlockState(h.getBlockPos()).canBeReplaced()
                        ? h.getBlockPos() : h.getBlockPos().relative(h.getDirection());
                step = right ? 2 : 1;
                wait = right ? delay : 0;
            }
            if (wait-- > 0) return;
            wait = delay;
            if (step == 1) {
                if (!equip(mc, Items.RESPAWN_ANCHOR)) { step = 0; return; }
                use(mc, hit);
                step = 2;
                return;
            }
            if (!mc.level.getBlockState(pos).is(Blocks.RESPAWN_ANCHOR)) { step = 0; return; }
            BlockHitResult target = new BlockHitResult(Vec3.atCenterOf(pos), hit.getDirection(), pos, false);
            if (step == 2) {
                if (!equip(mc, Items.GLOWSTONE)) { step = 0; return; }
                use(mc, target);
                step = 3;
            } else {
                // cambia al slot del totem y explota con el en la mano
                int slot = totemSlot - 1;
                if (!mc.player.getInventory().getItem(slot).is(Items.TOTEM_OF_UNDYING)) {
                    int s = find(mc, st -> st.is(Items.TOTEM_OF_UNDYING));
                    if (s >= 0) swap(mc, s < 9 ? 36 + s : s, slot);
                }
                mc.player.getInventory().selected = slot;
                if (!mc.player.getMainHandItem().is(Items.GLOWSTONE)) use(mc, target);
                step = 0;
            }
        }

        private void use(Minecraft mc, BlockHitResult h) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, h);
        }
    }

    public static class Totem extends Module {
        private int wait;
        Totem() { super("AutoTotem", "CPVP", 0); }

        @Override void run(Minecraft mc, boolean pressed) {
            if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) { wait = delay; return; }
            if (wait-- > 0) return;
            int s = find(mc, st -> st.is(Items.TOTEM_OF_UNDYING));
            if (s >= 0) swap(mc, s < 9 ? 36 + s : s, 40); // 40 = segunda mano
            wait = delay;
        }
    }

    public static class Elytra extends Module {
        Elytra() { super("ElytraSwap", "SPVP", GLFW.GLFW_KEY_G); }

        @Override void run(Minecraft mc, boolean pressed) {
            if (!pressed) return;
            boolean wearing = mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
            int s = find(mc, st -> wearing
                    ? st.getItem() instanceof ArmorItem a && a.getType() == ArmorItem.Type.CHESTPLATE
                    : st.is(Items.ELYTRA));
            if (s < 0) return;
            if (s < 9) { swap(mc, 6, s); return; } // 6 = ranura del pecho
            int hand = mc.player.getInventory().selected;
            swap(mc, s, hand);
            swap(mc, 6, hand);
            swap(mc, s, hand);
        }
    }

    public static class Mace extends Module {
        private int back = -1, wait;
        Mace() { super("MaceSwap", "SPVP", GLFW.GLFW_KEY_V); }

        @Override void reset() { back = -1; }

        @Override void run(Minecraft mc, boolean pressed) {
            if (back >= 0) {
                if (wait-- <= 0) { mc.player.getInventory().selected = back; back = -1; }
                return;
            }
            if (!pressed || !(mc.hitResult instanceof EntityHitResult e)) return;
            int old = mc.player.getInventory().selected;
            if (!equip(mc, Items.MACE)) return;
            mc.gameMode.attack(mc.player, e.getEntity());
            mc.player.swing(InteractionHand.MAIN_HAND);
            back = old;
            wait = delay;
        }
    }

    public static class Aura extends Module {
        private int wait;
        Aura() { super("KillAura mobs", "SPVP", 0); }

        @Override void run(Minecraft mc, boolean pressed) {
            // solo mundos locales; espera el delay y la recarga del arma
            if (!mc.hasSingleplayerServer() || wait-- > 0
                    || mc.player.getAttackStrengthScale(0) < 0.95f) return;
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive()
                        && mc.player.distanceTo(e) <= 3.5f && mc.player.hasLineOfSight(e)) {
                    mc.gameMode.attack(mc.player, e);
                    mc.player.swing(InteractionHand.MAIN_HAND);
                    wait = delay;
                    return;
                }
            }
        }
    }

    static boolean alone(Minecraft mc) {
        return mc.hasSingleplayerServer() && !mc.getSingleplayerServer().isPublished();
    }

    public static class Trigger extends Module {
        private int wait;
        Trigger() { super("TriggerBot mobs", "SPVP", 0); }

        @Override void run(Minecraft mc, boolean pressed) {
            if (!mc.hasSingleplayerServer() || wait-- > 0
                    || mc.player.getAttackStrengthScale(0) < 0.95f) return;
            if (mc.hitResult instanceof EntityHitResult h
                    && h.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) {
                mc.gameMode.attack(mc.player, h.getEntity());
                mc.player.swing(InteractionHand.MAIN_HAND);
                wait = delay;
            }
        }
    }

    public static class Crystal extends Module {
        private int wait;
        Crystal() { super("AutoCrystal", "CPVP", GLFW.GLFW_KEY_C); }

        // mantener la tecla: pone cristal en obsidiana o rompe el que miras
        @Override void run(Minecraft mc, boolean pressed) {
            if (!alone(mc) || !((Module) this).wasDown || wait-- > 0) return;
            if (mc.hitResult instanceof EntityHitResult e
                    && e.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
                mc.gameMode.attack(mc.player, e.getEntity());
            } else if (mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK
                    && (mc.level.getBlockState(h.getBlockPos()).is(Blocks.OBSIDIAN)
                        || mc.level.getBlockState(h.getBlockPos()).is(Blocks.BEDROCK))
                    && equip(mc, Items.END_CRYSTAL)) {
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, h);
            } else return;
            mc.player.swing(InteractionHand.MAIN_HAND);
            wait = delay;
        }
    }

    public static class Clicker extends Module {
        private final int button;
        private int wait;
        Clicker(String name, int button) { super(name, "SPVP", 0); this.button = button; }

        @Override void run(Minecraft mc, boolean pressed) {
            if (!alone(mc) || GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), button)
                    != GLFW.GLFW_PRESS || wait-- > 0) return;
            net.minecraft.client.KeyMapping.click(
                    com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(button));
            wait = delay;
        }
    }

    public static class Tap extends Module {
        private int lastHit, wait;
        private boolean released;
        Tap() { super("AutoTap mobs", "SPVP", 0); }

        private void restore() {
            if (!released) return;
            released = false;
            var mc = Minecraft.getInstance();
            var key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
                    .getBoundKeyOf(mc.options.keyUp);
            mc.options.keyUp.setDown(com.mojang.blaze3d.platform.InputConstants
                    .isKeyDown(mc.getWindow().getWindow(), key.getValue()));
        }

        @Override void reset() { restore(); }

        // suelta W un momento despues de golpear a un mob
        @Override void run(Minecraft mc, boolean pressed) {
            if (released && --wait <= 0) restore();
            int hit = mc.player.getLastHurtMobTimestamp();
            if (hit == lastHit) return;
            lastHit = hit;
            if (mc.hasSingleplayerServer() && mc.options.keyUp.isDown()
                    && mc.player.getLastHurtMob() instanceof net.minecraft.world.entity.monster.Enemy) {
                mc.options.keyUp.setDown(false);
                mc.player.setSprinting(false);
                released = true;
                wait = Math.max(1, delay);
            }
        }
    }
}
