package dev.cushionsfixed.client.mixin;

import dev.cushionsfixed.CushionAccess;
import net.minecraft.client.renderer.entity.CushionRenderer;
import net.minecraft.client.renderer.entity.state.CushionRenderState;
import net.minecraft.world.entity.decoration.Cushion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CushionRenderer.class)
public abstract class CushionRendererMixin {
	@Unique
	private static final int FULL_BRIGHT_LIGHT_COORDS = 0x00F000F0;

	/**
	 * Bonus: Glowing cushions render at full brightness (emissive OLED display pixels) regardless of ambient shadow.
	 */
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/decoration/Cushion;Lnet/minecraft/client/renderer/entity/state/CushionRenderState;F)V",
			at = @At("TAIL")
	)
	private void cushionsfixed$applyFullBright(
			Cushion entity,
			CushionRenderState state,
			float partialTick,
			CallbackInfo ci
	) {
		if (entity instanceof CushionAccess access && access.cushionsfixed$isGlowing()) {
			state.lightCoords = FULL_BRIGHT_LIGHT_COORDS;
		}
	}
}
