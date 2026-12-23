package skyfly.mixin;

import java.util.Map;

import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import skyfly.SkyFly;

@Mixin(ClientClockManager.class)
abstract class ClientClockManagerMixin {
	/** Every clock change from the server passes through here, before it reaches the sky. */
	@ModifyVariable(method = "handleUpdates", at = @At("HEAD"), argsOnly = true)
	private Map<Holder<WorldClock>, ClockNetworkState> skyfly$onClockUpdate(
			Map<Holder<WorldClock>, ClockNetworkState> updates, long gameTime) {
		return SkyFly.onClockUpdate((ClientClockManager) (Object) this, gameTime, updates);
	}
}
