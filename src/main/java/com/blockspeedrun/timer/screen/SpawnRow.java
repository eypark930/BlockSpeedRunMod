package com.blockspeedrun.timer.screen;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.CustomSpawn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** The boxes for a set seed world's spawn, below the seed box on the Create New World screen. */
public final class SpawnRow {
	private SpawnRow() {
	}

	public static GridLayout create(CreateWorldScreen screen) {
		Font font = Minecraft.getInstance().font;
		WorldCreationUiState state = screen.getUiState();
		CustomSpawn.Fields fields = ((CustomSpawn.Screen) screen).blockspeedrun$spawnFields();

		GridLayout grid = new GridLayout().columnSpacing(6);
		GridLayout.RowHelper row = grid.createRowHelper(3);
		row.addChild(new StringWidget(96, 20, Component.translatable("blockspeedrun.spawn.label"), font).alignLeft());
		row.addChild(box(font, state, "blockspeedrun.spawn.x", fields.x, text -> fields.x = text));
		row.addChild(box(font, state, "blockspeedrun.spawn.z", fields.z, text -> fields.z = text));
		return grid;
	}

	private static EditBox box(Font font, WorldCreationUiState state, String name, String saved, Consumer<String> save) {
		EditBox box = box(font, 100, name, saved, save);
		// Only for set seeds, so there is nothing to type in until the seed box is filled in.
		state.addListener(s -> setEnabled(box, BlockSpeedRunClient.isSetSeed(s.getSeed())));
		return box;
	}

	public static void setEnabled(EditBox box, boolean setSeed) {
		box.setEditable(setSeed);
		box.active = setSeed;
	}

	public static EditBox box(Font font, int width, String name, String saved, Consumer<String> save) {
		EditBox box = new EditBox(font, 0, 0, width, 20, Component.translatable(name));
		box.setHint(Component.translatable(name));
		box.setTooltip(Tooltip.create(Component.translatable("blockspeedrun.spawn.tooltip")));
		box.setFilter(CustomSpawn::isAllowed);
		box.setValue(saved);
		box.setResponder(save);
		return box;
	}
}
