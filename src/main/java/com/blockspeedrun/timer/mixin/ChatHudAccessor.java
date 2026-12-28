package com.blockspeedrun.timer.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** What the chat shows, to find what is under the mouse. */
@Mixin(ChatHud.class)
public interface ChatHudAccessor {
	@Accessor("visibleMessages")
	List<?> blockspeedrun$visibleMessages();

	@Accessor("scrolledLines")
	int blockspeedrun$scrolledLines();
}
