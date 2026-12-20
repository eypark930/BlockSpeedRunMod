package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void blockspeedrun$onTick(CallbackInfo ci) {
		BlockSpeedRunClient.tick((Minecraft) (Object) this);
	}

	/** Marks the moment a new singleplayer world is created, so only new worlds start the timer. */
	@Inject(method = "createLevel", at = @At("HEAD"))
	private void blockspeedrun$onCreateWorld(String folder, LevelSettings settings,
			RegistryAccess.RegistryHolder registries, WorldGenSettings worldGen, CallbackInfo ci) {
		BlockSpeedRunClient.onWorldCreated(folder);
	}

	/** Every way out of a world ends up here: quitting, being disconnected, joining another one. */
	@Inject(method = "clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"))
	private void blockspeedrun$onLeaveWorld(CallbackInfo ci) {
		BlockSpeedRunClient.onLeave();
	}
}
