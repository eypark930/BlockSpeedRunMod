package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joining a world, and the moment the server has told us the player's inventory after that. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleLogin", at = @At("RETURN"))
	private void blockspeedrun$onJoin(ClientboundLoginPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onJoin();
	}

	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void blockspeedrun$onInventory(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		if (packet.getContainerId() == 0) BlockSpeedRunClient.onInventorySynced();
	}
}
