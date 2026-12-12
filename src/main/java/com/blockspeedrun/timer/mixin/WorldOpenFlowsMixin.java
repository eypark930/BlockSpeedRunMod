package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the moment a new singleplayer world is created, so only new worlds start the timer. */
@Mixin(WorldOpenFlows.class)
public class WorldOpenFlowsMixin {
	@Inject(method = {"createFreshLevel", "createLevelFromExistingSettings"}, at = @At("HEAD"))
	private void blockspeedrun$onCreateWorld(CallbackInfo ci) {
		BlockSpeedRunClient.onWorldCreated();
	}
}
