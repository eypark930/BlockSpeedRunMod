package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import com.blockspeedrun.timer.screen.SpawnRow;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the spawn boxes to the Atum mod's options, between its seed box and its buttons. Atum doesn't
 * use the Create New World screen's own boxes. Its methods only have their names from a real game.
 */
@Pseudo
@Mixin(targets = "me.voidxwalker.autoreset.screen.AutoResetOptionScreen", remap = false)
public abstract class AtumOptionScreenMixin extends Screen implements CustomSpawn.AtumScreen {
	@Shadow
	private EditBox seedField;

	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = CustomSpawn.Fields.forAtum();
	@Unique
	private EditBox blockspeedrun$spawnX;
	@Unique
	private EditBox blockspeedrun$spawnZ;

	private AtumOptionScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "method_25426", at = @At("TAIL"), require = 0)
	private void blockspeedrun$onInit(CallbackInfo ci) {
		CustomSpawn.Fields fields = blockspeedrun$spawnFields;
		blockspeedrun$spawnX = addRenderableWidget(SpawnRow.box(font, 97, "blockspeedrun.spawn.x", fields.x, text -> fields.x = text));
		blockspeedrun$spawnX.setPosition(width / 2 - 100, height - 130);
		blockspeedrun$spawnZ = addRenderableWidget(SpawnRow.box(font, 97, "blockspeedrun.spawn.z", fields.z, text -> fields.z = text));
		blockspeedrun$spawnZ.setPosition(width / 2 + 3, height - 130);
		blockspeedrun$updateSpawnBoxes();
	}

	/** There is nothing to type in until the seed box is filled in. */
	@Unique
	private void blockspeedrun$updateSpawnBoxes() {
		boolean setSeed = BlockSpeedRunClient.isSetSeed(seedField.getValue());
		SpawnRow.setEnabled(blockspeedrun$spawnX, setSeed);
		SpawnRow.setEnabled(blockspeedrun$spawnZ, setSeed);
	}

	@Override
	public void tick() {
		super.tick();
		if (blockspeedrun$spawnX != null) blockspeedrun$updateSpawnBoxes();
	}

	@Override
	public void blockspeedrun$saveSpawn() {
		blockspeedrun$spawnFields.saveForAtum();
	}
}
