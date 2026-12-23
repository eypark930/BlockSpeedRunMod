package com.blockspeedrun.timer;

import com.blockspeedrun.timer.api.ApiModels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Something to race for: an item, an advancement (an achievement before 1.12), or all of those. There is one object for each, so == works. */
public final class Goal {
	private static final Map<String, Goal> CACHE = new ConcurrentHashMap<>();

	/** How the settings and the timer write it: the website's id for an item, or an {@link Advancements} target. */
	public final String id;
	/** The item, or the one whose icon an advancement has. */
	private final ItemStack stack;
	private final Advancements.Entry advancement;

	private Goal(String id, ItemStack stack, Advancements.Entry advancement) {
		this.id = id;
		this.stack = stack;
		this.advancement = advancement;
	}

	/** The goal with this id, or null when this version doesn't have it. */
	public static Goal of(String id) {
		if (id == null) return null;
		if (Advancements.ALL.equals(id)) return CACHE.computeIfAbsent(id, key -> new Goal(key, ItemIds.stack("minecraft:nether_star"), null));
		Advancements.Entry entry = Advancements.get(id);
		if (entry != null) {
			return CACHE.computeIfAbsent(id, key -> {
				ItemStack icon = ItemIds.stack(entry.icon);
				return new Goal(key, icon == null ? ItemIds.stack("minecraft:paper") : icon, entry);
			});
		}
		ItemStack item = Advancements.isTarget(id) ? null : ItemIds.stack(id);
		return item == null ? null : of(item);
	}

	public static Goal of(ItemStack item) {
		return CACHE.computeIfAbsent(ItemIds.of(item), key -> new Goal(key, item, null));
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

	public ItemStack icon() {
		return stack;
	}

	public String name() {
		if (isItem()) return BlockSpeedRunClient.itemName(stack);
		return isAll() ? I18n.translate("blockspeedrun.goal.all", Advancements.versions()) : I18n.translate(advancement.title);
	}

	/** What to do for an advancement; an item just has its id. */
	public String description() {
		if (isItem()) return id;
		if (isAll()) return I18n.translate("blockspeedrun.goal.all_description", Advancements.total());
		// "Taking Inventory" names the key to press.
		return I18n.translate(advancement.description, GameOptions.getFormattedNameForKeyCode(MinecraftClient.getInstance().options.inventoryKey.getCode()));
	}

	/** Whether a search for this text, in lower case, finds the goal. */
	public boolean matches(String query) {
		return id.contains(query) || name().toLowerCase(Locale.ROOT).contains(query)
				|| !isItem() && description().toLowerCase(Locale.ROOT).contains(query);
	}
}
