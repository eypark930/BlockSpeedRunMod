package com.blockspeedrun.timer.mixin;

import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.BitSet;

/** Lets the timer move below the toasts in the top-right corner instead of being hidden by them. */
@Mixin(ToastComponent.class)
public interface ToastComponentAccessor {
	@Accessor("occupiedSlots")
	BitSet blockspeedrun$occupiedSlots();
}
