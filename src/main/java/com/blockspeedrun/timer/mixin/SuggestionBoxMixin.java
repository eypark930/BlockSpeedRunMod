package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Suggests the mod's own command in chat, and stops the game from marking it as unknown. */
@Mixin(SuggestionBox.class)
public abstract class SuggestionBoxMixin {
	@Inject(method = "fromPacket", at = @At("RETURN"))
	private static void blockspeedrun$suggestCommand(ClientboundCommandsPacket packet, CallbackInfoReturnable<SuggestionBox> cir) {
		blockspeedrun$add(((CommandBoxAccessor) cir.getReturnValue()).blockspeedrun$dispatcher());
	}

	private static <S> void blockspeedrun$add(CommandDispatcher<S> commands) {
		commands.getRoot().addChild(LiteralArgumentBuilder.<S>literal(BlockSpeedRunClient.END_RUN_COMMAND)
				.executes(context -> 0).build());
	}
}
