package skyfly.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ClockTimeMarker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import skyfly.SkyFly;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	/** The only clock change in this method is the skip after sleeping. */
	@ModifyArg(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/clock/ServerClockManager$MoveResult;"))
	private ResourceKey<ClockTimeMarker> skyfly$pickWakeUpTime(ResourceKey<ClockTimeMarker> marker) {
		return SkyFly.wakeUpMarker(marker);
	}
}
