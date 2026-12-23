package com.blockspeedrun.timer.screen;

import com.blockspeedrun.timer.CustomSpawn;
import com.blockspeedrun.timer.Draw;
import com.blockspeedrun.timer.Game;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;

/** The two boxes for a set seed world's spawn, on the screens that have a seed box. */
public final class SpawnBoxes {
	private final TextRenderer font;
	private final CustomSpawn.Fields fields;
	private final TextFieldWidget xBox;
	private final TextFieldWidget zBox;
	private final int xLeft;
	private final int zLeft;
	private final int top;
	private final int width;

	public SpawnBoxes(TextRenderer font, CustomSpawn.Fields fields, int xLeft, int zLeft, int top, int width) {
		this.font = font;
		this.fields = fields;
		this.xLeft = xLeft;
		this.zLeft = zLeft;
		this.top = top;
		this.width = width;
		xBox = Game.textField(font, xLeft, top, width, 20);
		xBox.setText(fields.x);
		zBox = Game.textField(font, zLeft, top, width, 20);
		zBox.setText(fields.z);
	}

	/** There is nothing to type in until the seed box is filled in. */
	public void setEnabled(boolean setSeed) {
		for (TextFieldWidget box : new TextFieldWidget[] {xBox, zBox}) {
			box.setEditable(setSeed);
			if (!setSeed) box.setFocused(false);
		}
	}

	public boolean isFocused() {
		return xBox.isFocused() || zBox.isFocused();
	}

	public void tick() {
		xBox.tick();
		zBox.tick();
	}

	public void keyPressed(char character, int code) {
		fields.x = type(xBox, fields.x, character, code);
		fields.z = type(zBox, fields.z, character, code);
	}

	/** Passes a key to the box if it has the focus, and undoes it if that leaves something that isn't a coordinate. */
	private static String type(TextFieldWidget box, String before, char character, int code) {
		if (!box.isFocused()) return before;
		int cursor = box.getCursor();
		box.keyPressed(character, code);
		if (CustomSpawn.isAllowed(box.getText())) return box.getText();
		box.setText(before);
		box.setCursor(cursor);
		return before;
	}

	public void mouseClicked(int mouseX, int mouseY, int button) {
		Game.clickTextField(xBox, mouseX, mouseY, button);
		Game.clickTextField(zBox, mouseX, mouseY, button);
	}

	/** Draws the boxes. Returns whether the mouse is over one of them. */
	public boolean render(int mouseX, int mouseY) {
		boolean hovered = render(xBox, xLeft, "blockspeedrun.spawn.x", mouseX, mouseY);
		hovered |= render(zBox, zLeft, "blockspeedrun.spawn.z", mouseX, mouseY);
		return hovered;
	}

	/** Draws the box, with its name in it while it's empty. */
	private boolean render(TextFieldWidget box, int left, String name, int mouseX, int mouseY) {
		box.render();
		if (box.getText().isEmpty() && !box.isFocused()) Draw.text(font, I18n.translate(name), left + 4, top + 6, 0xFF707070, true);
		return mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + 20;
	}
}
