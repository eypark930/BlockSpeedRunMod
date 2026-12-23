package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.screen.SpawnRow;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the spawn boxes between the seed box and the switches below it. */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
public abstract class WorldTabMixin {
	@Inject(method = "<init>", at = @At(value = "INVOKE", unsafe = true,
			target = "Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid;builder(I)Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid$Builder;"))
	private void blockspeedrun$addSpawnBoxes(CreateWorldScreen screen, CallbackInfo ci, @Local(ordinal = 0) GridLayout.RowHelper rows) {
		rows.addChild(SpawnRow.create(screen), 2);
	}
}
