package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turning the camera or scrolling the hotbar counts as the player's first input. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	/**
	 * Grabbing the mouse (when a world finishes loading, or the window gets focus back) moves the
	 * cursor to the middle of the window, which can arrive as a mouse movement. Movement this soon
	 * after a grab isn't the player's.
	 */
	@Unique
	private static final long GRAB_SETTLE_NANOS = 250_000_000L;

	@Shadow
	private double accumulatedDX;
	@Shadow
	private double accumulatedDY;
	@Shadow
	private boolean mouseGrabbed;
	@Shadow
	@Final
	private Minecraft minecraft;

	@Unique
	private long blockspeedrun$grabbedAt;

	@Inject(method = "grabMouse", at = @At("HEAD"))
	private void blockspeedrun$beforeGrab(CallbackInfo ci) {
		if (!mouseGrabbed) blockspeedrun$grabbedAt = System.nanoTime();
	}

	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void blockspeedrun$onTurn(CallbackInfo ci) {
		// Runs every frame here, and throws the movement away unless the mouse is grabbed.
		if (!mouseGrabbed || !minecraft.isWindowActive()) return;
		if (accumulatedDX == 0.0 && accumulatedDY == 0.0) return;
		if (System.nanoTime() - blockspeedrun$grabbedAt < GRAB_SETTLE_NANOS) return;
		BlockSpeedRunClient.onPlayerInput("mouse turn");
	}

	@Inject(method = "onScroll", at = @At("HEAD"))
	private void blockspeedrun$onScroll(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if ((xoffset != 0.0 || yoffset != 0.0) && minecraft.getOverlay() == null) BlockSpeedRunClient.onPlayerInput("scroll");
	}
}
