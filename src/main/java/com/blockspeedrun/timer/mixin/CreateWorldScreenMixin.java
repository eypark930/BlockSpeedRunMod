package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldGenSettingsComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Reads the seed box as the world is created: the world itself only keeps the resulting number.
 * Re-Create fills the box with the old world's seed, so that counts as a set seed.
 * Also adds the boxes for a set seed world's spawn to More World Options.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
	@Shadow
	@Final
	public WorldGenSettingsComponent worldGenSettingsComponent;
	@Shadow
	private boolean displayOptions;

	@Unique
	private final CustomSpawn.Fields blockspeedrun$spawnFields = CustomSpawn.Fields.forScreen(this);
	@Unique
	private EditBox blockspeedrun$spawnX;
	@Unique
	private EditBox blockspeedrun$spawnZ;

	private CreateWorldScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void blockspeedrun$addSpawnBoxes(CallbackInfo ci) {
		CustomSpawn.Fields fields = blockspeedrun$spawnFields;
		// Atum's settings have its Demo Mode button in the usual place, and nothing where Cancel normally is.
		int y = CustomSpawn.Fields.isAtum(this) ? height - 28 : 151;
		blockspeedrun$spawnX = blockspeedrun$spawnBox(width / 2 + 5, y, 72, new TranslatableComponent("blockspeedrun.spawn.x"), fields.x, text -> fields.x = text);
		blockspeedrun$spawnZ = blockspeedrun$spawnBox(width / 2 + 83, y, 72, new TranslatableComponent("blockspeedrun.spawn.z"), fields.z, text -> fields.z = text);
		blockspeedrun$updateSpawnBoxes();
	}

	@Unique
	private EditBox blockspeedrun$spawnBox(int x, int y, int width, Component name, String saved, Consumer<String> save) {
		EditBox box = new EditBox(font, x, y, width, 20, name);
		box.setFilter(CustomSpawn::isAllowed);
		box.setResponder(text -> {
			save.accept(text);
			box.setSuggestion(text.isEmpty() ? name.getString() : null);
		});
		box.setValue(saved);
		box.setSuggestion(saved.isEmpty() ? name.getString() : null);
		addWidget(box);
		return box;
	}

	/** Shows the boxes with the other world options. There is nothing to type in until the seed box is filled in. */
	@Inject(method = {"tick", "setDisplayOptions"}, at = @At("TAIL"))
	private void blockspeedrun$onChange(CallbackInfo ci) {
		blockspeedrun$updateSpawnBoxes();
	}

	@Unique
	private void blockspeedrun$updateSpawnBoxes() {
		if (blockspeedrun$spawnX == null || blockspeedrun$spawnZ == null) return; // the screen is still being set up
		boolean setSeed = BlockSpeedRunClient.isSetSeed(worldGenSettingsComponent.seedEdit.getValue());
		for (EditBox box : new EditBox[] {blockspeedrun$spawnX, blockspeedrun$spawnZ}) {
			box.setVisible(displayOptions);
			box.setEditable(setSeed);
			box.active = setSeed;
		}
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawSpawnBoxes(PoseStack poseStack, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (!displayOptions) return;
		blockspeedrun$spawnX.render(poseStack, mouseX, mouseY, delta);
		blockspeedrun$spawnZ.render(poseStack, mouseX, mouseY, delta);
		if (blockspeedrun$spawnX.isMouseOver(mouseX, mouseY) || blockspeedrun$spawnZ.isMouseOver(mouseX, mouseY)) {
			renderTooltip(poseStack, font.split(new TranslatableComponent("blockspeedrun.spawn.tooltip"), 200), mouseX, mouseY);
		}
	}

	/** Atum saves its settings however its screen is closed, so the boxes are saved with them. */
	@Inject(method = "removed", at = @At("HEAD"))
	private void blockspeedrun$onRemoved(CallbackInfo ci) {
		if (CustomSpawn.Fields.isAtum(this)) blockspeedrun$spawnFields.saveForAtum();
	}

	@Inject(method = "onCreate", at = @At("HEAD"))
	private void blockspeedrun$onCreate(CallbackInfo ci) {
		String seed = worldGenSettingsComponent.seedEdit.getValue();
		BlockSpeedRunClient.onSeedChosen(seed);
		CustomSpawn.choose(BlockSpeedRunClient.isSetSeed(seed), blockspeedrun$spawnFields);
	}
}
