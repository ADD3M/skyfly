package skyfly.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import skyfly.SkyFly;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** The HUD darkens the screen by this timer. The game's own sleep checks do not go through it. */
	@Inject(method = "getSleepTimer", at = @At("RETURN"), cancellable = true)
	private void skyfly$clearSleepOverlay(CallbackInfoReturnable<Integer> cir) {
		if ((Object) this == Minecraft.getInstance().player) {
			cir.setReturnValue(SkyFly.filterSleepTimer(cir.getReturnValueI()));
		}
	}
}
