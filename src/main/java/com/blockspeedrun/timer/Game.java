package com.blockspeedrun.timer;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.advancement.Achievement;
import net.minecraft.advancement.AchievementsAndCriterions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Everything that is different between the old versions of Minecraft (1.7.10, 1.8.9, 1.12.2). */
public final class Game {
	public static final boolean SPLASH_POTIONS_ARE_POTIONS = true;

	private Game() {
	}

	public static PlayerEntity player(MinecraftClient client) {
		return client.player;
	}

	/** False while the server hasn't sent the chunk the player is in. */
	public static boolean isChunkLoaded(PlayerEntity player) {
		return player.world.getChunk(new BlockPos(player.x, 0, player.z)).isLoaded();
	}

	/** True when the player would be standing on something if they were moved by this much. */
	public static boolean hasGround(PlayerEntity player, double x, double y, double z) {
		return !player.world.doesBoxCollide(player, player.getBoundingBox().offset(x, y - 0.05, z)).isEmpty();
	}

	/** The ids of the achievements the server says the player has in this world. */
	public static List<String> completedAchievements(MinecraftClient client) {
		List<String> completed = new ArrayList<>();
		for (Object entry : AchievementsAndCriterions.ACHIEVEMENTS) {
			Achievement achievement = (Achievement) entry;
			if (client.player.getStatHandler().hasAchievement(achievement)) completed.add(achievement.name);
		}
		return completed;
	}

	/** Runs the task on the game's main thread. */
	public static void runOnMainThread(MinecraftClient client, Runnable task) {
		client.submit(task);
	}

	public static Window window(MinecraftClient client) {
		return new Window(client);
	}

	public static boolean isEmpty(ItemStack stack) {
		return stack == null;
	}

	public static String registryId(Item item) {
		return String.valueOf(Item.REGISTRY.getIdentifier(item));
	}

	/** Every kind of every item, in the order the game lists them. */
	public static List<ItemStack> allStacks() {
		List<ItemStack> stacks = new ArrayList<>();
		for (Item item : Item.REGISTRY) {
			// Spawn eggs can't be obtained in survival, and they are all one item here.
			if (registryId(item).equals("minecraft:spawn_egg")) continue;
			List<ItemStack> kinds = new ArrayList<>();
			if (item.getItemGroup() != null) item.appendItemStacks(item, item.getItemGroup(), kinds);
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
		return new TextFieldWidget(0, font, x, y, width, height);
	}

	public static void clickTextField(TextFieldWidget field, int x, int y, int button) {
		field.mouseClicked(x, y, button);
	}

	public static void playFinishSound(MinecraftClient client) {
		client.getSoundManager().play(PositionedSoundInstance.master(new Identifier("random.levelup"), 1.0F));
	}

	public static ClickEvent openUrl(String url) {
		return new ClickEvent(ClickEvent.Action.OPEN_URL, url);
	}

	public static ClickEvent runCommand(String command) {
		return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
	}

	public static HoverEvent showText(String text) {
		return new HoverEvent(HoverEvent.Action.SHOW_TEXT, new LiteralText(text));
	}

	/** How far down the achievement popup in the top-right corner reaches: 1 slot while there is one. */
	public static int toastSlots(MinecraftClient client) {
		return client.notification.achievement != null && client.notification.time != 0L ? 1 : 0;
	}

	// ---------- Drawing ----------

	public static void drawText(TextRenderer font, String text, int x, int y, int color, boolean shadow) {
		if (shadow) font.drawWithShadow(text, x, y, color);
		else font.draw(text, x, y, color);
	}

	public static void drawItem(ItemStack stack, int x, int y) {
		MinecraftClient client = MinecraftClient.getInstance();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableDepthTest();
		DiffuseLighting.enable();
		client.getItemRenderer().renderInGuiWithOverrides(stack, x, y);
		DiffuseLighting.disable();
		GlStateManager.disableRescaleNormal();
		GlStateManager.enableAlphaTest();
	}

	/** Item icons are drawn well in front of everything else; this draws in front of them. */
	public static void fillOverItems(int x0, int y0, int x1, int y1, int color) {
		GlStateManager.disableDepthTest();
		Draw.fill(x0, y0, x1, y1, color);
		GlStateManager.enableDepthTest();
	}

	/** Moves and scales everything drawn until {@link #endScaled()}. */
	public static void beginScaled(int x, int y, float scale) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(scale, scale, scale);
	}

	public static void endScaled() {
		GlStateManager.popMatrix();
	}

	/** Tooltips leave the lighting on, which would darken whatever is drawn next. */
	public static void endTooltip() {
		DiffuseLighting.disable();
		GlStateManager.disableRescaleNormal();
	}
}
