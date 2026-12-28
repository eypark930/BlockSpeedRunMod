package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.screen.TargetPickerScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The BlockSpeedRun button, right of "Singleplayer". */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	/** Far from the ids the game and other mods use. */
	@Unique
	private static final int BLOCKSPEEDRUN_BUTTON = 26107;

	@SuppressWarnings("unchecked") // This version has a plain List here.
	@Inject(method = "init", at = @At("TAIL"))
	private void blockspeedrun$addButton(CallbackInfo ci) {
		buttons.add(new ButtonWidget(BLOCKSPEEDRUN_BUTTON, width / 2 + 104, height / 4 + 48, 98, 20,
				I18n.translate("blockspeedrun.button.menu")));
	}

	@Inject(method = "buttonClicked", at = @At("HEAD"))
	private void blockspeedrun$onClick(ButtonWidget button, CallbackInfo ci) {
		if (button.id == BLOCKSPEEDRUN_BUTTON) client.setScreen(new TargetPickerScreen(this));
	}
}
