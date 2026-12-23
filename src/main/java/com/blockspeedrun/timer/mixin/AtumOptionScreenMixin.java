package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import com.blockspeedrun.timer.Game;
import com.blockspeedrun.timer.screen.SpawnBoxes;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the spawn boxes to the Atum mod's options, between its seed box and its buttons. Atum doesn't
 * use the Create New World screen's own boxes. Its methods only have their names from a real game.
 */
@Pseudo
@Mixin(targets = "me.voidxwalker.autoreset.screen.AutoResetOptionScreen", remap = false)
public abstract class AtumOptionScreenMixin extends Screen implements CustomSpawn.AtumScreen {
	@Shadow
	private TextFieldWidget seedField;

	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = CustomSpawn.Fields.forAtum();
	@Unique
	private SpawnBoxes blockspeedrun$spawnBoxes;

	@Inject(method = "method_1044", at = @At("TAIL"), require = 0)
	private void blockspeedrun$onInit(CallbackInfo ci) {
		blockspeedrun$spawnBoxes = new SpawnBoxes(textRenderer, blockspeedrun$spawnFields, width / 2 - 100, width / 2 + 3, height - 130, 97);
		blockspeedrun$updateSpawnBoxes();
	}

	@Unique
	private void blockspeedrun$updateSpawnBoxes() {
		blockspeedrun$spawnBoxes.setEnabled(BlockSpeedRunClient.isSetSeed(seedField.getText()));
		// Atum's seed box always has the focus, as there was nothing else to type in.
		seedField.setFocused(!blockspeedrun$spawnBoxes.isFocused());
	}

	@Inject(method = "method_1033", at = @At("TAIL"), require = 0)
	private void blockspeedrun$onTick(CallbackInfo ci) {
		if (blockspeedrun$spawnBoxes == null) return;
		blockspeedrun$updateSpawnBoxes();
		blockspeedrun$spawnBoxes.tick();
	}

	@Inject(method = "method_1024", at = @At("TAIL"), require = 0)
	private void blockspeedrun$onKey(char character, int code, CallbackInfo ci) {
		if (blockspeedrun$spawnBoxes != null) blockspeedrun$spawnBoxes.keyPressed(character, code);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		super.mouseClicked(mouseX, mouseY, button);
		if (blockspeedrun$spawnBoxes == null) return;
		blockspeedrun$spawnBoxes.mouseClicked(mouseX, mouseY, button);
		blockspeedrun$updateSpawnBoxes();
	}

	@Inject(method = "method_1025", at = @At("TAIL"), require = 0)
	private void blockspeedrun$onRender(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		if (blockspeedrun$spawnBoxes == null || !blockspeedrun$spawnBoxes.render(mouseX, mouseY)) return;
		renderTooltip(textRenderer.wrapLines(I18n.translate("blockspeedrun.spawn.tooltip"), 200), mouseX, mouseY);
		Game.endTooltip();
	}

	@Override
	public void blockspeedrun$saveSpawn() {
		blockspeedrun$spawnFields.saveForAtum();
	}
}
