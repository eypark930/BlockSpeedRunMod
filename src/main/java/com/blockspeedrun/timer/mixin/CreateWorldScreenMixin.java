package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import com.blockspeedrun.timer.Game;
import com.blockspeedrun.timer.screen.SpawnBoxes;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 * Also adds the boxes for a set seed world's spawn to More World Options.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
	@Unique
	private static final int CREATE_BUTTON = 0;

	@Shadow
	private TextFieldWidget seedField;
	@Shadow
	private boolean moreOptionsOpen;

	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = new CustomSpawn.Fields();
	@Unique
	private SpawnBoxes blockspeedrun$spawnBoxes;

	@Inject(method = "init", at = @At("TAIL"))
	private void blockspeedrun$addSpawnBoxes(CallbackInfo ci) {
		// The boxes sit left and right of the "Done" button.
		blockspeedrun$spawnBoxes = new SpawnBoxes(textRenderer, blockspeedrun$spawnFields, width / 2 - 154, width / 2 + 80, 187, 74);
		blockspeedrun$updateSpawnBoxes();
	}

	@Unique
	private void blockspeedrun$updateSpawnBoxes() {
		blockspeedrun$spawnBoxes.setEnabled(BlockSpeedRunClient.isSetSeed(seedField.getText()));
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void blockspeedrun$onTick(CallbackInfo ci) {
		blockspeedrun$updateSpawnBoxes();
		blockspeedrun$spawnBoxes.tick();
	}

	@Inject(method = "keyPressed", at = @At("HEAD"))
	private void blockspeedrun$onKey(char character, int code, CallbackInfo ci) {
		if (moreOptionsOpen) blockspeedrun$spawnBoxes.keyPressed(character, code);
	}

	@Inject(method = "mouseClicked", at = @At("TAIL"))
	private void blockspeedrun$onClick(int mouseX, int mouseY, int button, CallbackInfo ci) {
		if (!moreOptionsOpen) return;
		blockspeedrun$spawnBoxes.mouseClicked(mouseX, mouseY, button);
		blockspeedrun$updateSpawnBoxes();
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawSpawnBoxes(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		if (!moreOptionsOpen || !blockspeedrun$spawnBoxes.render(mouseX, mouseY)) return;
		@SuppressWarnings("unchecked") // This version has a plain List here.
		List<String> tooltip = textRenderer.wrapLines(I18n.translate("blockspeedrun.spawn.tooltip"), 200);
		Game.drawTooltip(textRenderer, tooltip, mouseX, mouseY, width, height);
	}

	@Inject(method = "buttonClicked", at = @At("HEAD"))
	private void blockspeedrun$onCreate(ButtonWidget button, CallbackInfo ci) {
		if (!button.active || button.id != CREATE_BUTTON) return;
		String seed = seedField.getText();
		BlockSpeedRunClient.onSeedChosen(seed);
		CustomSpawn.choose(BlockSpeedRunClient.isSetSeed(seed), blockspeedrun$spawnFields);
	}
}
