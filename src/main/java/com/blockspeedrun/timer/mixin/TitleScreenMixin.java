package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.screen.TargetPickerScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The BlockSpeedRun button, right of "Singleplayer". */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void blockspeedrun$addButton(CallbackInfo ci) {
		addButton(new Button(width / 2 + 104, height / 4 + 48, 98, 20,
				new TranslatableComponent("blockspeedrun.button.menu"),
				b -> minecraft.setScreen(new TargetPickerScreen(this))));
	}
}
