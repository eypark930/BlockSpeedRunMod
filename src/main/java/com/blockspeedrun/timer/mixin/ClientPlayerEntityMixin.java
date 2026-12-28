package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.advancement.Achievement;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.stat.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notices achievements, also those the player already completed in another world. */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
	@Inject(method = "incrementStat", at = @At("TAIL"))
	private void blockspeedrun$onStat(Stat stat, int amount, CallbackInfo ci) {
		if (stat instanceof Achievement) BlockSpeedRunClient.onAchieved((Achievement) stat);
	}
}
