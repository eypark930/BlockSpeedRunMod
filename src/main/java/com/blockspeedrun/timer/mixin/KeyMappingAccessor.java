package com.blockspeedrun.timer.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The order of the groups on the Key Binds screen, which crashes for a key whose group isn't in it. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
	@Accessor("CATEGORY_SORT_ORDER")
	static Map<String, Integer> blockspeedrun$categoryOrder() {
		throw new AssertionError();
	}
}
