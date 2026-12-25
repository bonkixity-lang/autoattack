package dev.autoattack.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.Vec3;

/** General BONK Client HUD, inventory and configuration utilities. */
public final class BonkClientFeatures {
    private static boolean showCoordinates = true;
    private static boolean showArmor = true;
    private static boolean showEffects = true;
    private static boolean showFps = true;
    private static boolean showPing = true;
    private static boolean showItemCounters = true;
    private static boolean showDurabilityAlerts = true;
    private static boolean showWaypointHud = true;
    private static boolean showInventorySummary = true;
    private static boolean showDimension = true;
    private static boolean showHealth = true;
    private static boolean showHunger = true;
    private static boolean showBiome = true;
    private static boolean showWorldTime = true;
    private static boolean showLightLevel = false;
    private static boolean showSpeed = false;
    private static boolean notifications = true;
    private static int accentIndex = 0;
    private static int hudX = 8;
    private static int hudY = 8;
    private static boolean hudEditorOpen = false;
    private static double waypointX;
    private static double waypointY;
    private static double waypointZ;
    private static String waypointDimension = "";
    private static boolean waypointSet = false;
    private static int tickCounter = 0;
    private static int lastDurabilityNotice = -10000;
    private static int durabilityThreshold = 15;
    private static int sortMode = 0;
    private static Path configPath;
    private static KeyMapping hudEditorKey;

    private static final int[] ACCENTS = {
        0xFF43D9C5, 0xFF8D7BFF, 0xFFFFB454, 0xFFFF6F91, 0xFF69A7FF
    };

    private BonkClientFeatures() { }

