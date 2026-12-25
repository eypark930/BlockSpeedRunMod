package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.ClientConnection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.text.TranslatableText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Starts the player exactly where they asked to spawn, in place of the random spot the game picks in the
 * spawn radius. Runs before the player is told where they are, so it isn't a teleport.
 */
@Mixin(PlayerManager.class)
public abstract class PlayerManagerMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "onPlayerConnect", at = @At("HEAD"))
	private void blockspeedrun$placeAtCustomSpawn(ClientConnection connection, ServerPlayerEntity player, CallbackInfo ci) {
		CustomSpawn.Server holder = (CustomSpawn.Server) server;
		CustomSpawn spawn = holder.blockspeedrun$customSpawn();
		if (spawn == null) return;
		double[] spot = spawn.spot();
		if (spot != null) player.refreshPositionAndAngles(spot[0], spot[1], spot[2], 0.0F, 0.0F);
	}

	/** A choice outside the spawn radius is reported once the player can read it. */
	@Inject(method = "onPlayerConnect", at = @At("RETURN"))
	private void blockspeedrun$reportCustomSpawn(ClientConnection connection, ServerPlayerEntity player, CallbackInfo ci) {
		CustomSpawn.Server holder = (CustomSpawn.Server) server;
		CustomSpawn spawn = holder.blockspeedrun$customSpawn();
		if (spawn == null) return;
		holder.blockspeedrun$clearCustomSpawn();
		if (spawn.refused() != null) player.sendMessage(new TranslatableText("blockspeedrun.spawn.outside", spawn.refused()));
	}
}
