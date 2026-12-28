package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.ClientConnection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.text.TranslatableText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Starts the player exactly where they asked to spawn, in place of the random spot the game picks in the
 * spawn radius. The world spawn itself stays where it is. Runs before the player is told where they are, so it isn't a teleport.
 */
@Mixin(PlayerManager.class)
public abstract class PlayerManagerMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "method_12827", at = @At("HEAD"))
	private void blockspeedrun$placeAtCustomSpawn(ClientConnection connection, ServerPlayerEntity player, CallbackInfo ci) {
		CustomSpawn.Server holder = (CustomSpawn.Server) server;
		CustomSpawn spawn = holder.blockspeedrun$customSpawn();
		if (spawn == null) return;
		LevelProperties properties = player.world.getLevelProperties();
		int radius = Math.max(0, Math.min(player.world.getGameRules().getInt("spawnRadius"), CustomSpawn.RADIUS));
		if (!spawn.isInRadius(properties.getSpawnX(), properties.getSpawnZ(), radius, radius)) return;
		blockspeedrun$place(player, spawn.x(properties.getSpawnX()), spawn.z(properties.getSpawnZ()));
	}

	/**
	 * Puts the player where the game itself would at this X and Z: on the highest block that isn't leaves,
	 * which can be under water, or higher up if they don't fit there.
	 */
	@Unique
	private static void blockspeedrun$place(ServerPlayerEntity player, int x, int z) {
		World world = player.world;
		int y = world.getTopPosition(new BlockPos(x, 0, z)).getY();
		if (y <= 0) {
			BlockSpeedRunClient.LOGGER.warn("There's nothing to stand on at {}, {}, so the player starts at the normal spawn", x, z);
			return;
		}
		player.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0.0F, 0.0F);
		while (!world.doesBoxCollide(player, player.getBoundingBox()).isEmpty() && player.y < 255.0) player.updatePosition(player.x, player.y + 1.0, player.z);

		// Not every block is a full block high, and falling onto it would start the timer.
		Box box = player.getBoundingBox();
		Box below = new Box(box.minX, box.minY - 1.0, box.minZ, box.maxX, box.minY, box.maxZ);
		double ground = 0.0;
		for (Box other : world.doesBoxCollide(player, below)) ground = Math.max(ground, other.maxY);
		if (ground > 0.0) player.updatePosition(player.x, ground, player.z);
		BlockSpeedRunClient.LOGGER.info("Custom spawn for this set seed world: {}, {}, {}", player.x, player.y, player.z);
	}

	/** A choice outside the spawn radius is reported once the player can read it. */
	@Inject(method = "method_12827", at = @At("RETURN"))
	private void blockspeedrun$reportCustomSpawn(ClientConnection connection, ServerPlayerEntity player, CallbackInfo ci) {
		CustomSpawn.Server holder = (CustomSpawn.Server) server;
		CustomSpawn spawn = holder.blockspeedrun$customSpawn();
		if (spawn == null) return;
		holder.blockspeedrun$clearCustomSpawn();
		if (spawn.refused() != null) player.sendMessage(new TranslatableText("blockspeedrun.spawn.outside", spawn.refused()));
	}
}
