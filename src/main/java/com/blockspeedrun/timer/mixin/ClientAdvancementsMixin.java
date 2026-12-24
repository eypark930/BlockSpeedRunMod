package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Which advancements are completed, right after joining and whenever that changes. */
@Mixin(ClientAdvancements.class)
public abstract class ClientAdvancementsMixin {
	@Shadow
	@Final
	private Map<AdvancementHolder, AdvancementProgress> progress;

	@Inject(method = "update", at = @At("TAIL"))
	private void blockspeedrun$onUpdate(ClientboundUpdateAdvancementsPacket packet, CallbackInfo ci) {
		List<String> completed = new ArrayList<>();
		progress.forEach((advancement, state) -> {
			if (state.isDone()) completed.add(advancement.id().toString());
		});
		BlockSpeedRunClient.onAdvancements(completed);
	}
}
