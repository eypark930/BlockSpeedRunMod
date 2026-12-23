package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 * Also keeps what the spawn boxes on the World tab hold.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen implements CustomSpawn.Screen {
	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = CustomSpawn.Fields.forScreen(this);

	private CreateWorldScreenMixin(Component title) {
		super(title);
	}

	/** Atum saves its settings however its screen is closed, so the boxes are saved with them. */
	@Override
	public void removed() {
		super.removed();
		if (CustomSpawn.Fields.isAtum(this)) blockspeedrun$spawnFields.saveForAtum();
	}

	@Override
	public CustomSpawn.Fields blockspeedrun$spawnFields() {
		return blockspeedrun$spawnFields;
	}

	@Shadow
	public abstract WorldCreationUiState getUiState();

	@Inject(method = "createNewWorld", at = @At("HEAD"))
	private void blockspeedrun$onCreate(CallbackInfo ci) {
		String seed = getUiState().getSeed();
		BlockSpeedRunClient.onSeedChosen(seed);
		CustomSpawn.choose(BlockSpeedRunClient.isSetSeed(seed), blockspeedrun$spawnFields);
	}
}
