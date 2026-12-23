package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 * Also keeps what the spawn boxes on the World tab hold.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin implements CustomSpawn.Screen {
	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = new CustomSpawn.Fields();

	@Override
	public CustomSpawn.Fields blockspeedrun$spawnFields() {
		return blockspeedrun$spawnFields;
	}

	@Shadow
	public abstract WorldCreationUiState getUiState();

	@Inject(method = "createNewWorld", at = @At("HEAD"))
	private void blockspeedrun$onCreate(CallbackInfoReturnable<Boolean> cir) {
		String seed = getUiState().getSeed();
		BlockSpeedRunClient.onSeedChosen(seed);
		CustomSpawn.choose(BlockSpeedRunClient.isSetSeed(seed), BlockSpeedRunClient.isAtumRunning() ? CustomSpawn.Fields.forAtum() : blockspeedrun$spawnFields);
	}
}
