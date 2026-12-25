package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Picks where the player starts in a new set seed world. The world spawn itself stays where it is. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "setInitialSpawn", at = @At("RETURN"))
	private void blockspeedrun$pickSpot(LevelSettings settings, CallbackInfo ci) {
		ServerLevel level = (ServerLevel) (Object) this;
		LevelData data = level.getLevelData();
		CustomSpawn spawn = ((CustomSpawn.Server) level.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		int x = spawn.x(data.getXSpawn());
		int z = spawn.z(data.getZSpawn());
		int radius = Math.max(0, Math.min(level.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS), CustomSpawn.RADIUS));
		if (!spawn.isInRadius(data.getXSpawn(), data.getZSpawn(), radius, radius)) return;
		level.getChunk(x >> 4, z >> 4); // the height is only known once the chunk is there
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		if (y <= 0) {
			BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the player starts at the normal spawn", x, z);
			return;
		}
		BlockPos pos = new BlockPos(x, y, z);
		// Not every block is a full block high, and falling onto it would start the timer.
		VoxelShape ground = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
		spawn.setSpot(x + 0.5, ground.isEmpty() ? y : y - 1 + ground.max(Direction.Axis.Y), z + 0.5);
	}
}
