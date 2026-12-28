package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.storage.ServerLevelData;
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
		BlockPos pos = blockspeedrun$findGround(level, x, z);
		if (pos == null) spawn.refuseGround(data.getRespawnData().pos().getX(), data.getRespawnData().pos().getZ());
		else spawn.setSpot(x + 0.5, pos.getY(), z + 0.5);
	}

	/**
	 * Where the game itself would start a player in this column, or null if it never would. It only takes
	 * a full block with no water over it, and needs room for the player.
	 */
	@Unique
	private static BlockPos blockspeedrun$findGround(ServerLevel level, int x, int z) {
		BlockPos pos = PlayerSpawnFinderInvoker.blockspeedrun$getRespawnPos(level, x, z);
		return pos != null && level.noCollision(EntityTypes.PLAYER.getSpawnAABB(x + 0.5, pos.getY(), z + 0.5)) ? pos : null;
	}
}
