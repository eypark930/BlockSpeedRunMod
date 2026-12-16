package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.TimerHud;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the timer over the rest of the HUD. */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawTimer(PoseStack pose, float tickDelta, CallbackInfo ci) {
		TimerHud.render(pose);
	}
}
