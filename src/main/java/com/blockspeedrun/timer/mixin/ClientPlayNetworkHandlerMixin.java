package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.Game;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.StatsUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joining a world, and the moments the server has told us the player's inventory or position. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
	@Inject(method = "onGameJoin", at = @At("TAIL"))
	private void blockspeedrun$onJoin(GameJoinS2CPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onJoin();
	}

	@Inject(method = "onInventory", at = @At("TAIL"))
	private void blockspeedrun$onInventory(InventoryS2CPacket packet, CallbackInfo ci) {
		if (packet.getScreenId() == 0) BlockSpeedRunClient.onInventorySynced();
	}

	@Inject(method = "onPlayerPositionLook", at = @At("TAIL"))
	private void blockspeedrun$onPosition(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onServerPosition();
	}

	/** Which achievements are completed, right after joining and whenever that changes. */
	@Inject(method = "onStatsUpdate", at = @At("TAIL"))
	private void blockspeedrun$onStats(StatsUpdateS2CPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onAdvancements(Game.completedAchievements(MinecraftClient.getInstance()));
	}
}
