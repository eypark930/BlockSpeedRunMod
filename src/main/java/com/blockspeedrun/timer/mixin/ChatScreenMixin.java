package com.blockspeedrun.timer.mixin;

import com.blockspeedrun.timer.BlockSpeedRunClient;
import com.blockspeedrun.timer.Game;
import com.blockspeedrun.timer.chat.ChatLinks;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ConfirmChatLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.URI;
import java.util.Arrays;

/** Makes the links in the mod's messages work, with their tooltips. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
	/** The link the player is asked about. The screen opens it when they say yes. */
	@Shadow
	private URI field_1073;

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void blockspeedrun$onClick(int mouseX, int mouseY, int button, CallbackInfo ci) {
		ChatLinks.Link link = button == 0 ? ChatLinks.at(client, height, mouseX, mouseY) : null;
		if (link == null || link.click == null) return;
		ci.cancel();
		if (link.click.command != null) {
			BlockSpeedRunClient.onCommand(link.click.command.substring(1));
		} else {
			field_1073 = URI.create(link.click.url);
			// Not "trusted": this version doesn't have the texts for that.
			ConfirmChatLinkScreen confirm = new ConfirmChatLinkScreen(this, link.click.url, 0, false);
			confirm.disableWarning();
			client.setScreen(confirm);
		}
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void blockspeedrun$drawTooltip(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		ChatLinks.Link link = ChatLinks.at(client, height, mouseX, mouseY);
		if (link != null && link.hover != null) Game.drawTooltip(textRenderer, Arrays.asList(link.hover.split("\n")), mouseX, mouseY, width, height);
	}
}
