package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** Adds the mod's own text to the game's: Minecraft only reads language files from resource packs, not from mods. */
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
	@ModifyArg(method = "loadFrom", at = @At(value = "INVOKE",
			target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;"))
	private static Map<String, String> blockspeedrun$addText(Map<String, String> text) {
		try (InputStream in = BlockSpeedRunClient.class.getResourceAsStream("/assets/blockspeedrun/lang/en_us.json")) {
			// A resource pack's own translation wins.
			Language.loadFromJson(in, text::putIfAbsent);
		} catch (IOException e) {
			BlockSpeedRunClient.LOGGER.error("Couldn't read the mod's text", e);
		}
		return text;
	}
}
