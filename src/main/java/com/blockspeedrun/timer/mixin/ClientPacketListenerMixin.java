package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joining a world, and the moment the server has told us the player's inventory after that. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Shadow
	public abstract CommandDispatcher<ClientSuggestionProvider> getCommands();

	@Inject(method = "handleLogin", at = @At("RETURN"))
	private void blockspeedrun$onJoin(ClientboundLoginPacket packet, CallbackInfo ci) {
		BlockSpeedRunClient.onJoin();
	}

	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void blockspeedrun$onInventory(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		if (packet.containerId() == 0) BlockSpeedRunClient.onInventorySynced();
	}

	/** The mod's own command works in every world, whatever the server allows, so the server doesn't get it. */
	@Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
	private void blockspeedrun$onCommand(String command, CallbackInfo ci) {
		if (BlockSpeedRunClient.onCommand(command)) ci.cancel();
	}

	/** Suggests the mod's own command in chat, and stops the game from marking it as unknown. */
	@Inject(method = "handleCommands", at = @At("TAIL"))
	private void blockspeedrun$suggestCommand(ClientboundCommandsPacket packet, CallbackInfo ci) {
		getCommands().getRoot().addChild(LiteralArgumentBuilder.<ClientSuggestionProvider>literal(BlockSpeedRunClient.END_RUN_COMMAND)
				.executes(context -> 0).build());
	}
}
