package dev.autoattack.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Multi-page AutoCombat configuration and live player-status utility screen. */
public class AutoCombatScreen extends Screen {
    private int page = 0;

    public AutoCombatScreen() { super(Component.literal("Bonk Client")); }

    @Override
    protected void init() { rebuild(); }

    private void rebuild() {
        clearWidgets();
        int cx = width / 2;
        int top = height / 2 - 82;
        addRenderableWidget(Button.builder(Component.literal("Combat"), b -> { page = 0; rebuild(); })
                .pos(cx - 104, top - 28).size(100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Utilities"), b -> { page = 1; rebuild(); })
                .pos(cx + 4, top - 28).size(100, 20).build());
        if (page == 0) {
            addRenderableWidget(Button.builder(label("Auto Attack", AutoAttackClient.isAutoAttack()), b -> {
                AutoAttackClient.setAutoAttack(!AutoAttackClient.isAutoAttack()); rebuild();
            }).pos(cx - 100, top).size(200, 20).build());
            addRenderableWidget(Button.builder(label("Auto Fight", AutoAttackClient.isAutoFight()), b -> {
                AutoAttackClient.setAutoFight(!AutoAttackClient.isAutoFight()); rebuild();
            }).pos(cx - 100, top + 25).size(200, 20).build());
            addRenderableWidget(Button.builder(label("Shield Breaker", AutoAttackClient.isShieldBreaker()), b -> {
                AutoAttackClient.setShieldBreaker(!AutoAttackClient.isShieldBreaker()); rebuild();
            }).pos(cx - 100, top + 50).size(200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Sword hits before axe: " + AutoAttackClient.getShieldSwordHits()), b -> {
                AutoAttackClient.cycleShieldSwordHits(); rebuild();
            }).pos(cx - 100, top + 75).size(200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Lock range: " + (int)AutoAttackClient.getLockRange() + " blocks"), b -> {
                AutoAttackClient.cycleLockRange(); rebuild();
            }).pos(cx - 100, top + 100).size(200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Preferred spacing: " + AutoAttackClient.getCloseEnough()), b -> {
                AutoAttackClient.cycleSpacing(); rebuild();
            }).pos(cx - 100, top + 125).size(200, 20).build());
        } else {
            addRenderableWidget(Button.builder(label("Coordinates", AutoAttackClient.showCoordinates()), b -> {
                AutoAttackClient.toggleCoordinates(); rebuild();
            }).pos(cx - 100, top).size(200, 20).build());
            addRenderableWidget(Button.builder(label("Armor status", AutoAttackClient.showArmorStatus()), b -> {
                AutoAttackClient.toggleArmorStatus(); rebuild();
            }).pos(cx - 100, top + 25).size(200, 20).build());
            addRenderableWidget(Button.builder(label("Effect status", AutoAttackClient.showEffectStatus()), b -> {
                AutoAttackClient.toggleEffectStatus(); rebuild();
            }).pos(cx - 100, top + 50).size(200, 20).build());
            addRenderableWidget(Button.builder(label("Target status", AutoAttackClient.showTargetStatus()), b -> {
                AutoAttackClient.toggleTargetStatus(); rebuild();
            }).pos(cx - 100, top + 75).size(200, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .pos(cx - 100, height / 2 + 104).size(200, 20).build());
    }

    private static Component label(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        super.render(g, mouseX, mouseY, delta);
        int cx = width / 2;
        int top = height / 2 - 82;
        g.drawCenteredString(font, "BONK CLIENT", cx, top - 51, 0xFFFFFFFF);
        if (page == 0) {
            g.drawCenteredString(font, "Combat modules", cx, top + 128, 0xFFB8C7D9);
            g.drawCenteredString(font, "Cobweb Combo: press " + AutoAttackClient.getCobwebKeyName() + " once", cx, top + 143, 0xFFB8C7D9);
            g.drawCenteredString(font, "Rebind it in Options > Controls > Auto Combat", cx, top + 157, 0xFF888888);
        } else {
            renderUtilities(g, cx, top + 108);
        }
    }

    private void renderUtilities(GuiGraphics g, int cx, int y) {
        var player = Minecraft.getInstance().player;
        g.drawCenteredString(font, "Live status panel", cx, y, 0xFFB8C7D9);
        if (player == null) {
            g.drawCenteredString(font, "Join a world to view player status", cx, y + 18, 0xFFAAAAAA);
            return;
        }
        int line = y + 18;
        if (AutoAttackClient.showCoordinates()) {
            g.drawCenteredString(font, String.format("XYZ: %.1f / %.1f / %.1f", player.getX(), player.getY(), player.getZ()), cx, line, 0xFFFFFFFF);
            line += 14;
        }
        if (AutoAttackClient.showArmorStatus()) {
            StringBuilder armor = new StringBuilder("Armor: ");
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var stack = player.getItemBySlot(slot);
                armor.append(stack.isEmpty() ? "--" : (stack.getMaxDamage() > 0 ? (100 - (stack.getDamageValue() * 100 / stack.getMaxDamage())) + "%" : "OK")).append("  ");
            }
            g.drawCenteredString(font, armor.toString(), cx, line, 0xFFFFFFFF);
            line += 14;
        }
        if (AutoAttackClient.showEffectStatus()) {
            g.drawCenteredString(font, "Active effects: " + player.getActiveEffects().size(), cx, line, 0xFFFFFFFF);
            line += 14;
        }
        if (AutoAttackClient.showTargetStatus()) {
            g.drawCenteredString(font, "Target lock: " + (AutoAttackClient.isAutoFight() ? "Auto Fight active" : "inactive"), cx, line, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
