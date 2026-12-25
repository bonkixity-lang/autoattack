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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Auto Combat (client side). Press J to open the menu.
 *
 * Auto Attack: hits the closest hostile mob or player within 3 blocks whenever the held item's
 *              cooldown is fully recharged. Does not move or aim for you.
 * Auto Fight:  locks onto the nearest player, turns to face them, walks up to them, circle-strafes
 *              and swings. Sword only: it switches to the best sword in your hotbar and does nothing
 *              if you have none.
 */
public class AutoAttackClient implements ClientModInitializer {
	/** Attack reach in blocks (vanilla survival reach). */
	private static final double REACH = 3.0;
	/** How far away Auto Fight will lock onto a player. */
	private static final double LOCK_RANGE = 20.0;
	/** Auto Fight walks toward the target until it is this close. */
	private static final double CLOSE_ENOUGH = 2.3;

	private static KeyMapping menuKey;
	private static KeyMapping cobwebKey;
	private static boolean autoAttack = false;
	private static boolean autoFight = false;
	private static boolean cobwebCombo = false;
	private static Player cobwebTarget = null;	

	private static Player lockedTarget = null;
	private static boolean drivingKeys = false;
	private static int tickCounter = 0;
	private static int lastWarnTick = -1000;

	public static boolean isAutoAttack() { return autoAttack; }
	public static boolean isAutoFight() { return autoFight; }
	public static boolean isCobwebCombo() { return cobwebCombo; }
	public static String getCobwebKeyName() { return cobwebKey.getTranslatedKeyMessage().getString(); }

	public static void setAutoAttack(boolean value) {
		autoAttack = value;
		announce("Auto Attack", value);
	}

	public static void setCobwebCombo(boolean value) {
		cobwebCombo = value;
		cobwebTarget = null;
		announce("Cobweb Combo", value);
	}

	public static void setAutoFight(boolean value) {
		autoFight = value;
		lockedTarget = null;
		if (!value) {
			releaseKeys(Minecraft.getInstance());
		}
		announce("Auto Fight", value);
	}