    public static void initialize() {
        Minecraft mc = Minecraft.getInstance();
        configPath = mc.gameDirectory.toPath().resolve("config").resolve("bonkclient.properties");
        load();
        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("bonkclient", "utilities"));
        hudEditorKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.bonkclient.hud_editor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("bonkclient", "utility_hud"), BonkClientFeatures::renderHud);
    }

    public static void onTick(Minecraft mc) {
        tickCounter++;
        if (hudEditorKey != null) {
            while (hudEditorKey.consumeClick()) {
                if (mc.screen == null) {
                    hudEditorOpen = true;
                    mc.setScreen(new BonkHudEditorScreen());
                }
            }
        }
        LocalPlayer player = mc.player;
        if (player != null && showDurabilityAlerts && tickCounter - lastDurabilityNotice >= 100) {
            int lowest = lowestArmorDurability(player);
            if (lowest >= 0 && lowest <= durabilityThreshold) {
                lastDurabilityNotice = tickCounter;
                notifyPlayer(player, "Armour durability is low (" + lowest + "%)");
            }
        }
    }

    private static void renderHud(GuiGraphics graphics, net.minecraft.client.DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;

        List<String> lines = new ArrayList<>();
        if (showCoordinates) {
            lines.add(String.format("XYZ  %.1f / %.1f / %.1f", player.getX(), player.getY(), player.getZ()));
        }
        if (showFps) lines.add("FPS  " + mc.getFps());
        if (showPing && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(player.getUUID());
            if (info != null) lines.add("PING  " + info.getLatency() + " ms");
        }
        if (showArmor) {
            int durability = lowestArmorDurability(player);
            lines.add("ARMOUR  " + (durability < 0 ? "None" : durability + "% lowest"));
        }
        if (showEffects) {
            int effects = player.getActiveEffects().size();
            lines.add("EFFECTS  " + effects + " active");
            int shown = 0;
            for (var effect : player.getActiveEffects()) {
                if (shown++ >= 3) break;
                String name = effect.getEffect().value().getDisplayName().getString();
                int seconds = effect.getDuration() / 20;
                lines.add("  " + name + "  " + (seconds / 60) + ":" + String.format("%02d", seconds % 60));
            }
        }
        if (showItemCounters) {
            lines.add("ITEMS  Pearls " + countItem(player, Items.ENDER_PEARL)
                + "  Gaps " + countItem(player, Items.GOLDEN_APPLE)
                + "  Webs " + countItem(player, Items.COBWEB)
                + "  Totems " + countItem(player, Items.TOTEM_OF_UNDYING)
                + "  XP " + countItem(player, Items.EXPERIENCE_BOTTLE));
        }
        if (showInventorySummary) {
            int filled = 0;
            for (int slot = 0; slot < 36; slot++) if (!player.getInventory().getItem(slot).isEmpty()) filled++;
            lines.add("INVENTORY  " + filled + "/36 slots filled  •  " + (36 - filled) + " free");
        }
        if (showDimension) {
            lines.add("WORLD  " + mc.level.dimension().identifier());
        }
        if (showHealth) {
            lines.add(String.format("HEALTH  %.1f / %.1f", player.getHealth(), player.getMaxHealth()));
        }
        if (showHunger) {
            lines.add("HUNGER  " + player.getFoodData().getFoodLevel() + "/20");
        }
        if (showBiome) {
            String biome = mc.level.getBiome(player.blockPosition()).unwrapKey()
                .map(key -> key.identifier().toString()).orElse("Unknown");
            lines.add("BIOME  " + biome);
        }
        if (showWorldTime) {
            long worldTicks = Math.floorMod(mc.level.getDayTime(), 24000L);
            int hour = (int) ((worldTicks / 1000L + 6L) % 24L);
            int minute = (int) (worldTicks % 1000L * 60L / 1000L);
            long day = Math.floorDiv(mc.level.getDayTime(), 24000L) + 1L;
            lines.add(String.format("WORLD TIME  Day %d  %02d:%02d", day, hour, minute));
        }
        if (showLightLevel) {
            lines.add("LIGHT  " + mc.level.getMaxLocalRawBrightness(player.blockPosition()) + "/15");
        }
        if (showSpeed) {
            lines.add(String.format("SPEED  %.2f blocks/s", player.getDeltaMovement().horizontalDistance() * 20.0));
        }
        if (showDurabilityAlerts) {
            int durability = lowestArmorDurability(player);
            if (durability >= 0 && durability <= durabilityThreshold) lines.add("! LOW ARMOUR DURABILITY");
        }
        if (showWaypointHud && waypointSet) {
            String currentDimension = mc.level.dimension().identifier().toString();
            if (currentDimension.equals(waypointDimension)) {
                double distance = player.position().distanceTo(new Vec3(waypointX, waypointY, waypointZ));
                lines.add(String.format("WAYPOINT  %.0f m  (%.0f, %.0f, %.0f)", distance,
                    waypointX, waypointY, waypointZ));
            } else {
                lines.add("WAYPOINT  in another dimension");
            }
        }
        if (lines.isEmpty()) return;

        int lineHeight = 12;
        int width = 0;
        for (String line : lines) width = Math.max(width, mc.font.width(line));
        int height = lines.size() * lineHeight + 24;
        int x = Math.max(2, Math.min(hudX, graphics.guiWidth() - width - 18));
        int y = Math.max(2, Math.min(hudY, graphics.guiHeight() - height - 2));
        graphics.fill(x, y, x + width + 14, y + height, 0xB9101722);
        graphics.fill(x, y, x + 2, y + height, ACCENTS[accentIndex]);
        graphics.drawString(mc.font, "BONK CLIENT", x + 8, y + 4, ACCENTS[accentIndex], false);
        int rowY = y + 17;
        for (String line : lines) {
            graphics.drawString(mc.font, line, x + 8, rowY, 0xFFE7EEF7, false);
            rowY += lineHeight;
        }
        if (hudEditorOpen) {
            graphics.fill(x - 3, y - 3, x + width + 17, y + height + 3, 0x5543D9C5);
        }
    }

    public static boolean isShowCoordinates() { return showCoordinates; }
    public static boolean isShowArmor() { return showArmor; }
    public static boolean isShowEffects() { return showEffects; }
    public static boolean isShowFps() { return showFps; }
    public static boolean isShowPing() { return showPing; }
    public static boolean isShowItemCounters() { return showItemCounters; }
    public static boolean isShowDurabilityAlerts() { return showDurabilityAlerts; }
    public static boolean isShowWaypointHud() { return showWaypointHud; }
    public static boolean isShowInventorySummary() { return showInventorySummary; }
    public static boolean isShowDimension() { return showDimension; }
    public static boolean isShowHealth() { return showHealth; }
    public static boolean isShowHunger() { return showHunger; }
    public static boolean isShowBiome() { return showBiome; }
    public static boolean isShowWorldTime() { return showWorldTime; }
    public static boolean isShowLightLevel() { return showLightLevel; }
    public static boolean isShowSpeed() { return showSpeed; }
    public static int getDurabilityThreshold() { return durabilityThreshold; }
    public static String getSortModeName() { return switch (sortMode) { case 1 -> "Stack size"; case 2 -> "Reverse ID"; default -> "Item ID"; }; }
    public static boolean isNotifications() { return notifications; }
    public static boolean isWaypointSet() { return waypointSet; }
    public static int getAccentColor() { return ACCENTS[accentIndex]; }
    public static int getAccentIndex() { return accentIndex; }
    public static int getHudX() { return hudX; }
    public static int getHudY() { return hudY; }
    public static boolean isHudEditorOpen() { return hudEditorOpen; }
    public static void openHudEditor() { hudEditorOpen = true; save(); }

    public static void toggleCoordinates() { showCoordinates = !showCoordinates; save(); }
    public static void toggleArmor() { showArmor = !showArmor; save(); }
    public static void toggleEffects() { showEffects = !showEffects; save(); }
    public static void toggleFps() { showFps = !showFps; save(); }
    public static void togglePing() { showPing = !showPing; save(); }
    public static void toggleItemCounters() { showItemCounters = !showItemCounters; save(); }
    public static void toggleDurabilityAlerts() { showDurabilityAlerts = !showDurabilityAlerts; save(); }
    public static void toggleWaypointHud() { showWaypointHud = !showWaypointHud; save(); }
    public static void toggleInventorySummary() { showInventorySummary = !showInventorySummary; save(); }
    public static void toggleDimension() { showDimension = !showDimension; save(); }
    public static void toggleHealth() { showHealth = !showHealth; save(); }
    public static void toggleHunger() { showHunger = !showHunger; save(); }
    public static void toggleBiome() { showBiome = !showBiome; save(); }
    public static void toggleWorldTime() { showWorldTime = !showWorldTime; save(); }
    public static void toggleLightLevel() { showLightLevel = !showLightLevel; save(); }
    public static void toggleSpeed() { showSpeed = !showSpeed; save(); }
    public static void cycleDurabilityThreshold() { durabilityThreshold = durabilityThreshold >= 25 ? 5 : durabilityThreshold + 5; save(); }
    public static void cycleSortMode() { sortMode = (sortMode + 1) % 3; save(); }
    public static void toggleNotifications() { notifications = !notifications; save(); }
    public static void cycleAccent() { accentIndex = (accentIndex + 1) % ACCENTS.length; save(); }

    public static void setHudPosition(int x, int y) {
        hudX = Math.max(0, Math.min(2000, x));
        hudY = Math.max(0, Math.min(2000, y));
        save();
    }

    public static void closeHudEditor() {
        hudEditorOpen = false;
        save();
    }

    public static void saveWaypoint() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().level == null) return;
        waypointX = player.getX();
        waypointY = player.getY();
        waypointZ = player.getZ();
        waypointDimension = Minecraft.getInstance().level.dimension().identifier().toString();
        waypointSet = true;
        save();
        notifyPlayer(player, "Waypoint saved at your current location");
    }

    public static void clearWaypoint() {
        waypointSet = false;
        save();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) notifyPlayer(player, "Waypoint cleared");
    }

    public static void sortInventory() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;
        if (player.containerMenu != player.inventoryMenu) {
            notifyPlayer(player, "Close the open container before sorting your inventory");
            return;
        }
        var inventory = player.getInventory();
        List<ItemStack> desired = new ArrayList<>();
        for (int slot = 9; slot <= 35; slot++) desired.add(inventory.getItem(slot).copy());
        Comparator<ItemStack> byId = Comparator.comparing((ItemStack stack) -> stack.isEmpty()
            ? "~" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        Comparator<ItemStack> comparator = switch (sortMode) {
            case 1 -> Comparator.comparing((ItemStack stack) -> stack.isEmpty() ? 1 : 0)
                .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()).thenComparing(byId);
            case 2 -> Comparator.comparing((ItemStack stack) -> stack.isEmpty() ? 1 : 0).thenComparing(byId.reversed());
            default -> Comparator.comparing((ItemStack stack) -> stack.isEmpty() ? 1 : 0).thenComparing(byId);
        };
        desired.sort(comparator);

        // Use normal inventory click transactions so the server receives the same swaps.
        int containerId = player.inventoryMenu.containerId;
        for (int offset = 0; offset < desired.size(); offset++) {
            int targetSlot = 9 + offset;
            ItemStack wanted = desired.get(offset);
            if (ItemStack.matches(inventory.getItem(targetSlot), wanted)) continue;
            int sourceSlot = -1;
            for (int candidate = targetSlot + 1; candidate <= 35; candidate++) {
                if (ItemStack.matches(inventory.getItem(candidate), wanted)) {
                    sourceSlot = candidate;
                    break;
                }
            }
            if (sourceSlot < 0) continue;
            mc.gameMode.handleInventoryMouseClick(containerId, targetSlot, 0, ClickType.PICKUP, player);
            mc.gameMode.handleInventoryMouseClick(containerId, sourceSlot, 0, ClickType.PICKUP, player);
            mc.gameMode.handleInventoryMouseClick(containerId, targetSlot, 0, ClickType.PICKUP, player);
        }
        notifyPlayer(player, "Main inventory sorted (hotbar and armour untouched)");
    }

    public static void saveProfile(int slot) {
        if (configPath == null || slot < 1 || slot > 3) return;
        save();
        Path profile = configPath.resolveSibling("bonkclient-profile-" + slot + ".properties");
        try {
            Files.copy(configPath, profile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            notifyPlayer(Minecraft.getInstance().player, "Saved BONK profile " + slot);
        } catch (IOException ignored) { }
    }

    public static void loadProfile(int slot) {
        if (configPath == null || slot < 1 || slot > 3) return;
        Path profile = configPath.resolveSibling("bonkclient-profile-" + slot + ".properties");
        if (!Files.exists(profile)) {
            notifyPlayer(Minecraft.getInstance().player, "Profile " + slot + " is empty");
            return;
        }
        try {
            Files.copy(profile, configPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            load();
            notifyPlayer(Minecraft.getInstance().player, "Loaded BONK profile " + slot);
        } catch (IOException ignored) { }
    }

    public static int lowestArmorDurability(LocalPlayer player) {
        int lowest = 101;
        boolean found = false;
        // In 1.21.11 equipment is exposed through EquipmentSlot rather than
        // the older LivingEntity#getArmorSlots() iterable.
        EquipmentSlot[] armorSlots = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        for (EquipmentSlot slot : armorSlots) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                int percent = Math.max(0, 100 - (stack.getDamageValue() * 100 / stack.getMaxDamage()));
                lowest = Math.min(lowest, percent);
                found = true;
            }
        }
        return found ? lowest : -1;
    }

    private static int countItem(LocalPlayer player, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private static void notifyPlayer(LocalPlayer player, String message) {
        if (player != null && notifications) {
            player.displayClientMessage(Component.literal("[BONK] " + message), true);
        }
    }

    private static void load() {
        Properties p = new Properties();
        try {
            if (Files.exists(configPath)) try (var in = Files.newInputStream(configPath)) { p.load(in); }
            showCoordinates = Boolean.parseBoolean(p.getProperty("showCoordinates", "true"));
            showArmor = Boolean.parseBoolean(p.getProperty("showArmor", "true"));
            showEffects = Boolean.parseBoolean(p.getProperty("showEffects", "true"));
            showFps = Boolean.parseBoolean(p.getProperty("showFps", "true"));
            showPing = Boolean.parseBoolean(p.getProperty("showPing", "true"));
            showItemCounters = Boolean.parseBoolean(p.getProperty("showItemCounters", "true"));
            showDurabilityAlerts = Boolean.parseBoolean(p.getProperty("showDurabilityAlerts", "true"));
            showWaypointHud = Boolean.parseBoolean(p.getProperty("showWaypointHud", "true"));
            showInventorySummary = Boolean.parseBoolean(p.getProperty("showInventorySummary", "true"));
            showDimension = Boolean.parseBoolean(p.getProperty("showDimension", "true"));
            showHealth = Boolean.parseBoolean(p.getProperty("showHealth", "true"));
            showHunger = Boolean.parseBoolean(p.getProperty("showHunger", "true"));
            showBiome = Boolean.parseBoolean(p.getProperty("showBiome", "true"));
            showWorldTime = Boolean.parseBoolean(p.getProperty("showWorldTime", "true"));
            showLightLevel = Boolean.parseBoolean(p.getProperty("showLightLevel", "false"));
            showSpeed = Boolean.parseBoolean(p.getProperty("showSpeed", "false"));
            durabilityThreshold = Math.max(5, Math.min(25, Integer.parseInt(p.getProperty("durabilityThreshold", "15"))));
            sortMode = Math.max(0, Math.min(2, Integer.parseInt(p.getProperty("sortMode", "0"))));
            notifications = Boolean.parseBoolean(p.getProperty("notifications", "true"));
            accentIndex = Math.max(0, Math.min(ACCENTS.length - 1, Integer.parseInt(p.getProperty("accentIndex", "0"))));
            hudX = Math.max(0, Integer.parseInt(p.getProperty("hudX", "8")));
            hudY = Math.max(0, Integer.parseInt(p.getProperty("hudY", "8")));
            waypointSet = Boolean.parseBoolean(p.getProperty("waypointSet", "false"));
            waypointX = Double.parseDouble(p.getProperty("waypointX", "0"));
            waypointY = Double.parseDouble(p.getProperty("waypointY", "0"));
            waypointZ = Double.parseDouble(p.getProperty("waypointZ", "0"));
            waypointDimension = p.getProperty("waypointDimension", "");
        } catch (Exception ignored) { }
    }

    private static void save() {
        if (configPath == null) return;
        Properties p = new Properties();
        p.setProperty("showCoordinates", Boolean.toString(showCoordinates));
        p.setProperty("showArmor", Boolean.toString(showArmor));
        p.setProperty("showEffects", Boolean.toString(showEffects));
        p.setProperty("showFps", Boolean.toString(showFps));
        p.setProperty("showPing", Boolean.toString(showPing));
        p.setProperty("showItemCounters", Boolean.toString(showItemCounters));
        p.setProperty("showDurabilityAlerts", Boolean.toString(showDurabilityAlerts));
        p.setProperty("showWaypointHud", Boolean.toString(showWaypointHud));
        p.setProperty("showInventorySummary", Boolean.toString(showInventorySummary));
        p.setProperty("showDimension", Boolean.toString(showDimension));
        p.setProperty("showHealth", Boolean.toString(showHealth));
        p.setProperty("showHunger", Boolean.toString(showHunger));
        p.setProperty("showBiome", Boolean.toString(showBiome));
        p.setProperty("showWorldTime", Boolean.toString(showWorldTime));
        p.setProperty("showLightLevel", Boolean.toString(showLightLevel));
        p.setProperty("showSpeed", Boolean.toString(showSpeed));
        p.setProperty("durabilityThreshold", Integer.toString(durabilityThreshold));
        p.setProperty("sortMode", Integer.toString(sortMode));
        p.setProperty("notifications", Boolean.toString(notifications));
        p.setProperty("accentIndex", Integer.toString(accentIndex));
        p.setProperty("hudX", Integer.toString(hudX));
        p.setProperty("hudY", Integer.toString(hudY));
        p.setProperty("waypointSet", Boolean.toString(waypointSet));
        p.setProperty("waypointX", Double.toString(waypointX));
        p.setProperty("waypointY", Double.toString(waypointY));
        p.setProperty("waypointZ", Double.toString(waypointZ));
        p.setProperty("waypointDimension", waypointDimension);
        try {
            Files.createDirectories(configPath.getParent());
            try (var out = Files.newOutputStream(configPath)) { p.store(out, "BONK Client settings"); }
        } catch (IOException ignored) { }
    }
}
