package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Carries the custom spawn from the world's creation to the server's own thread. */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin implements CustomSpawn.Server {
	@Unique
	private CustomSpawn blockspeedrun$customSpawn;

	@Inject(method = "<init>*", at = @At("RETURN"))
	private void blockspeedrun$takeCustomSpawn(CallbackInfo ci) {
		CustomSpawn chosen = CustomSpawn.take();
		if (chosen != null) blockspeedrun$customSpawn = chosen;
	}

	@Override
	public CustomSpawn blockspeedrun$customSpawn() {
		return blockspeedrun$customSpawn;
	}

	@Override
	public void blockspeedrun$clearCustomSpawn() {
		blockspeedrun$customSpawn = null;
	}
}
