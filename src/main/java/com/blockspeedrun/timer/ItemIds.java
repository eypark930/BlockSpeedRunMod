package com.blockspeedrun.timer;

import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * The website knows items by their current Minecraft ids. Before 1.13 many of them shared one id and
 * were told apart by a number, e.g. red wool was "wool" with damage 14. item_ids.properties lists the
 * current id of every one of those, and of the items that have been renamed since.
 */
public final class ItemIds {
	private static final String MINECRAFT = "minecraft:";
	private static final Properties CURRENT = load();
	/** Every item the game can show, one stack for each current id. */
	private static Map<String, ItemStack> stacks;

	private ItemIds() {
	}

	private static Properties load() {
		Properties ids = new Properties();
		try (InputStream in = ItemIds.class.getResourceAsStream("/assets/blockspeedrun/item_ids.properties")) {
			ids.load(in);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read item_ids.properties", e);
		}
		return ids;
	}

	/** The current id of the item in the stack, e.g. "minecraft:red_wool". */
	public static String of(ItemStack stack) {
		String id = Game.registryId(stack.getItem());
		if (!id.startsWith(MINECRAFT)) return id;
		String old = id.substring(MINECRAFT.length());
		int damage = stack.getData();
		// Until 1.9, splash potions were potions with this bit set.
		if (Game.SPLASH_POTIONS_ARE_POTIONS && old.equals("potion") && (damage & 16384) != 0) return MINECRAFT + "splash_potion";
		String current = CURRENT.getProperty(old + "." + damage);
		if (current == null) current = CURRENT.getProperty(old + ".0");
		if (current == null) current = CURRENT.getProperty(old, old);
		return MINECRAFT + current;
	}

	/** One stack of every item in the game. */
	public static Collection<ItemStack> all() {
		return stacks().values();
	}

	/** The item with this current id, or null when this version of the game doesn't have it. */
	public static ItemStack stack(String id) {
		return id == null ? null : stacks().get(id);
	}

	private static Map<String, ItemStack> stacks() {
		if (stacks == null) {
			Map<String, ItemStack> map = new LinkedHashMap<>();
			for (ItemStack stack : Game.allStacks()) {
				String id = of(stack);
				if (!id.equals(MINECRAFT) && !map.containsKey(id)) map.put(id, stack);
			}
			stacks = Collections.unmodifiableMap(map);
		}
		return stacks;
	}
}
