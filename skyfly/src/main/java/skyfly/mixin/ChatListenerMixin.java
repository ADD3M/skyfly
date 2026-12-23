package skyfly.mixin;

import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import skyfly.SkyFly;

@Mixin(ChatListener.class)
abstract class ChatListenerMixin {
	@Inject(method = "handleOverlay", at = @At("HEAD"))
	private void skyfly$onOverlayMessage(Component message, CallbackInfo ci) {
		SkyFly.onOverlayMessage(message);
	}
}
