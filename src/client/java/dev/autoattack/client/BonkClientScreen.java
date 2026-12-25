package dev.autoattack.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Searchable BONK Client utility browser with quick toggles and utility actions. */
public class BonkClientScreen extends Screen {
    private int page = 0;
    private int scroll = 0;
    private String searchQuery = "";
    private EditBox searchBox;
    private final List<Button> moduleButtons = new ArrayList<>();
    private final List<Button> tabButtons = new ArrayList<>();
    private final String[] visibleModuleNames = new String[10];

    private static final String[] TABS = {"HUD", "PLAYER", "WORLD", "INVENTORY", "WAYPOINTS", "VISUALS", "SETTINGS"};
    private static final String[][] MODULES = {
        {"Coordinates", "FPS HUD", "Ping HUD", "Armour Status", "Effects Tracker", "Item Counters",
            "Inventory Summary", "Dimension HUD", "Durability Alerts", "Durability Threshold", "Waypoint HUD"},
        {"Health HUD", "Hunger HUD", "Movement Speed HUD"},
        {"Biome HUD", "World Clock", "Light Level HUD"},
        {"Sort Main Inventory", "Sort Order", "Inventory Sort Info"},
        {"Save Waypoint", "Clear Waypoint", "Waypoint HUD"},
        {"HUD Editor", "Accent Theme"},
        {"Notifications", "Save Profile 1", "Load Profile 1", "Save Profile 2", "Load Profile 2",
            "Save Profile 3", "Load Profile 3", "Controls Help"}
    };
    private static final String[][] DESCRIPTIONS = {
        {"Show your current XYZ position", "Show current frames per second", "Show network latency", "Show equipped armour condition",
            "Show active potion/effect names and timers", "Count selected items across your inventory", "Show used and free inventory slots",
            "Show the current dimension", "Warn when armour condition gets low", "Configure the durability warning threshold",
            "Show distance to your saved waypoint"},
        {"Show current and maximum health", "Show current hunger level", "Show horizontal movement speed"},
        {"Show the biome at your current position", "Show in-game day and time", "Show local block light level"},
        {"Sort storage slots 9–35 using the selected order", "Cycle item-name, stack-size and reverse-name order",
            "Explains exactly which slots are changed"},
        {"Save your current location and dimension", "Remove the saved location", "Show or hide waypoint information"},
        {"Drag the live HUD to reposition it", "Cycle through five BONK accent palettes"},
        {"Show or hide BONK notifications", "Save utility settings to profile 1", "Load utility settings from profile 1",
            "Save utility settings to profile 2", "Load utility settings from profile 2", "Save utility settings to profile 3",
            "Load utility settings from profile 3", "J opens this menu; H opens the HUD editor (both rebindable in Controls)"}
    };

    public BonkClientScreen() { super(Component.literal("BONK CLIENT")); }

