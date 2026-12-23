package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Something to race for: an item, an advancement, or every advancement. There is one object for each, so == works. */
public final class Goal {
	private static final Map<String, Goal> CACHE = new ConcurrentHashMap<>();

	/** How the settings and the timer write it: an item id, or an {@link Advancements} target. */
	public final String id;
	/** The item, or the one whose icon an advancement has. */
	private final Item item;
	private final Advancements.Entry advancement;

	private Goal(String id, Item item, Advancements.Entry advancement) {
		this.id = id;
		this.item = item;
		this.advancement = advancement;
	}

	/** The goal with this id, or null when this version doesn't have it. */
	public static Goal of(String id) {
		if (id == null) return null;
		if (Advancements.ALL.equals(id)) return CACHE.computeIfAbsent(id, key -> new Goal(key, Items.NETHER_STAR, null));
		Advancements.Entry entry = Advancements.get(id);
		if (entry != null) {
			return CACHE.computeIfAbsent(id, key -> {
				Item icon = BlockSpeedRunClient.targetItem(entry.icon);
				return new Goal(key, icon == null ? Items.PAPER : icon, entry);
			});
		}
		Item item = Advancements.isTarget(id) ? null : BlockSpeedRunClient.targetItem(id);
		return item == null ? null : of(item);
	}

	public static Goal of(Item item) {
		return CACHE.computeIfAbsent(BlockSpeedRunClient.itemId(item), key -> new Goal(key, item, null));
	}

	/** What a run on the website was for, or null when this version doesn't have it. */
	public static Goal of(ApiModels.ItemRef ref) {
		if (ref == null) return null;
		return of(ref.advancementId == null ? ref.itemId : Advancements.targetFor(ref.advancementId));
	}

	/** Every advancement, after the one for all of them together. */
	public static List<Goal> advancements() {
		List<Goal> goals = new ArrayList<>();
		goals.add(of(Advancements.ALL));
		for (Advancements.Entry entry : Advancements.entries()) goals.add(of(entry.target()));
		return goals;
	}

	public boolean isItem() {
		return !Advancements.isTarget(id);
	}

	public boolean isAll() {
		return Advancements.ALL.equals(id);
	}

	/** The item, or null for an advancement. */
	public Item item() {
		return isItem() ? item : null;
	}

	public ItemStack icon() {
		return new ItemStack(item);
	}

	public Component name() {
		if (isItem()) return BlockSpeedRunClient.itemName(item);
		return isAll() ? new TranslatableComponent("blockspeedrun.goal.all", Advancements.versions()) : new TranslatableComponent(advancement.title);
	}

	/** What to do for an advancement; an item just has its id. */
	public Component description() {
		if (isItem()) return new TextComponent(id);
		return isAll() ? new TranslatableComponent("blockspeedrun.goal.all_description", Advancements.total()) : new TranslatableComponent(advancement.description);
	}

	/** Whether a search for this text, in lower case, finds the goal. */
	public boolean matches(String query) {
		return id.contains(query) || name().getString().toLowerCase(Locale.ROOT).contains(query)
				|| !isItem() && description().getString().toLowerCase(Locale.ROOT).contains(query);
	}
}
