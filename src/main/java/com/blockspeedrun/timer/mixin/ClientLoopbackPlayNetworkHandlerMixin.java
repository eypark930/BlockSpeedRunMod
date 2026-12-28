package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.network.ClientLoopbackPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joining a world, and the moments the server has told us the player's inventory or position. Servers too, despite its name. */
@Mixin(ClientLoopbackPlayNetworkHandler.class)
public abstract class ClientLoopbackPlayNetworkHandlerMixin {
	@Inject(method = "onGameJoin", at = @At("TAIL"))
	private void blockspeedrun$onJoin(GameJoinS2CPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onJoin();
	}

	@Inject(method = "onInventory", at = @At("TAIL"))
	private void blockspeedrun$onInventory(InventoryS2CPacket packet, CallbackInfo ci) {
		if (packet.syncId == 0) BlockSpeedRunClient.onInventorySynced();
	}

	/** The server and the player use the same packet for a position in this version. */
	@Inject(method = "onPlayerMove", at = @At("TAIL"))
	private void blockspeedrun$onPosition(PlayerMoveC2SPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onServerPosition();
	}
}
