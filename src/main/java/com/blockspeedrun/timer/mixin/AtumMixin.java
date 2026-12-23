package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Saves the spawn boxes along with Atum's seed, when "Done" is pressed on its options screen. */
@Pseudo
@Mixin(targets = "me.voidxwalker.autoreset.Atum", remap = false)
public abstract class AtumMixin {
	@Inject(method = "saveProperties", at = @At("HEAD"), require = 0)
	private static void blockspeedrun$onSave(CallbackInfo ci) {
		// Atum also saves when it creates a world, but not from its options screen.
		Object screen = MinecraftClient.getInstance().currentScreen;
		if (screen instanceof CustomSpawn.AtumScreen) ((CustomSpawn.AtumScreen) screen).blockspeedrun$saveSpawn();
	}
}
