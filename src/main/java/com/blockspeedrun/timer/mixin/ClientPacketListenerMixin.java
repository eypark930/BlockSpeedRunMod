package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moment the server has told us the player's inventory, after joining. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void blockspeedrun$onInventory(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		if (packet.getContainerId() == 0) BlockSpeedRunClient.onInventorySynced();
	}
}
