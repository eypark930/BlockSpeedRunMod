package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turning the camera counts as the player's first input. */
@Mixin(MouseInput.class)
public abstract class MouseInputMixin {
	/**
	 * Locking the mouse (when a world finishes loading, or the window gets focus back) can arrive as
	 * a mouse movement. Movement this soon after that isn't the player's.
	 */
	@Unique
	private static final long LOCK_SETTLE_NANOS = 250_000_000L;

	@Shadow
	public int x;
	@Shadow
	public int y;

	@Unique
	private long blockspeedrun$lockedAt;

	@Inject(method = "lockMouse", at = @At("HEAD"))
	private void blockspeedrun$onLock(CallbackInfo ci) {
		blockspeedrun$lockedAt = System.nanoTime();
	}

	/** Runs every frame while the mouse turns the camera. */
	@Inject(method = "updateMouse", at = @At("TAIL"))
	private void blockspeedrun$onUpdate(CallbackInfo ci) {
		if (x == 0 && y == 0) return;
		if (System.nanoTime() - blockspeedrun$lockedAt < LOCK_SETTLE_NANOS) return;
		BlockSpeedRunClient.onPlayerInput("mouse turn");
	}
}
