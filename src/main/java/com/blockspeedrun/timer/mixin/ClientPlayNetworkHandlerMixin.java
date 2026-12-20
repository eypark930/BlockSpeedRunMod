package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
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
}
