package dev.autoattack.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The menu that opens when you press J. */
public class AutoCombatScreen extends Screen {
	private Button attackButton;
	private Button fightButton;
	private Button cobwebButton;

	public AutoCombatScreen() {
		super(Component.literal("Auto Combat"));
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int top = this.height / 2 - 56;

		this.attackButton = this.addRenderableWidget(Button.builder(attackLabel(), button -> {
			AutoAttackClient.setAutoAttack(!AutoAttackClient.isAutoAttack());
			button.setMessage(attackLabel());
		}).pos(centerX - 100, top).size(200, 20).build());

		this.fightButton = this.addRenderableWidget(Button.builder(fightLabel(), button -> {
			AutoAttackClient.setAutoFight(!AutoAttackClient.isAutoFight());
			button.setMessage(fightLabel());
		}).pos(centerX - 100, top + 34).size(200, 20).build());

		this.cobwebButton = this.addRenderableWidget(Button.builder(cobwebLabel(), button -> {
			AutoAttackClient.setCobwebCombo(!AutoAttackClient.isCobwebCombo());
			button.setMessage(cobwebLabel());
		}).pos(centerX - 100, top + 68).size(200, 20).build());

		this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> this.onClose())
				.pos(centerX - 100, top + 102).size(200, 20).build());
	}

	private static Component attackLabel() {
		return Component.literal("Auto Attack: " + (AutoAttackClient.isAutoAttack() ? "ON" : "OFF"));
	}

	private static Component fightLabel() {
		return Component.literal("Auto Fight (sword): " + (AutoAttackClient.isAutoFight() ? "ON" : "OFF"));
	}

	private static Component cobwebLabel() {
		return Component.literal("Cobweb Combo: " + (AutoAttackClient.isCobwebCombo() ? "ON" : "OFF"));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		this.renderBackground(graphics, mouseX, mouseY, delta);
		super.render(graphics, mouseX, mouseY, delta);

		int centerX = this.width / 2;
		int top = this.height / 2 - 56;
		graphics.drawCenteredString(this.font, "Auto Combat", centerX, top - 28, 0xFFFFFFFF);
		graphics.drawCenteredString(this.font, "Auto Attack: only hits what you are looking at", centerX, top + 23, 0xFFAAAAAA);
		graphics.drawCenteredString(this.font, "Auto Fight: nearest-player sword combat", centerX, top + 57, 0xFFAAAAAA);
		graphics.drawCenteredString(this.font, "Cobweb Combo key: " + AutoAttackClient.getCobwebKeyName(), centerX, top + 91, 0xFFAAAAAA);
		graphics.drawCenteredString(this.font, "Rebind it in Options > Controls > Auto Combat", centerX, top + 113, 0xFFAAAAAA);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
