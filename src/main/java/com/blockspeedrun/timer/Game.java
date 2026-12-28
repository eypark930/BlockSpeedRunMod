package com.blockspeedrun.timer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/** The calls that differ between the old versions of Minecraft (1.6.4, 1.7.10, 1.8.9, 1.12.2). */
public final class Game {
	public static final boolean SPLASH_POTIONS_ARE_POTIONS = true;
	private static final int GL_RESCALE_NORMAL = 32826;
	private static final ItemRenderer ITEMS = new ItemRenderer();
	private static final Properties ITEM_NAMES = loadItemNames();
	private static final Queue<Runnable> TASKS = new ConcurrentLinkedQueue<>();

	private Game() {
	}

	public static PlayerEntity player(MinecraftClient client) {
		return client.field_3805;
	}

	/** False while the server hasn't sent the chunk the player is in. */
	public static boolean isChunkLoaded(PlayerEntity player) {
		return player.world.getChunkFromPos(MathHelper.floor(player.x), MathHelper.floor(player.z)).loaded;
	}

	/** True when the player would be standing on something if they were moved by this much. */
	public static boolean hasGround(PlayerEntity player, double x, double y, double z) {
		// method_592 returns a moved copy; offset() would move the player's own box.
		return !player.world.doesBoxCollide(player, player.boundingBox.method_592(x, y - 0.05, z)).isEmpty();
	}

	public static boolean isPaused(MinecraftClient client) {
		return client.paused;
	}

	/** Runs the task on the game's main thread, in the next tick. */
	public static void runOnMainThread(MinecraftClient client, Runnable task) {
		TASKS.add(task);
	}

	static void runQueuedTasks() {
		for (Runnable task = TASKS.poll(); task != null; task = TASKS.poll()) task.run();
	}

	public static Window window(MinecraftClient client) {
		return new Window(client.options, client.width, client.height);
	}

	public static boolean isEmpty(ItemStack stack) {
		return stack == null;
	}

	private static Properties loadItemNames() {
		Properties names = new Properties();
		try (InputStream in = Game.class.getResourceAsStream("/assets/blockspeedrun/item_names.properties")) {
			names.load(in);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read item_names.properties", e);
		}
		return names;
	}

	/** The id the item got in 1.7; here items only have a number. An item from another mod is "unknown:" and its number. */
	public static String registryId(Item item) {
		String name = ITEM_NAMES.getProperty(String.valueOf(item.id));
		return name == null ? "unknown:" + item.id : "minecraft:" + name;
	}

	/** Every kind of every item, in the order the game lists them. */
	public static List<ItemStack> allStacks() {
		List<ItemStack> stacks = new ArrayList<>();
		for (Item item : Item.ITEMS) {
			// Also skips blocks that can't be held, like redstone on the ground.
			if (item == null || registryId(item).startsWith("unknown:")) continue;
			// Spawn eggs can't be obtained in survival, and they are all one item here.
			if (registryId(item).equals("minecraft:spawn_egg")) continue;
			List<ItemStack> kinds = new ArrayList<>();
			if (item.getItemGroup() != null) item.method_3345(item.id, item.getItemGroup(), kinds);
			addKinds(stacks, item, kinds);
		}
		return stacks;
	}

	private static void addKinds(List<ItemStack> stacks, Item item, List<ItemStack> kinds) {
		// Items that aren't in the creative menu, like the dragon egg, don't list any.
		if (kinds.isEmpty()) stacks.add(new ItemStack(item));
		for (ItemStack kind : kinds) stacks.add(new ItemStack(item, 1, kind.getData()));
	}

	public static TextFieldWidget textField(TextRenderer font, int x, int y, int width, int height) {
		return new TextFieldWidget(font, x, y, width, height);
	}

	public static void clickTextField(TextFieldWidget field, int x, int y, int button) {
		field.mouseClicked(x, y, button);
	}

	public static void playFinishSound(MinecraftClient client) {
		client.field_3759.playSound("random.levelup", 1.0F, 1.0F);
	}

	/** How far down the achievement popup in the top-right corner reaches: 1 slot while there is one. */
	public static int toastSlots(MinecraftClient client) {
		return client.notification.achievement != null && client.notification.time != 0L ? 1 : 0;
	}

	// ---------- Drawing ----------

	public static void drawText(TextRenderer font, String text, int x, int y, int color, boolean shadow) {
		if (shadow) font.method_956(text, x, y, color);
		else font.draw(text, x, y, color);
	}

	public static void drawItem(ItemStack stack, int x, int y) {
		MinecraftClient client = MinecraftClient.getInstance();
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		GL11.glEnable(GL_RESCALE_NORMAL);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		DiffuseLighting.enable();
		ITEMS.method_5764(client.textRenderer, client.getTextureManager(), stack, x, y);
		DiffuseLighting.disable();
		GL11.glDisable(GL_RESCALE_NORMAL);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
	}

	/** Item icons are drawn well in front of everything else; this draws in front of them. */
	public static void fillOverItems(int x0, int y0, int x1, int y1, int color) {
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		Draw.fill(x0, y0, x1, y1, color);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
	}

	/** Moves and scales everything drawn until {@link #endScaled()}. */
	public static void beginScaled(int x, int y, float scale) {
		GL11.glPushMatrix();
		GL11.glTranslatef(x, y, 0.0F);
		GL11.glScalef(scale, scale, scale);
	}

	public static void endScaled() {
		GL11.glPopMatrix();
	}

	/** Draws a tooltip next to the mouse, in front of everything. Only screens with an inventory have their own in this version. */
	public static void drawTooltip(TextRenderer font, List<String> lines, int mouseX, int mouseY, int screenWidth, int screenHeight) {
		if (lines.isEmpty()) return;
		int width = 0;
		for (String line : lines) width = Math.max(width, font.getStringWidth(line));
		int height = lines.size() == 1 ? 8 : lines.size() * 10;
		int x = mouseX + 12;
		int y = mouseY - 12;
		if (x + width + 4 > screenWidth) x = Math.max(4, mouseX - 16 - width);
		y = Math.max(4, Math.min(y, screenHeight - height - 4));
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		Draw.fill(x - 3, y - 4, x + width + 3, y + height + 4, 0xF0100010);
		Draw.fill(x - 4, y - 3, x - 3, y + height + 3, 0xF0100010);
		Draw.fill(x + width + 3, y - 3, x + width + 4, y + height + 3, 0xF0100010);
		Draw.outline(x - 3, y - 3, width + 6, height + 6, 0x505000FF);
		for (int i = 0; i < lines.size(); i++) {
			// The first line is the title, a little apart from the rest.
			drawText(font, lines.get(i), x, y + i * 10 + (i > 0 ? 2 : 0), 0xFFFFFFFF, true);
		}
		GL11.glEnable(GL11.GL_DEPTH_TEST);
	}
}