	private static void announce(String name, boolean on) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			Component state = Component.literal(on ? "ON" : "OFF").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
			player.displayClientMessage(Component.literal(name + ": ").append(state), true);
		}
	}

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("autoattack", "main"));
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autoattack.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
		cobwebKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autoattack.cobweb_combo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_BACKSPACE, category));
		ClientTickEvents.END_CLIENT_TICK.register(AutoAttackClient::onTick);
	}

	private static void onTick(Minecraft mc) {
		tickCounter++;
		LocalPlayer player = mc.player;

		// Never stay switched on after leaving a world.
		if (player == null || mc.level == null || mc.gameMode == null) {
			autoAttack = false;
			autoFight = false;
			cobwebCombo = false;
			lockedTarget = null;
			cobwebTarget = null;
			drivingKeys = false;
			while (menuKey.consumeClick()) {
				// swallow presses made outside a world
			}
			return;
		}

		while (menuKey.consumeClick()) {
			if (mc.screen == null) {
				mc.setScreen(new AutoCombatScreen());
			}
		}
		while (cobwebKey.consumeClick()) {
			setCobwebCombo(!cobwebCombo);
		}

		// Pause (and let go of the keys) while a menu is open, or when dead / spectating.
		if (mc.screen != null || !player.isAlive() || player.isSpectator()) {
			releaseKeys(mc);
			return;
		}

		if (autoFight) {
			runAutoFight(mc, player);
		}
		if (autoAttack) {
			runAutoAttack(mc, player);
		}
		if (cobwebCombo) {
			runCobwebCombo(mc, player);
		}
	}

	// ------------------------------------------------------------------ Auto Attack

	private static void runAutoAttack(Minecraft mc, LocalPlayer player) {
		if (player.isUsingItem() || player.getAttackStrengthScale(0.0F) < 1.0F) {
			return;
		}
		Entity target = findNearbyTarget(mc, player);
		if (target != null) {
			attack(mc, player, target);
		}
	}

	private static Entity findNearbyTarget(Minecraft mc, LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		AABB searchArea = player.getBoundingBox().inflate(REACH + 1.0);
		List<Entity> nearby = mc.level.getEntities(player, searchArea);

		Entity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Entity entity : nearby) {
			if (!isHostileOrPlayer(player, entity)) {
				continue;
			}
			double distance = distanceToBox(eye, entity.getBoundingBox());
			if (distance > REACH || distance >= bestDistance || !player.hasLineOfSight(entity)
					|| !isLookingAtTarget(player, entity)) {
				continue;
			}
			best = entity;
			bestDistance = distance;
		}
		return best;
	}

	private static boolean isHostileOrPlayer(LocalPlayer self, Entity entity) {
		if (!(entity instanceof LivingEntity living) || entity == self) {
			return false;
		}
		if (!living.isAlive() || living.isDeadOrDying() || living.isSpectator() || self.isAlliedTo(living)) {
			return false;
		}
		if (living instanceof Player other) {
			return !other.isCreative();
		}
		return living.getType().getCategory() == MobCategory.MONSTER;
	}

	// ------------------------------------------------------------------ Cobweb Combo

	/**
	 * Toggle with the configurable Cobweb Combo key. The combo only triggers when
	 * the player is already looking directly at a valid player in normal reach.
	 */
	private static void runCobwebCombo(Minecraft mc, LocalPlayer player) {
		if (player.isUsingItem() || player.getAttackStrengthScale(0.0F) < 1.0F) {
			return;
		}
		if (cobwebTarget == null || !isLockable(player, cobwebTarget)) {
			cobwebTarget = findNearestPlayer(mc.level, player);
		}
		if (cobwebTarget == null) {
			return;
		}

		Player target = cobwebTarget;
		double distance = distanceToBox(player.getEyePosition(), target.getBoundingBox());
		if (distance > REACH || !player.hasLineOfSight(target) || !isLookingAtTarget(player, target)) {
			return;
		}

		int swordSlot = findBestSwordSlot(player);
		int webSlot = findHotbarItem(player, Items.COBWEB);
		if (swordSlot < 0 || webSlot < 0) {
			warn(player, swordSlot < 0 ? "Cobweb Combo needs a sword in your hotbar" : "Cobweb Combo needs cobwebs in your hotbar");
			return;
		}

		int previousSlot = player.getInventory().getSelectedSlot();
		player.getInventory().setSelectedSlot(swordSlot);
		attack(mc, player, target);

		// Place into the target's feet-level cell by clicking the top of the block
		// directly beneath it. The server still performs the final placement check.
		BlockPos supportPos = BlockPos.containing(target.getX(), target.getY() - 0.05, target.getZ());
		BlockPos webPos = supportPos.above();
		if (mc.level.getBlockState(webPos).canBeReplaced()) {
			Vec3 hit = Vec3.atCenterOf(supportPos).add(0.0, 0.5, 0.0);
			player.getInventory().setSelectedSlot(webSlot);
			mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
					new BlockHitResult(hit, Direction.UP, supportPos, false));
		}
		player.getInventory().setSelectedSlot(previousSlot == webSlot || previousSlot == swordSlot ? swordSlot : previousSlot);
	}

	private static int findHotbarItem(LocalPlayer player, net.minecraft.world.item.Item item) {
		for (int slot = 0; slot < 9; slot++) {
			if (player.getInventory().getItem(slot).is(item)) {
				return slot;
			}
		}
		return -1;
	}

	// ------------------------------------------------------------------ Auto Fight

	private static void runAutoFight(Minecraft mc, LocalPlayer player) {
		// Sword only: make sure a sword is in hand.
		if (!player.getMainHandItem().is(ItemTags.SWORDS)) {
			int slot = findBestSwordSlot(player);
			if (slot < 0) {
				warn(player, "Auto Fight needs a sword in your hotbar");
				releaseKeys(mc);
				return;
			}
			player.getInventory().setSelectedSlot(slot);
		}

		// Lock onto the nearest player (and stay locked until they die or get out of range).
		if (lockedTarget == null || !isLockable(player, lockedTarget)) {
			lockedTarget = findNearestPlayer(mc.level, player);
		}
		if (lockedTarget == null) {
			releaseKeys(mc);
			return;
		}
		Player target = lockedTarget;

		// Instantly face them.
		Vec3 eye = player.getEyePosition();
		AABB box = target.getBoundingBox();
		double dx = (box.minX + box.maxX) / 2.0 - eye.x;
		double dy = box.minY + (box.maxY - box.minY) * 0.7 - eye.y;
		double dz = (box.minZ + box.maxZ) / 2.0 - eye.z;
		double flat = Math.sqrt(dx * dx + dz * dz);
		player.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F);
		player.setXRot((float) -Math.toDegrees(Math.atan2(dy, flat)));

		// Walk up to them, sprint when far away, circle-strafe when close.
		double distance = distanceToBox(eye, box);
		boolean forward = distance > CLOSE_ENOUGH;
		boolean strafeLeft = false;
		boolean strafeRight = false;
		if (distance <= 4.0) {
			boolean leftPhase = (tickCounter / 25) % 2 == 0;
			strafeLeft = leftPhase;
			strafeRight = !leftPhase;
		}
		mc.options.keyUp.setDown(forward);
		mc.options.keySprint.setDown(distance > 3.5);
		mc.options.keyLeft.setDown(strafeLeft);
		mc.options.keyRight.setDown(strafeRight);
		drivingKeys = true;

		// Swing when the sword is recharged and they are in reach.
		if (distance <= REACH && !player.isUsingItem() && player.getAttackStrengthScale(0.0F) >= 1.0F
				&& player.hasLineOfSight(target) && isLookingAtTarget(player, target)) {
			attack(mc, player, target);
		}
	}

	private static int findBestSwordSlot(LocalPlayer player) {
		Inventory inventory = player.getInventory();
		int bestSlot = -1;
		int bestDurability = -1;
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.is(ItemTags.SWORDS) && stack.getMaxDamage() > bestDurability) {
				bestSlot = slot;
				bestDurability = stack.getMaxDamage();
			}
		}
		return bestSlot;
	}

	private static Player findNearestPlayer(ClientLevel level, LocalPlayer self) {
		Vec3 eye = self.getEyePosition();
		Player best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Player other : level.players()) {
			if (!isLockable(self, other)) {
				continue;
			}
			double distance = distanceToBox(eye, other.getBoundingBox());
			if (distance < bestDistance) {
				best = other;
				bestDistance = distance;
			}
		}
		return best;
	}

	private static boolean isLockable(LocalPlayer self, Player other) {
		if (other == self || !other.isAlive() || other.isDeadOrDying() || other.isSpectator() || other.isCreative() || self.isAlliedTo(other)) {
			return false;
		}
		return distanceToBox(self.getEyePosition(), other.getBoundingBox()) <= LOCK_RANGE;
	}

	// ------------------------------------------------------------------ helpers

	private static void attack(Minecraft mc, LocalPlayer player, Entity target) {
		mc.gameMode.attack(player, target);
		player.swing(InteractionHand.MAIN_HAND);
	}

	private static void releaseKeys(Minecraft mc) {
		if (drivingKeys) {
			mc.options.keyUp.setDown(false);
			mc.options.keySprint.setDown(false);
			mc.options.keyLeft.setDown(false);
			mc.options.keyRight.setDown(false);
			drivingKeys = false;
		}
	}

	private static void warn(LocalPlayer player, String text) {
		if (tickCounter - lastWarnTick > 60) {
			lastWarnTick = tickCounter;
			player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.YELLOW), true);
		}
	}

	/**
	 * True only when the player's view ray actually intersects the target's hitbox
	 * within normal attack reach. This prevents attacks on entities behind or
	 * beside the player, even when they are close enough.
	 */
	private static boolean isLookingAtTarget(LocalPlayer player, Entity target) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(REACH));
		return target.getBoundingBox().clip(eye, end).isPresent();
	}

	/** Shortest distance from a point to a bounding box (0 if the point is inside it). */
	private static double distanceToBox(Vec3 point, AABB box) {
		double dx = Math.max(Math.max(box.minX - point.x, 0.0), point.x - box.maxX);
		double dy = Math.max(Math.max(box.minY - point.y, 0.0), point.y - box.maxY);
		double dz = Math.max(Math.max(box.minZ - point.z, 0.0), point.z - box.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
