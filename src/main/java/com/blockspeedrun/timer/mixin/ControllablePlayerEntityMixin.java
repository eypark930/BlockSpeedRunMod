package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.entity.player.ControllablePlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Catches the mod's own command. It works in every world, whatever the server allows, so the server doesn't get it. */
@Mixin(ControllablePlayerEntity.class)
public abstract class ControllablePlayerEntityMixin {
	@Inject(method = "method_1262", at = @At("HEAD"), cancellable = true)
	private void blockspeedrun$onCommand(String message, CallbackInfo ci) {
		if (message.startsWith("/") && BlockSpeedRunClient.onCommand(message.substring(1))) ci.cancel();
	}
}
