package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.entity.player.PlayerInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scrolling the hotbar counts as the player's first input. Only the mouse wheel calls this. */
@Mixin(PlayerInventory.class)
public abstract class PlayerInventoryMixin {
	@Inject(method = "scrollInHotbar", at = @At("HEAD"))
	private void blockspeedrun$onScroll(int amount, CallbackInfo ci) {
		BlockSpeedRunClient.onPlayerInput("scroll");
	}
}
