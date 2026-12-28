package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.GameRules;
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
	private static void blockspeedrun$pickSpot(ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debug, boolean overworldLike, CallbackInfo ci) {
		CustomSpawn spawn = ((CustomSpawn.Server) level.getServer()).blockspeedrun$customSpawn();
		if (spawn == null) return;
		int x = spawn.x(data.getXSpawn());
		int z = spawn.z(data.getZSpawn());
		int radius = Math.max(0, Math.min(level.getGameRules().getInt(GameRules.RULE_SPAWN_RADIUS), CustomSpawn.RADIUS));
		if (!spawn.isInRadius(data.getXSpawn(), data.getZSpawn(), radius, radius)) return;
		BlockPos pos = blockspeedrun$findGround(level, x, z);
		if (pos == null) spawn.refuseGround(data.getXSpawn(), data.getZSpawn());
		else spawn.setSpot(x + 0.5, pos.getY(), z + 0.5);
	}

	/**
	 * Where the game itself would start a player in this column, or null if it never would. It only takes
	 * the biome's own top block, like grass or sand, with no water over it, and needs room for the player.
	 */
	@Unique
	private static BlockPos blockspeedrun$findGround(ServerLevel level, int x, int z) {
		BlockPos pos = PlayerRespawnLogicInvoker.blockspeedrun$getRespawnPos(level, x, z, false);
		return pos != null && level.noCollision(EntityType.PLAYER.getAABB(x + 0.5, pos.getY(), z + 0.5)) ? pos : null;
	}
}
