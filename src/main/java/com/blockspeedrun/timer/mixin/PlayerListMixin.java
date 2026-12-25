package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Starts the player exactly where they asked to spawn, in place of the random spot the game picks in the
 * spawn radius. Runs before the player is told where they are, so it isn't a teleport.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	@Shadow
	public abstract MinecraftServer getServer();

	@Inject(method = "placeNewPlayer", at = @At("HEAD"))
	private void blockspeedrun$placeAtCustomSpawn(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
		CustomSpawn.Server server = (CustomSpawn.Server) getServer();
		CustomSpawn spawn = server.blockspeedrun$customSpawn();
		if (spawn == null) return;
		double[] spot = spawn.spot();
		if (spot != null) player.snapTo(spot[0], spot[1], spot[2], 0.0F, 0.0F);
	}

	/** A choice outside the spawn radius is reported once the player can read it. */
	@Inject(method = "placeNewPlayer", at = @At("RETURN"))
	private void blockspeedrun$reportCustomSpawn(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
		CustomSpawn.Server server = (CustomSpawn.Server) getServer();
		CustomSpawn spawn = server.blockspeedrun$customSpawn();
		if (spawn == null) return;
		server.blockspeedrun$clearCustomSpawn();
		if (spawn.refused() != null) player.sendSystemMessage(Component.translatable("blockspeedrun.spawn.outside", spawn.refused()));
	}
}
