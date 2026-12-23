package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the spawn of a new set seed world to where the player asked. */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	/** Set while the world is still being constructed, so it has no initial value: that would reset it. */
	@Unique
	private boolean blockspeedrun$isNew;

	@Inject(method = "init", at = @At("RETURN"))
	private void blockspeedrun$onSpawnPicked(CallbackInfo ci) {
		blockspeedrun$isNew = true;
	}

	/** This version picks the world spawn before the world knows its server, so this waits until it does. */
	@Inject(method = "<init>", at = @At("RETURN"))
	private void blockspeedrun$moveSpawn(CallbackInfo ci) {
		ServerWorld world = (ServerWorld) (Object) this;
		if (!blockspeedrun$isNew || !world.dimension.containsWorldSpawn()) return;
		CustomSpawn spawn = ((CustomSpawn.Server) world.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		LevelProperties properties = world.getLevelProperties();
		int x = spawn.x(properties.getSpawnX());
		int z = spawn.z(properties.getSpawnZ());
		for (int y = world.getMaxBuildHeight() - 1; y >= 0; y--) {
			Block block = world.getBlock(x, y, z);
			Material material = block.getMaterial();
			if (!material.blocksMovement() && !material.isFluid()) continue;
			properties.setSpawnPos(x, y + 1, z);
			// Not every block is a full block high, and falling onto it would start the timer.
			Box box = block.getBoundingBox(world, x, y, z);
			spawn.setSpot(x + 0.5, box == null ? y + 1 : box.maxY, z + 0.5);
			return;
		}
		BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the world keeps its own spawn", x, z);
	}
}
