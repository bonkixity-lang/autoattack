package dev.autoattack.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The menu that opens when you press J. */
public class AutoCombatScreen extends Screen {
	private Button attackButton;
	private Button fightButton;

	public AutoCombatScreen() {
		super(Component.literal("Auto Combat"));
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int top = this.height / 2 - 34;

		this.attackButton = this.addRenderableWidget(Button.builder(attackLabel(), button -> {
			AutoAttackClient.setAutoAttack(!AutoAttackClient.isAutoAttack());
			button.setMessage(attackLabel());
		}).pos(centerX - 100, top).size(200, 20).build());

		this.fightButton = this.addRenderableWidget(Button.builder(fightLabel(), button -> {
			AutoAttackClient.setAutoFight(!AutoAttackClient.isAutoFight());
			button.setMessage(fightLabel());
		}).pos(centerX - 100, top + 44).size(200, 20).build());

		this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> this.onClose())
				.pos(centerX - 100, top + 88).size(200, 20).build());
	}

	private static Component attackLabel() {
		return Component.literal("Auto Attack: " + (AutoAttackClient.isAutoAttack() ? "ON" : "OFF"));
	}

	private static Component fightLabel() {
		return Component.literal("Auto Fight (sword): " + (AutoAttackClient.isAutoFight() ? "ON" : "OFF"));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.renderBackground(graphics, mouseX, mouseY, delta);
		super.render(graphics, mouseX, mouseY, delta);

		int centerX = this.width / 2;
		int top = this.height / 2 - 34;
		graphics.drawCenteredString(this.font, "Auto Combat", centerX, top - 28, 0xFFFFFFFF);
		graphics.drawCenteredString(this.font, "Hits hostile mobs and players within 3 blocks", centerX, top + 23, 0xFFAAAAAA);
		graphics.drawCenteredString(this.font, "Locks onto the nearest player and fights with a sword", centerX, top + 67, 0xFFAAAAAA);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
