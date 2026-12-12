package com.blockspeedrun.timer;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.item.Items;

/**
 * Minecraft 26.x binds item components (names, models...) only when a world's data loads, so on
 * the title screen an ItemStack can't even be created. To draw the item picker there, this binds
 * the vanilla defaults; joining a world binds the real ones over them.
 */
public final class ItemComponents {
	private static boolean failed;

	private ItemComponents() {
	}

	/** True once item stacks can be created; binds vanilla defaults first if needed. */
	public static boolean ensureBound() {
		if (isBound()) return true;
		if (failed) return false;
		try {
			long start = System.nanoTime();
			HolderLookup.Provider lookup = VanillaRegistries.createWorldLookup();
			for (DataComponentInitializers.PendingComponents<?> pending : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup)) {
				if (pending.key().equals(Registries.ITEM)) pending.apply();
			}
			BlockSpeedRunClient.LOGGER.info("Bound default item components for the title screen in {} ms",
					(System.nanoTime() - start) / 1_000_000);
		} catch (RuntimeException e) {
			failed = true;
			BlockSpeedRunClient.LOGGER.warn("Could not bind default item components; item icons need a world", e);
		}
		return isBound();
	}

	public static boolean isBound() {
		return Items.STONE.builtInRegistryHolder().areComponentsBound();
	}
}
