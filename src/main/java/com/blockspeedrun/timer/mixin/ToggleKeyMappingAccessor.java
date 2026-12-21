package com.blockspeedrun.timer.mixin;

import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.BooleanSupplier;

/** Tells whether a sprint or sneak key is set to Toggle rather than Hold in the game's options. */
@Mixin(ToggleKeyMapping.class)
public interface ToggleKeyMappingAccessor {
	@Accessor("needsToggle")
	BooleanSupplier blockspeedrun$needsToggle();
}
