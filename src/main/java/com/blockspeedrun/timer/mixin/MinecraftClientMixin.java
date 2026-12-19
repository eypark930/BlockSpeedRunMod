package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.level.LevelInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void blockspeedrun$onTick(CallbackInfo ci) {
		BlockSpeedRunClient.tick((MinecraftClient) (Object) this);
	}

	/** Marks the moment a new singleplayer world is created, so only new worlds start the timer. */
	@Inject(method = "startIntegratedServer", at = @At("HEAD"))
	private void blockspeedrun$onStartWorld(String folder, String name, LevelInfo info, CallbackInfo ci) {
		// Opening a world that already exists comes without level info.
		if (info != null) BlockSpeedRunClient.onWorldCreated();
	}

	/** Every way out of a world ends up here: quitting, being disconnected, joining another one. */
	@Inject(method = "connect(Lnet/minecraft/client/world/ClientWorld;Ljava/lang/String;)V", at = @At("HEAD"))
	private void blockspeedrun$onLeaveWorld(ClientWorld world, String message, CallbackInfo ci) {
		if (world == null) BlockSpeedRunClient.onLeave();
	}
}
