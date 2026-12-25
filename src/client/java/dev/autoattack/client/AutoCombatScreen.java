package dev.autoattack.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/** BONK CLIENT module browser. Implemented modules are interactive; planned modules are clearly marked. */
public class AutoCombatScreen extends Screen {
    private int page = 0;
    private int scroll = 0;
    private static final String[][] CATEGORIES = {
        {"Auto Attack", "Auto Fight", "Shield Breaker", "Sword hits before axe", "Lock range", "Preferred spacing"},
        {"Criticals", "W-Tap", "S-Tap", "Hit Select", "Combo Assist", "Aim Smoothing", "Target Prediction", "Weapon Manager"},
        {"Smart Totem", "Auto Gap", "Smart Pearl", "Anti-Web", "Smart Water", "Auto Armour", "Potion Manager", "Smart Mending"},
        {"Auto Refill", "Auto Sort", "Inventory Cleaner", "Durability Alerts", "Target HUD", "Combat HUD", "CPS Display", "Coordinates", "Armor Status", "Effect Status", "Target Status"}
    };
    private static final String[][] NOTES = {
        {"Nearest target attack", "Target tracking and movement", "Axe swap against blocking target", "Configurable shield-hit threshold", "Target acquisition distance", "Preferred engagement distance"},
        {"Timed critical-hit assistance", "Sprint reset assistance", "Alternative sprint reset", "Attack timing helper", "Consecutive-hit tracker", "Adjustable camera easing", "Movement estimation", "Hotbar weapon selection"},
        {"Emergency totem handling", "Golden-apple helper", "Pearl escape helper", "Cobweb escape helper", "Water escape helper", "Equipment management", "Potion organisation", "XP repair helper"},
        {"Hotbar restocking", "Sort inventory", "Clean unwanted items", "Equipment warnings", "Opponent information panel", "Combat information overlay", "Clicks-per-second counter", "Show coordinates", "Show armour durability", "Show active effects", "Show target state"}
    };

    public AutoCombatScreen() { super(Component.literal("BONK CLIENT")); }
    @Override protected void init() { rebuild(); }

    private void rebuild() {
        clearWidgets();
        int cx = width / 2;
        int navY = 38;
        String[] tabs = {"CORE", "COMBAT", "SURVIVAL", "HUD & UTILS"};
        for (int i = 0; i < tabs.length; i++) {
            final int selected = i;
            addRenderableWidget(Button.builder(Component.literal((page == i ? "> " : "") + tabs[i]), b -> { page = selected; scroll = 0; rebuild(); })
                .pos(cx - 204 + i * 103, navY).size(99, 20).build());
        }
        int start = scroll;
        int end = Math.min(CATEGORIES[page].length, start + 8);
        for (int i = start; i < end; i++) {
            final int index = i;
            int col = (i - start) % 2;
            int row = (i - start) / 2;
            int x = cx - 204 + col * 207;
            int y = 70 + row * 39;
            String name = CATEGORIES[page][i];
            boolean implemented = isImplemented(name);
            Component text = Component.literal((implemented ? state(name) : "§8[COMING SOON] ") + name);
            addRenderableWidget(Button.builder(text, b -> { if (implemented) activate(name); rebuild(); })
                .pos(x, y).size(201, 30).build());
        }
        if (scroll > 0) addRenderableWidget(Button.builder(Component.literal("Previous"), b -> { scroll = Math.max(0, scroll - 8); rebuild(); }).pos(cx - 204, 232).size(95, 20).build());
        if (scroll + 8 < CATEGORIES[page].length) addRenderableWidget(Button.builder(Component.literal("More modules"), b -> { scroll += 8; rebuild(); }).pos(cx + 109, 232).size(95, 20).build());
        addRenderableWidget(Button.builder(Component.literal("DONE"), b -> onClose()).pos(cx - 55, 258).size(110, 20).build());
    }

    private static boolean isImplemented(String n) {
        return switch (n) {
            case "Auto Attack", "Auto Fight", "Shield Breaker", "Sword hits before axe", "Lock range", "Preferred spacing", "Coordinates", "Armor Status", "Effect Status", "Target Status" -> true;
            default -> false;
        };
    }
    private static String state(String n) {
        return switch (n) {
            case "Auto Attack" -> AutoAttackClient.isAutoAttack() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Auto Fight" -> AutoAttackClient.isAutoFight() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Shield Breaker" -> AutoAttackClient.isShieldBreaker() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Coordinates" -> AutoAttackClient.showCoordinates() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Armor Status" -> AutoAttackClient.showArmorStatus() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Effect Status" -> AutoAttackClient.showEffectStatus() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Target Status" -> AutoAttackClient.showTargetStatus() ? "§a[ON] §f" : "§c[OFF] §f";
            case "Sword hits before axe" -> "§e[" + AutoAttackClient.getShieldSwordHits() + "] §f";
            case "Lock range" -> "§e[" + (int)AutoAttackClient.getLockRange() + "b] §f";
            case "Preferred spacing" -> "§e[" + AutoAttackClient.getCloseEnough() + "b] §f";
            default -> "";
        };
    }
    private static void activate(String n) {
        switch (n) {
            case "Auto Attack" -> AutoAttackClient.setAutoAttack(!AutoAttackClient.isAutoAttack());
            case "Auto Fight" -> AutoAttackClient.setAutoFight(!AutoAttackClient.isAutoFight());
            case "Shield Breaker" -> AutoAttackClient.setShieldBreaker(!AutoAttackClient.isShieldBreaker());
            case "Sword hits before axe" -> AutoAttackClient.cycleShieldSwordHits();
            case "Lock range" -> AutoAttackClient.cycleLockRange();
            case "Preferred spacing" -> AutoAttackClient.cycleSpacing();
            case "Coordinates" -> AutoAttackClient.toggleCoordinates();
            case "Armor Status" -> AutoAttackClient.toggleArmorStatus();
            case "Effect Status" -> AutoAttackClient.toggleEffectStatus();
            case "Target Status" -> AutoAttackClient.toggleTargetStatus();
        }
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(width / 2 - 212, 13, width / 2 + 212, 286, 0xE8101722);
        g.fill(width / 2 - 212, 13, width / 2 + 212, 15, 0xFF42C7B9);
        super.render(g, mouseX, mouseY, delta);
        int cx = width / 2;
        g.drawCenteredString(font, "BONK CLIENT", cx, 20, 0xFFFFFFFF);
        g.drawCenteredString(font, "MODULE CONFIGURATION  •  " + (page + 1) + "/4", cx, 62, 0xFF9DB5C8);
        int start = scroll, end = Math.min(CATEGORIES[page].length, start + 8);
        for (int i = start; i < end; i++) {
            int col = (i - start) % 2, row = (i - start) / 2;
            int x = cx - 204 + col * 207, y = 70 + row * 39;
            g.drawString(font, NOTES[page][i], x + 5, y + 32, 0xFF8C9AAA, false);
        }
        if (page == 0) g.drawCenteredString(font, "Cobweb Combo: press " + AutoAttackClient.getCobwebKeyName() + " once  •  Rebind in Options > Controls", cx, 244, 0xFFB8C7D9);
        g.drawCenteredString(font, "Grey modules are catalogue entries not implemented yet", cx, 276, 0xFF8493A3);
    }
    @Override public boolean isPauseScreen() { return false; }
}
