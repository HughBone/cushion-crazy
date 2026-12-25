package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionPlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CushionItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CushionItem.class)
public abstract class CushionItemMixin {
	@Shadow
	private static UseOnContext recalculateContextForSpecialCollisionShapes(UseOnContext context) {
		throw new AssertionError();
	}

	/**
	 * Feature 2: Overhauled cushion placement on all 6 block faces, with automatic stacking on UP,
	 * quarter-block (and sneak eighth-block) height snapping on side faces, flush underside placement on DOWN,
	 * and no snow-layer or support-block requirement.
	 */
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void cushionsfixed$overhauledUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		UseOnContext effectiveContext = recalculateContextForSpecialCollisionShapes(context);
		Level level = context.getLevel();
		Direction clickedFace = effectiveContext.getClickedFace();
		BlockPos clickedPos = effectiveContext.getClickedPos();
		Player player = context.getPlayer();
		boolean sneaking = player != null && player.isSecondaryUseActive();

		Vec3 spawnPos = CushionPlacement.computeBlockFaceSpawnPos(
				level,
				clickedPos,
				clickedFace,
				effectiveContext.getClickLocation(),
				sneaking
		);
		AABB spawnAABB = EntityTypes.CUSHION.getSpawnAABB(spawnPos);
		if (!CushionPlacement.canPlaceAt(level, spawnAABB)) {
			cir.setReturnValue(InteractionResult.FAIL);
			return;
		}

		if (level instanceof ServerLevel serverLevel) {
			ItemStack stack = context.getItemInHand();
			float yRot = player != null ? player.getYRot() : effectiveContext.getRotation();
			Cushion placed = CushionPlacement.spawnCushion(serverLevel, stack, player, spawnPos, yRot);
			cir.setReturnValue(placed != null ? InteractionResult.SUCCESS : InteractionResult.FAIL);
		} else {
			cir.setReturnValue(InteractionResult.SUCCESS);
		}
	}
}
