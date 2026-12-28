package com.blockspeedrun.timer.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerRespawnLogic;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own check of where a player can start at an X and Z. */
@Mixin(PlayerRespawnLogic.class)
public interface PlayerRespawnLogicInvoker {
	@Invoker("getOverworldRespawnPos")
	static BlockPos blockspeedrun$getRespawnPos(ServerLevel level, int x, int z, boolean validSpawnOnly) {
		throw new AssertionError();
	}
}
