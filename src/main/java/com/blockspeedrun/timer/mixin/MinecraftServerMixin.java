package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Picks where the player starts in a new set seed world. The world spawn itself stays where it is. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin implements CustomSpawn.Server {
	@Unique
	private CustomSpawn blockspeedrun$customSpawn;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void blockspeedrun$takeCustomSpawn(CallbackInfo ci) {
		blockspeedrun$customSpawn = CustomSpawn.take();
	}

	@Override
	public CustomSpawn blockspeedrun$customSpawn() {
		return blockspeedrun$customSpawn;
	}

	@Override
	public void blockspeedrun$clearCustomSpawn() {
		blockspeedrun$customSpawn = null;
	}

	/** The game has just picked the world spawn, on the server's own thread. */
	@Inject(method = "setInitialSpawn", at = @At("RETURN"))
	private static void blockspeedrun$pickSpot(ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debug, LevelLoadListener listener, CallbackInfo ci) {
		CustomSpawn spawn = ((CustomSpawn.Server) level.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		int x = spawn.x(data.getRespawnData().pos().getX());
		int z = spawn.z(data.getRespawnData().pos().getZ());
		int radius = Math.max(0, Math.min(level.getGameRules().get(GameRules.RESPAWN_RADIUS), CustomSpawn.RADIUS));
		if (!spawn.isInRadius(data.getRespawnData().pos().getX(), data.getRespawnData().pos().getZ(), radius, radius)) return;
		level.getChunk(x >> 4, z >> 4); // the height is only known once the chunk is there
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		if (y <= level.getMinY()) {
			BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the player starts at the normal spawn", x, z);
			return;
		}
		BlockPos pos = new BlockPos(x, y, z);
		// Not every block is a full block high, and falling onto it would start the timer.
		VoxelShape ground = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
		spawn.setSpot(x + 0.5, ground.isEmpty() ? y : y - 1 + ground.max(Direction.Axis.Y), z + 0.5);
	}
}
