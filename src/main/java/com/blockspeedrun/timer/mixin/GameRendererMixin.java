package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notices each frame that shows the world. The world is already drawn behind the loading screen,
 * so those frames don't count. Runs before the HUD is drawn, so the timer is already running in
 * the first frame the player sees.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "extract", at = @At("HEAD"))
	private void blockspeedrun$onFrame(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (!renderLevel || mc.level == null || !mc.isGameLoadFinished()) return;
		if (mc.gui.screen() instanceof LevelLoadingScreen) return;
		BlockSpeedRunClient.onWorldFrame();
	}
}
