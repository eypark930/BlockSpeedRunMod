package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
	@Shadow
	public abstract WorldCreationUiState getUiState();

	@Inject(method = "createNewWorld", at = @At("HEAD"))
	private void blockspeedrun$onCreate(CallbackInfoReturnable<Boolean> cir) {
		BlockSpeedRunClient.onSeedChosen(getUiState().getSeed());
	}
}
