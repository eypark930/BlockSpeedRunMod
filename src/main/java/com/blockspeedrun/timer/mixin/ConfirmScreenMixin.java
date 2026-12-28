package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.api.BlockSpeedRunApi;
import net.minecraft.client.gui.screen.ConfirmScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Shows a shorter submit link when the game asks whether to open it. This version writes the link on one line, so the
 * whole one runs off both sides of the screen. Opening and copying it still use the whole link.
 */
@Mixin(ConfirmScreen.class)
public abstract class ConfirmScreenMixin {
	@ModifyArg(method = "render", index = 1, at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/gui/screen/ConfirmScreen;drawCenteredString(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V"))
	private String blockspeedrun$shortenLink(String text) {
		return BlockSpeedRunApi.shortUrl(text);
	}
}
