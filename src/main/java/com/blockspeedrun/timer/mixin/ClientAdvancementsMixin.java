package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.advancement.SimpleAdvancement;
import net.minecraft.class_3295;
import net.minecraft.network.packet.c2s.play.AdvancementUpdatePacket;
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
@Mixin(class_3295.class)
public abstract class ClientAdvancementsMixin {
	@Shadow
	@Final
	private Map<SimpleAdvancement, AdvancementProgress> field_16129;

	@Inject(method = "onProgressUpdate", at = @At("TAIL"))
	private void blockspeedrun$onUpdate(AdvancementUpdatePacket packet, CallbackInfo ci) {
		List<String> completed = new ArrayList<>();
		field_16129.forEach((advancement, state) -> {
			if (state.method_14833()) completed.add(advancement.getIdentifier().toString());
		});
		BlockSpeedRunClient.onAdvancements(completed);
	}
}
