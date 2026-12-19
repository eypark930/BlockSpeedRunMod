package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.render.GameRenderer;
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
	@Inject(method = "render", at = @At("HEAD"))
	private void blockspeedrun$onFrame(float tickDelta, long nanoTime, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || client.skipGameRender) return;
		if (client.currentScreen instanceof DownloadingTerrainScreen) return;
		BlockSpeedRunClient.onWorldFrame();
	}
}