    @Override
    protected void init() {
        clearWidgets();
        moduleButtons.clear();
        tabButtons.clear();
        int left = width / 2 - 250;
        int top = 12;

        for (int i = 0; i < TABS.length; i++) {
            final int selected = i;
            Button tab = Button.builder(Component.literal(TABS[i]), b -> {
                page = selected;
                scroll = 0;
                searchQuery = "";
                if (searchBox != null) searchBox.setValue("");
                refreshTabs();
                refreshModules();
            }).pos(left + 8 + i * 69, top + 34).size(66, 20).build();
            tabButtons.add(tab);
            addRenderableWidget(tab);
        }

        searchBox = new EditBox(font, left + 8, top + 61, 484, 20, Component.literal("Search modules"));
        searchBox.setHint(Component.literal("Search this category..."));
        searchBox.setResponder(value -> {
            searchQuery = value;
            scroll = 0;
            refreshModules();
        });
        addRenderableWidget(searchBox);

        for (int i = 0; i < 10; i++) {
            final int buttonIndex = i;
            Button button = Button.builder(Component.literal(""), b -> {
                String name = visibleModuleNames[buttonIndex];
                if (name != null) activate(name);
                refreshModules();
            }).pos(left + 8, top + 92).size(240, 31).build();
            moduleButtons.add(button);
            addRenderableWidget(button);
        }

        addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
            scroll = Math.max(0, scroll - 10);
            refreshModules();
        }).pos(left + 8, height - 43).size(50, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
            scroll = Math.min(Math.max(0, filteredModules().size() - 10), scroll + 10);
            refreshModules();
        }).pos(left + 63, height - 43).size(50, 20).build());
        addRenderableWidget(Button.builder(Component.literal("DONE"), b -> onClose())
            .pos(width / 2 + 190, height - 43).size(60, 20).build());
        refreshTabs();
        refreshModules();
    }

    private void refreshTabs() {
        for (int i = 0; i < tabButtons.size(); i++) {
            tabButtons.get(i).setMessage(Component.literal((page == i ? "◆ " : "") + TABS[i]));
        }
    }

    private List<String> filteredModules() {
        String query = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
        List<String> result = new ArrayList<>();
        for (String name : MODULES[page]) {
            if (query.isEmpty() || name.toLowerCase().contains(query)) result.add(name);
        }
        return result;
    }

    private void refreshModules() {
        if (moduleButtons.isEmpty()) return;
        List<String> filtered = filteredModules();
        int start = Math.min(scroll, Math.max(0, filtered.size() - 1));
        int left = width / 2 - 250;
        int top = 12;
        for (int i = 0; i < moduleButtons.size(); i++) {
            int index = start + i;
            Button button = moduleButtons.get(i);
            if (index >= filtered.size()) {
                visibleModuleNames[i] = null;
                button.visible = false;
                continue;
            }
            String name = filtered.get(index);
            visibleModuleNames[i] = name;
            button.visible = true;
            int col = i % 2;
            int row = i / 2;
            button.setX(left + 8 + col * 246);
            button.setY(top + 92 + row * 42);
            button.setMessage(Component.literal(state(name) + name));
        }
    }

    private String state(String name) {
        return switch (name) {
            case "Coordinates" -> on(BonkClientFeatures.isShowCoordinates());
            case "FPS HUD" -> on(BonkClientFeatures.isShowFps());
            case "Ping HUD" -> on(BonkClientFeatures.isShowPing());
            case "Armour Status" -> on(BonkClientFeatures.isShowArmor());
            case "Effects Tracker" -> on(BonkClientFeatures.isShowEffects());
            case "Item Counters" -> on(BonkClientFeatures.isShowItemCounters());
            case "Inventory Summary" -> on(BonkClientFeatures.isShowInventorySummary());
            case "Dimension HUD" -> on(BonkClientFeatures.isShowDimension());
            case "Health HUD" -> on(BonkClientFeatures.isShowHealth());
            case "Hunger HUD" -> on(BonkClientFeatures.isShowHunger());
            case "Movement Speed HUD" -> on(BonkClientFeatures.isShowSpeed());
            case "Biome HUD" -> on(BonkClientFeatures.isShowBiome());
            case "World Clock" -> on(BonkClientFeatures.isShowWorldTime());
            case "Light Level HUD" -> on(BonkClientFeatures.isShowLightLevel());
            case "Durability Threshold" -> "§e[" + BonkClientFeatures.getDurabilityThreshold() + "%] §f";
            case "Durability Alerts" -> on(BonkClientFeatures.isShowDurabilityAlerts());
            case "Waypoint HUD" -> (BonkClientFeatures.isShowWaypointHud() ? "§a[ON] " : "§c[OFF] ")
                + (BonkClientFeatures.isWaypointSet() ? "§a[SET] §f" : "§7[EMPTY] §f");
            case "Notifications" -> on(BonkClientFeatures.isNotifications());
            case "Accent Theme" -> "§e[" + (BonkClientFeatures.getAccentIndex() + 1) + "/5] §f";
            case "Sort Order" -> "§e[" + BonkClientFeatures.getSortModeName() + "] §f";
            default -> "§b[RUN] §f";
        };
    }

    private static String on(boolean enabled) { return enabled ? "§a[ON] §f" : "§c[OFF] §f"; }

    private void activate(String name) {
        switch (name) {
            case "Coordinates" -> BonkClientFeatures.toggleCoordinates();
            case "FPS HUD" -> BonkClientFeatures.toggleFps();
            case "Ping HUD" -> BonkClientFeatures.togglePing();
            case "Armour Status" -> BonkClientFeatures.toggleArmor();
            case "Effects Tracker" -> BonkClientFeatures.toggleEffects();
            case "Item Counters" -> BonkClientFeatures.toggleItemCounters();
            case "Inventory Summary" -> BonkClientFeatures.toggleInventorySummary();
            case "Dimension HUD" -> BonkClientFeatures.toggleDimension();
            case "Health HUD" -> BonkClientFeatures.toggleHealth();
            case "Hunger HUD" -> BonkClientFeatures.toggleHunger();
            case "Movement Speed HUD" -> BonkClientFeatures.toggleSpeed();
            case "Biome HUD" -> BonkClientFeatures.toggleBiome();
            case "World Clock" -> BonkClientFeatures.toggleWorldTime();
            case "Light Level HUD" -> BonkClientFeatures.toggleLightLevel();
            case "Durability Threshold" -> BonkClientFeatures.cycleDurabilityThreshold();
            case "Durability Alerts" -> BonkClientFeatures.toggleDurabilityAlerts();
            case "Waypoint HUD" -> BonkClientFeatures.toggleWaypointHud();
            case "Notifications" -> BonkClientFeatures.toggleNotifications();
            case "Accent Theme" -> BonkClientFeatures.cycleAccent();
            case "HUD Editor" -> {
                BonkClientFeatures.openHudEditor();
                Minecraft.getInstance().setScreen(new BonkHudEditorScreen());
            }
            case "Sort Main Inventory" -> BonkClientFeatures.sortInventory();
            case "Sort Order" -> BonkClientFeatures.cycleSortMode();
            case "Inventory Sort Info" -> {
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.displayClientMessage(Component.literal(
                        "Only storage slots 9–35 are sorted. Hotbar and equipped armour are untouched."), true);
                }
            }
            case "Save Waypoint" -> BonkClientFeatures.saveWaypoint();
            case "Clear Waypoint" -> BonkClientFeatures.clearWaypoint();
            case "Save Profile 1" -> BonkClientFeatures.saveProfile(1);
            case "Load Profile 1" -> BonkClientFeatures.loadProfile(1);
            case "Save Profile 2" -> BonkClientFeatures.saveProfile(2);
            case "Load Profile 2" -> BonkClientFeatures.loadProfile(2);
            case "Save Profile 3" -> BonkClientFeatures.saveProfile(3);
            case "Load Profile 3" -> BonkClientFeatures.loadProfile(3);
            case "Controls Help" -> {
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.displayClientMessage(Component.literal(
                        "BONK keys: J = menu, H = HUD editor. Rebind both in Options > Controls."), true);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        int left = width / 2 - 250;
        int right = width / 2 + 250;
        graphics.fill(left, 10, right, height - 10, 0xED101722);
        int accent = BonkClientFeatures.getAccentColor();
        int pulse = 150 + (int) (70 * (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 450.0)));
        graphics.fill(left, 10, right, 10 + Math.max(2, pulse / 45), (pulse << 24) | (accent & 0x00FFFFFF));
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, "BONK CLIENT", width / 2, 19, 0xFFFFFFFF);
        graphics.drawCenteredString(font, "UTILITY MODULES  •  " + TABS[page], width / 2, 25, 0xFF9DB5C8);

        int start = Math.min(scroll, Math.max(0, filteredModules().size() - 1));
        List<String> filtered = filteredModules();
        for (int i = 0; i < 10 && start + i < filtered.size(); i++) {
            String name = filtered.get(start + i);
            String description = description(name);
            int col = i % 2;
            int row = i / 2;
            int x = left + 13 + col * 246;
            int y = 12 + 92 + row * 42;
            graphics.drawString(font, description, x + 5, y + 32, 0xFF8C9AAA, false);
        }
        graphics.drawString(font, "J: menu  •  H: HUD editor  •  Rebind in Options > Controls", left + 12, height - 66, 0xFF9DB5C8, false);
        graphics.drawString(font, "Settings and profiles: config/bonkclient.properties", left + 12, height - 54, 0xFF708396, false);
    }

    private String description(String name) {
        for (int category = 0; category < MODULES.length; category++) {
            for (int i = 0; i < MODULES[category].length; i++) {
                if (MODULES[category][i].equals(name)) return DESCRIPTIONS[category][i];
            }
        }
        return "BONK Client utility";
    }

    @Override public boolean isPauseScreen() { return false; }
}
