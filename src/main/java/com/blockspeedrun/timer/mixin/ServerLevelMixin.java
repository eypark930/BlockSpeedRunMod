package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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
		BlockPos pos = level.getDimension().getValidSpawnPosition(x, z, false);
		return pos != null && level.noCollision(EntityType.PLAYER.getAABB(x + 0.5, pos.getY(), z + 0.5)) ? pos : null;
	}
}
