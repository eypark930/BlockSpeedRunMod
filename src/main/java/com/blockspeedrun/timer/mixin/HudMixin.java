package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.TimerHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the timer over the rest of the HUD. */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void blockspeedrun$drawTimer(GuiGraphicsExtractor g, DeltaTracker deltaTracker, CallbackInfo ci) {
		TimerHud.extract(g);
	}
}
