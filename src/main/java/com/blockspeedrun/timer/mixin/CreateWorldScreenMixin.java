package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import com.blockspeedrun.timer.Draw;
import com.blockspeedrun.timer.Game;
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

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 * Also adds the boxes for a set seed world's spawn to More World Options.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
	@Unique
	private static final int CREATE_BUTTON = 0;
	/** The boxes sit left and right of the "Done" button. */
	@Unique
	private static final int SPAWN_Y = 187;
	@Unique
	private static final int SPAWN_WIDTH = 74;

	@Shadow
	private TextFieldWidget seedField;
	@Shadow
	private boolean moreOptionsOpen;

	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = new CustomSpawn.Fields();
	@Unique
	private TextFieldWidget blockspeedrun$spawnX;
	@Unique
	private TextFieldWidget blockspeedrun$spawnZ;

	@Inject(method = "init", at = @At("TAIL"))
	private void blockspeedrun$addSpawnBoxes(CallbackInfo ci) {
		blockspeedrun$spawnX = Game.textField(textRenderer, width / 2 - 154, SPAWN_Y, SPAWN_WIDTH, 20);
		blockspeedrun$spawnX.setText(blockspeedrun$spawnFields.x);
		blockspeedrun$spawnZ = Game.textField(textRenderer, width / 2 + 80, SPAWN_Y, SPAWN_WIDTH, 20);
		blockspeedrun$spawnZ.setText(blockspeedrun$spawnFields.z);
		blockspeedrun$updateSpawnBoxes();
	}

	/** There is nothing to type in until the seed box is filled in. */
	@Unique
	private void blockspeedrun$updateSpawnBoxes() {
		boolean setSeed = BlockSpeedRunClient.isSetSeed(seedField.getText());
		for (TextFieldWidget box : new TextFieldWidget[] {blockspeedrun$spawnX, blockspeedrun$spawnZ}) {
			box.setEditable(setSeed);
			if (!setSeed) box.setFocused(false);
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void blockspeedrun$onTick(CallbackInfo ci) {
		blockspeedrun$updateSpawnBoxes();
		blockspeedrun$spawnX.tick();
		blockspeedrun$spawnZ.tick();
	}

	@Inject(method = "keyPressed", at = @At("HEAD"))
	private void blockspeedrun$onKey(char character, int code, CallbackInfo ci) {
		if (!moreOptionsOpen) return;
		blockspeedrun$spawnFields.x = blockspeedrun$type(blockspeedrun$spawnX, blockspeedrun$spawnFields.x, character, code);
		blockspeedrun$spawnFields.z = blockspeedrun$type(blockspeedrun$spawnZ, blockspeedrun$spawnFields.z, character, code);
	}

	/** Passes a key to the box if it has the focus, and undoes it if that leaves something that isn't a coordinate. */
	@Unique
	private static String blockspeedrun$type(TextFieldWidget box, String before, char character, int code) {
		if (!box.isFocused()) return before;
		int cursor = box.getCursor();
		box.keyPressed(character, code);
		if (CustomSpawn.isAllowed(box.getText())) return box.getText();
		box.setText(before);
		box.setCursor(cursor);
		return before;
	}

	@Inject(method = "mouseClicked", at = @At("TAIL"))
	private void blockspeedrun$onClick(int mouseX, int mouseY, int button, CallbackInfo ci) {
		if (!moreOptionsOpen) return;
		Game.clickTextField(blockspeedrun$spawnX, mouseX, mouseY, button);
		Game.clickTextField(blockspeedrun$spawnZ, mouseX, mouseY, button);
		blockspeedrun$updateSpawnBoxes();
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawSpawnBoxes(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		if (!moreOptionsOpen) return;
		boolean hovered = blockspeedrun$drawSpawnBox(blockspeedrun$spawnX, width / 2 - 154, "blockspeedrun.spawn.x", mouseX, mouseY);
		hovered |= blockspeedrun$drawSpawnBox(blockspeedrun$spawnZ, width / 2 + 80, "blockspeedrun.spawn.z", mouseX, mouseY);
		if (hovered) {
			renderTooltip(textRenderer.wrapLines(I18n.translate("blockspeedrun.spawn.tooltip"), 200), mouseX, mouseY);
			Game.endTooltip();
		}
	}

	/** Draws the box, with its name in it while it's empty. Returns whether the mouse is over it. */
	@Unique
	private boolean blockspeedrun$drawSpawnBox(TextFieldWidget box, int x, String name, int mouseX, int mouseY) {
		box.render();
		if (box.getText().isEmpty() && !box.isFocused()) Draw.text(textRenderer, I18n.translate(name), x + 4, SPAWN_Y + 6, 0xFF707070, true);
		return mouseX >= x && mouseX < x + SPAWN_WIDTH && mouseY >= SPAWN_Y && mouseY < SPAWN_Y + 20;
	}

	@Inject(method = "buttonClicked", at = @At("HEAD"))
	private void blockspeedrun$onCreate(ButtonWidget button, CallbackInfo ci) {
		if (!button.active || button.id != CREATE_BUTTON) return;
		String seed = seedField.getText();
		BlockSpeedRunClient.onSeedChosen(seed);
		CustomSpawn.choose(BlockSpeedRunClient.isSetSeed(seed), blockspeedrun$spawnFields);
	}
}
