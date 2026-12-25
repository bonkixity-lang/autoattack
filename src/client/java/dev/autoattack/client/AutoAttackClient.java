package dev.autoattack.client;

import java.util.List;
import java.util.Properties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.util.Mth;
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
	private static double lockRange = 20.0;
	/** Auto Fight walks toward the target until it is this close. */
	private static double closeEnough = 2.3;

	private static KeyMapping menuKey;
	private static KeyMapping cobwebKey;
	private static boolean autoAttack = false;
	private static boolean autoFight = false;
	private static boolean cobwebComboRequested = false;
	private static boolean shieldBreaker = true;
	private static int shieldSwordHits = 3;
	private static Player shieldCountTarget = null;
	private static int swordHitsOnShield = 0;
	private static int critWaitTicks = 0;
	private static Player cobwebTarget = null;
	private static int cobwebStage = 0; // 0 idle, 1 acquire/crit, 2 place after hit
	private static int cobwebDelay = 0;
	private static int survivalActionCooldown = 0;
	private static int retreatTicks = 0;
	private static int savedCombatSlot = -1;

	private static Player lockedTarget = null;
	private static boolean drivingKeys = false;
	private static int tickCounter = 0;
	private static int lastWarnTick = -1000;
	private static boolean showCoordinates = true;
	private static boolean showArmorStatus = true;
	private static boolean showEffectStatus = true;
	private static boolean showTargetStatus = true;
	private static Path configPath;


	public static boolean isAutoAttack() { return autoAttack; }
	public static boolean isAutoFight() { return autoFight; }
	public static boolean isCobwebCombo() { return cobwebComboRequested; }
	public static boolean isShieldBreaker() { return shieldBreaker; }
	public static int getShieldSwordHits() { return shieldSwordHits; }
	public static boolean showCoordinates() { return showCoordinates; }
	public static boolean showArmorStatus() { return showArmorStatus; }
	public static boolean showEffectStatus() { return showEffectStatus; }
	public static boolean showTargetStatus() { return showTargetStatus; }
	public static double getLockRange() { return lockRange; }
	public static double getCloseEnough() { return closeEnough; }

	public static void cycleLockRange() {
		lockRange = lockRange >= 30.0 ? 10.0 : lockRange + 5.0;
		saveConfig();
	}
	public static void cycleSpacing() {
		closeEnough = closeEnough >= 3.2 ? 2.0 : Math.round((closeEnough + 0.3) * 10.0) / 10.0;
		saveConfig();
	}
	public static void toggleCoordinates() { showCoordinates = !showCoordinates; saveConfig(); }
	public static void toggleArmorStatus() { showArmorStatus = !showArmorStatus; saveConfig(); }
	public static void toggleEffectStatus() { showEffectStatus = !showEffectStatus; saveConfig(); }
	public static void toggleTargetStatus() { showTargetStatus = !showTargetStatus; saveConfig(); }
	public static void cycleShieldSwordHits() {
		shieldSwordHits = shieldSwordHits >= 5 ? 1 : shieldSwordHits + 1;
		saveConfig();
	}

	private static void loadConfig() {
		Minecraft mc = Minecraft.getInstance();
		configPath = mc.gameDirectory.toPath().resolve("config").resolve("autoattack.properties");
		Properties p = new Properties();
		try {
			if (Files.exists(configPath)) {
				try (var in = Files.newInputStream(configPath)) { p.load(in); }
			}
			autoAttack = Boolean.parseBoolean(p.getProperty("autoAttack", "false"));
			autoFight = Boolean.parseBoolean(p.getProperty("autoFight", "false"));
			shieldBreaker = Boolean.parseBoolean(p.getProperty("shieldBreaker", "true"));
			shieldSwordHits = Math.max(1, Math.min(5, Integer.parseInt(p.getProperty("shieldSwordHits", "3"))));
			showCoordinates = Boolean.parseBoolean(p.getProperty("showCoordinates", "true"));
			showArmorStatus = Boolean.parseBoolean(p.getProperty("showArmorStatus", "true"));
			showEffectStatus = Boolean.parseBoolean(p.getProperty("showEffectStatus", "true"));
			showTargetStatus = Boolean.parseBoolean(p.getProperty("showTargetStatus", "true"));
			lockRange = Double.parseDouble(p.getProperty("lockRange", "20.0"));
			closeEnough = Double.parseDouble(p.getProperty("closeEnough", "2.3"));
		} catch (Exception ignored) { }
	}

	private static void saveConfig() {
		if (configPath == null) return;
		Properties p = new Properties();
		p.setProperty("autoAttack", Boolean.toString(autoAttack));
		p.setProperty("autoFight", Boolean.toString(autoFight));
		p.setProperty("shieldBreaker", Boolean.toString(shieldBreaker));
		p.setProperty("shieldSwordHits", Integer.toString(shieldSwordHits));
		p.setProperty("showCoordinates", Boolean.toString(showCoordinates));
		p.setProperty("showArmorStatus", Boolean.toString(showArmorStatus));
		p.setProperty("showEffectStatus", Boolean.toString(showEffectStatus));
		p.setProperty("showTargetStatus", Boolean.toString(showTargetStatus));
		p.setProperty("lockRange", Double.toString(lockRange));
		p.setProperty("closeEnough", Double.toString(closeEnough));
		try {
			Files.createDirectories(configPath.getParent());
			try (var out = Files.newOutputStream(configPath)) { p.store(out, "AutoCombat settings"); }
		} catch (IOException ignored) { }
	}
	public static String getCobwebKeyName() { return cobwebKey.getTranslatedKeyMessage().getString(); }

	public static void setAutoAttack(boolean value) {
		autoAttack = value;
		saveConfig();
		announce("Auto Attack", value);
	}

	public static void activateCobwebCombo() {
		// A key press starts exactly one sequence. It is never a persistent toggle.
		if (cobwebStage == 0) {
			cobwebComboRequested = true;
			cobwebTarget = null;
			cobwebStage = 1;
			cobwebDelay = 0;
			announce("Cobweb Combo", true);
		}
	}

	public static void setShieldBreaker(boolean value) {
		shieldBreaker = value;
		saveConfig();
		announce("Shield Breaker", value);
	}

	public static void setAutoFight(boolean value) {
		autoFight = value;
		saveConfig();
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
		loadConfig();
		ClientTickEvents.END_CLIENT_TICK.register(AutoAttackClient::onTick);
	}

	private static void onTick(Minecraft mc) {
		tickCounter++;
		LocalPlayer player = mc.player;

		// Never stay switched on after leaving a world.
		if (player == null || mc.level == null || mc.gameMode == null) {
			autoAttack = false;
			autoFight = false;
			cobwebComboRequested = false;
			cobwebStage = 0;
			cobwebTarget = null;
			savedCombatSlot = -1;
			lockedTarget = null;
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
			activateCobwebCombo();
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
		if (cobwebComboRequested) {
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

	/** One key press runs a single approach -> falling hit -> cobweb -> stop sequence. */
	private static void runCobwebCombo(Minecraft mc, LocalPlayer player) {
		// One-shot state machine: acquire and land one sword hit, place one web,
		// restore the previous hotbar slot, then return all movement control.
		if (cobwebStage == 1) {
			if (cobwebTarget == null || !isLockable(player, cobwebTarget)) {
				cobwebTarget = findNearestPlayer(mc.level, player);
			}
			Player target = cobwebTarget;
			if (target == null) { finishCobwebCombo(player, "No valid player nearby"); return; }
			int swordSlot = findBestSwordSlot(player);
			int webSlot = findHotbarItem(player, Items.COBWEB);
			if (swordSlot < 0 || webSlot < 0) {
				finishCobwebCombo(player, swordSlot < 0 ? "Cobweb Combo needs a sword in your hotbar" : "Cobweb Combo needs cobwebs in your hotbar");
				return;
			}
			if (savedCombatSlot < 0) savedCombatSlot = player.getInventory().getSelectedSlot();
			player.getInventory().setSelectedSlot(swordSlot);
			faceTargetSmooth(player, target, 0.42F);
			double comboDistance = distanceToBox(player.getEyePosition(), target.getBoundingBox());
			mc.options.keyUp.setDown(comboDistance > 2.7);
			mc.options.keySprint.setDown(comboDistance > 3.5);
			drivingKeys = true;
			if (comboDistance <= REACH
					&& player.hasLineOfSight(target) && isLookingAtTarget(player, target)
					&& !player.isUsingItem() && player.getAttackStrengthScale(0.0F) >= 1.0F) {
				if (player.onGround() && !player.isInWater() && !player.isPassenger()) {
					mc.options.keyJump.setDown(true);
					drivingKeys = true;
				} else if (player.getDeltaMovement().y < -0.08 && !player.isInWater()
						&& !player.onClimbable() && !player.isPassenger()) {
					mc.options.keyJump.setDown(false);
					attack(mc, player, target);
					cobwebStage = 2;
					cobwebDelay = 2;
				} else if (critWaitTicks++ > 8) {
					// Do not hang forever if a critical cannot be produced.
					mc.options.keyJump.setDown(false);
					critWaitTicks = 0;
				}
			}
			return;
		}
		if (cobwebStage == 2) {
			if (cobwebDelay-- > 0) return;
			Player target = cobwebTarget;
			int webSlot = findHotbarItem(player, Items.COBWEB);
			if (target != null && target.isAlive() && webSlot >= 0) {
				BlockPos targetFeet = BlockPos.containing(target.getX(), target.getY(), target.getZ());
				if (mc.level.getBlockState(targetFeet).canBeReplaced()) {
					BlockPos support = targetFeet.below();
					if (!mc.level.getBlockState(support).isAir()) {
						player.getInventory().setSelectedSlot(webSlot);
						Vec3 hit = Vec3.atCenterOf(support).add(0.0, 0.5, 0.0);
						mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND,
								new BlockHitResult(hit, Direction.UP, support, false));
					}
				}
			}
			finishCobwebCombo(player, "Cobweb Combo complete — control returned");
		}
	}

	private static void finishCobwebCombo(LocalPlayer player, String message) {
		if (savedCombatSlot >= 0) player.getInventory().setSelectedSlot(savedCombatSlot);
		releaseKeys(Minecraft.getInstance());
		savedCombatSlot = -1;
		cobwebComboRequested = false;
		cobwebStage = 0;
		cobwebTarget = null;
		critWaitTicks = 0;
		player.displayClientMessage(Component.literal(message), true);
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
		if (survivalActionCooldown > 0) survivalActionCooldown--;
		if (retreatTicks > 0) retreatTicks--;

		// Emergency totem policy: only swap below 3 hearts, and only when neither
		// Resistance nor absorption is currently protecting the player.
		if (player.getHealth() < 6.0F && !player.hasEffect(MobEffects.RESISTANCE)
				&& player.getAbsorptionAmount() <= 0.0F) {
				swapTotemToOffhand(player);
		}

		// Start eating a golden apple at roughly five hearts when one is available.
		if (player.getHealth() <= 10.0F && !player.isUsingItem() && survivalActionCooldown == 0) {
			int gapSlot = findHotbarItem(player, Items.GOLDEN_APPLE);
			if (gapSlot >= 0) {
				player.getInventory().setSelectedSlot(gapSlot);
				mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
				survivalActionCooldown = 12;
				return;
			}
		}

		// If critically low, disengage with an ender pearl instead of continuing
		// to trade hits. Aim away from the target and hand control back afterward.
		if (player.getHealth() <= 8.0F && survivalActionCooldown == 0 && retreatTicks == 0) {
			Player danger = lockedTarget != null && isLockable(player, lockedTarget)
					? lockedTarget : findNearestPlayer(mc.level, player);
			int pearlSlot = findHotbarItem(player, Items.ENDER_PEARL);
			if (danger != null && pearlSlot >= 0) {
				Vec3 away = player.position().subtract(danger.position());
				float yaw = (float) Math.toDegrees(Math.atan2(away.z, away.x)) - 90.0F;
				player.setYRot(yaw);
				player.setXRot(-18.0F);
				player.getInventory().setSelectedSlot(pearlSlot);
				mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
				survivalActionCooldown = 40;
				retreatTicks = 50;
				return;
			}
		}

		if (!player.getMainHandItem().is(ItemTags.SWORDS)) {
			int slot = findBestSwordSlot(player);
			if (slot < 0) { warn(player, "Auto Fight needs a sword in your hotbar"); releaseKeys(mc); return; }
			player.getInventory().setSelectedSlot(slot);
		}

		if (lockedTarget == null || !isLockable(player, lockedTarget)) lockedTarget = findNearestPlayer(mc.level, player);
		if (lockedTarget == null) { releaseKeys(mc); return; }
		Player target = lockedTarget;
		faceTargetSmooth(player, target, 0.22F);

		double distance = distanceToBox(player.getEyePosition(), target.getBoundingBox());
		boolean forward = distance > closeEnough;
		boolean strafeLeft = false, strafeRight = false;
		if (distance <= 4.5) {
			boolean leftPhase = (tickCounter / 18) % 2 == 0;
			strafeLeft = leftPhase;
			strafeRight = !leftPhase;
		}
		mc.options.keyUp.setDown(forward && retreatTicks == 0);
		mc.options.keySprint.setDown(distance > 3.5 && retreatTicks == 0);
		mc.options.keyLeft.setDown(strafeLeft && retreatTicks == 0);
		mc.options.keyRight.setDown(strafeRight && retreatTicks == 0);
		drivingKeys = true;

		boolean canAttack = distance <= REACH && !player.isUsingItem()
				&& player.getAttackStrengthScale(0.0F) >= 1.0F
				&& player.hasLineOfSight(target) && isLookingAtTarget(player, target);
		if (canAttack) {
			// Jump once, then attack only on the descending part of the jump for
			// genuine vanilla critical-hit conditions. No repeated jump-spam.
			if (player.onGround() && !player.isInWater() && !player.isPassenger()) {
				mc.options.keyJump.setDown(true);
				critWaitTicks = 1;
			} else if (player.getDeltaMovement().y < -0.08 && !player.isInWater()
					&& !player.onClimbable() && !player.isPassenger()) {
				mc.options.keyJump.setDown(false);
				performFightAttack(mc, player, target);
				critWaitTicks = 0;
			} else if (critWaitTicks > 8) {
				mc.options.keyJump.setDown(false);
				critWaitTicks = 0;
			}
		} else {
			mc.options.keyJump.setDown(false);
			critWaitTicks = 0;
		}
	}

	private static void faceTargetSmooth(LocalPlayer player, Player target, float factor) {
		Vec3 eye = player.getEyePosition();
		AABB box = target.getBoundingBox();
		double dx = (box.minX + box.maxX) / 2.0 - eye.x;
		double dy = box.minY + (box.maxY - box.minY) * 0.7 - eye.y;
		double dz = (box.minZ + box.maxZ) / 2.0 - eye.z;
		double flat = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, flat));
		player.setYRot(Mth.rotLerp(factor, player.getYRot(), yaw));
		player.setXRot(Mth.lerp(factor, player.getXRot(), pitch));
	}

	private static void swapTotemToOffhand(LocalPlayer player) {
		Inventory inventory = player.getInventory();
		if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
		for (int slot = 0; slot < 9; slot++) {
			if (inventory.getItem(slot).is(Items.TOTEM_OF_UNDYING)) {
				ItemStack held = inventory.getItem(slot);
				ItemStack offhand = player.getOffhandItem().copy();
				inventory.setItem(slot, offhand);
				inventory.setItem(40, held);
				return;
			}
		}
	}

	private static void performFightAttack(Minecraft mc, LocalPlayer player, Player target) {
		attack(mc, player, target);
	}

	private static int findAxeSlot(LocalPlayer player) {
		for (int slot = 0; slot < 9; slot++) {
			if (player.getInventory().getItem(slot).is(ItemTags.AXES)) return slot;
		}
		return -1;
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
		return distanceToBox(self.getEyePosition(), other.getBoundingBox()) <= lockRange;
	}

	// ------------------------------------------------------------------ helpers

	private static void attack(Minecraft mc, LocalPlayer player, Entity target) {
		// Independent shield breaker: it is evaluated on every normal attack path,
		// including Auto Attack, without requiring Auto Fight to be enabled.
		if (target instanceof Player opponent && opponent.isBlocking() && shieldBreaker) {
			if (shieldCountTarget != opponent) {
				shieldCountTarget = opponent;
				swordHitsOnShield = 0;
			}
			if (player.getMainHandItem().is(ItemTags.SWORDS)) {
				if (swordHitsOnShield >= shieldSwordHits) {
					int axeSlot = findAxeSlot(player);
					if (axeSlot >= 0) {
						int previousSlot = player.getInventory().getSelectedSlot();
						player.getInventory().setSelectedSlot(axeSlot);
						mc.gameMode.attack(player, target);
						player.swing(InteractionHand.MAIN_HAND);
						player.getInventory().setSelectedSlot(previousSlot);
						swordHitsOnShield = 0;
						return;
					}
				} else {
					swordHitsOnShield++;
				}
			}
		} else if (target != shieldCountTarget || !(target instanceof Player p && p.isBlocking())) {
			shieldCountTarget = null;
			swordHitsOnShield = 0;
		}
		mc.gameMode.attack(player, target);
		player.swing(InteractionHand.MAIN_HAND);
	}

	private static void releaseKeys(Minecraft mc) {
		if (drivingKeys) {
			mc.options.keyUp.setDown(false);
			mc.options.keySprint.setDown(false);
			mc.options.keyLeft.setDown(false);
			mc.options.keyRight.setDown(false);
			mc.options.keyJump.setDown(false);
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
