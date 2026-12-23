package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.block.BlockState;
import net.minecraft.block.material.Material;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the spawn of a new set seed world to where the player asked. */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	@Inject(method = "init", at = @At("RETURN"))
	private void blockspeedrun$moveSpawn(LevelInfo info, CallbackInfo ci) {
		ServerWorld world = (ServerWorld) (Object) this;
		if (!world.dimension.containsWorldSpawn()) return;
		CustomSpawn spawn = ((CustomSpawn.Server) world.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		LevelProperties properties = world.getLevelProperties();
		int x = spawn.x(properties.getSpawnX());
		int z = spawn.z(properties.getSpawnZ());
		for (int y = world.getMaxBuildHeight() - 1; y >= 0; y--) {
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = world.getBlockState(pos);
			Material material = state.getBlock().getMaterial();
			if (!material.blocksMovement() && !material.isFluid()) continue;
			properties.setSpawnPos(pos.up());
			// Not every block is a full block high, and falling onto it would start the timer.
			Box box = state.getBlock().getCollisionBox(world, pos, state);
			spawn.setSpot(x + 0.5, box == null ? y + 1 : box.maxY, z + 0.5);
			return;
		}
		BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the world keeps its own spawn", x, z);
	}
}
