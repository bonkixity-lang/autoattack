package dev.autoattack.client;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Auto Attack (client side).
 *
 * Press J to switch it on or off. While it is on, the mod attacks the closest hostile mob or
 * player within {@link #REACH} blocks, but only once the held item's attack cooldown is fully
 * recharged. The vanilla cooldown already depends on the item in your hand (sword, axe, mace,
 * fist ...), so every weapon is automatically timed correctly.
 */
public class AutoAttackClient implements ClientModInitializer {
	/** Attack reach in blocks (vanilla survival reach). */
	private static final double REACH = 3.0;

	private static KeyMapping toggleKey;
	private static boolean enabled = false;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("autoattack", "main"));
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autoattack.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
		ClientTickEvents.END_CLIENT_TICK.register(AutoAttackClient::onTick);
	}

	private static void onTick(Minecraft mc) {
		LocalPlayer player = mc.player;

		// Never stay switched on after leaving a world.
		if (player == null || mc.level == null || mc.gameMode == null) {
			enabled = false;
			while (toggleKey.consumeClick()) {
				// swallow presses made outside a world
			}
			return;
		}

		while (toggleKey.consumeClick()) {
			enabled = !enabled;
			Component state = Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
			player.displayClientMessage(Component.literal("Auto Attack: ").append(state), true);
		}

		if (!enabled) {
			return;
		}

		// Do nothing in menus, while dead, spectating, or while eating/blocking/charging an item.
		if (mc.screen != null || !player.isAlive() || player.isSpectator() || player.isUsingItem()) {
			return;
		}

		// Wait until the held item's cooldown is completely recharged (1.0 = full strength).
		if (player.getAttackStrengthScale(0.0F) < 1.0F) {
			return;
		}

		Entity target = findTarget(mc, player);
		if (target == null) {
			return;
		}

		mc.gameMode.attack(player, target);
		player.swing(InteractionHand.MAIN_HAND);
	}

	private static Entity findTarget(Minecraft mc, LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		AABB searchArea = player.getBoundingBox().inflate(REACH + 1.0);
		List<Entity> nearby = mc.level.getEntities(player, searchArea);

		Entity best = null;
		double bestDistance = Double.MAX_VALUE;

		for (Entity entity : nearby) {
			if (!isValidTarget(player, entity)) {
				continue;
			}

			double distance = distanceToBox(eye, entity.getBoundingBox());
			if (distance > REACH || distance >= bestDistance) {
				continue;
			}

			// No hitting through walls.
			if (!player.hasLineOfSight(entity)) {
				continue;
			}

			best = entity;
			bestDistance = distance;
		}

		return best;
	}

	/** Hostile mobs and other players only. Passive animals, pets, items, etc. are ignored. */
	private static boolean isValidTarget(LocalPlayer self, Entity entity) {
		if (!(entity instanceof LivingEntity living) || entity == self) {
			return false;
		}
		if (!living.isAlive() || living.isDeadOrDying() || living.isSpectator()) {
			return false;
		}
		if (self.isAlliedTo(living)) { // same team
			return false;
		}
		if (living instanceof Player other) {
			return !other.isCreative();
		}
		return living.getType().getCategory() == MobCategory.MONSTER;
	}

	/** Shortest distance from a point to a bounding box (0 if the point is inside it). */
	private static double distanceToBox(Vec3 point, AABB box) {
		double dx = Math.max(Math.max(box.minX - point.x, 0.0), point.x - box.maxX);
		double dy = Math.max(Math.max(box.minY - point.y, 0.0), point.y - box.maxY);
		double dz = Math.max(Math.max(box.minZ - point.z, 0.0), point.z - box.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
