package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.TimerHud;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the timer over the rest of the HUD. */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawTimer(float tickDelta, boolean inScreen, int mouseX, int mouseY, CallbackInfo ci) {
		TimerHud.render();
	}
}
