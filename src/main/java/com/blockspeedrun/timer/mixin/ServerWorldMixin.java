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

/** Picks where the player starts in a new set seed world. The world spawn itself stays where it is. */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	@Inject(method = "init", at = @At("RETURN"))
	private void blockspeedrun$pickSpot(LevelInfo info, CallbackInfo ci) {
		ServerWorld world = (ServerWorld) (Object) this;
		if (!world.dimension.containsWorldSpawn()) return;
		CustomSpawn spawn = ((CustomSpawn.Server) world.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		LevelProperties properties = world.getLevelProperties();
		int x = spawn.x(properties.getSpawnX());
		int z = spawn.z(properties.getSpawnZ());
		int radius = Math.max(0, Math.min(world.getGameRules().getInt("spawnRadius"), CustomSpawn.RADIUS));
		if (!spawn.isInRadius(properties.getSpawnX(), properties.getSpawnZ(), radius, radius)) return;
		for (int y = world.getMaxBuildHeight() - 1; y >= 0; y--) {
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = world.getBlockState(pos);
			Material material = state.getMaterial();
			if (!material.blocksMovement() && !material.isFluid()) continue;
			// Not every block is a full block high, and falling onto it would start the timer.
			Box box = state.method_11726(world, pos);
			spawn.setSpot(x + 0.5, box == null ? y + 1 : y + box.maxY, z + 0.5);
			return;
		}
		BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the player starts at the normal spawn", x, z);
	}
}
