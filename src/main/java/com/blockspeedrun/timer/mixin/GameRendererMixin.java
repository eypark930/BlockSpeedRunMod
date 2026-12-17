package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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
	private void blockspeedrun$onFrame(float tickDelta, long nanoTime, boolean renderLevel, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (!renderLevel || mc.level == null) return;
		if (mc.screen instanceof ReceivingLevelScreen) return;
		if (blockspeedrun$covered(mc.getOverlay())) return;
		BlockSpeedRunClient.onWorldFrame();
	}

	/**
	 * 1.16 reloads its resources on every world change, so the Mojang screen can still cover the
	 * world after the loading screen. It turns see-through one second into its fade-out.
	 */
	@Unique
	private static boolean blockspeedrun$covered(Overlay overlay) {
		if (!(overlay instanceof LoadingOverlay)) return false;
		long fadeOutStart = ((LoadingOverlay) overlay).fadeOutStart;
		return fadeOutStart == -1L || Util.getMillis() - fadeOutStart <= 1000L;
	}
}
