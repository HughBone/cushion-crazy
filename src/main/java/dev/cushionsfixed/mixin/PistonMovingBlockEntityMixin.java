package dev.cushionsfixed.mixin;

import dev.cushionsfixed.CushionAccess;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonMovingBlockEntityMixin {
	@Shadow
	private float progress;

	/**
	 * Feature 4 (Honey Blocks): Cushions don't run gravity physics so onGround() is always false.
	 * Allow honey blocks moving horizontally to carry cushions resting directly on top of them.
	 */
	@Inject(method = "matchesStickyCritera", at = @At("HEAD"), cancellable = true)
	private static void cushionsfixed$allowCushionOnHoneyBlock(
			AABB stickyBox,
			Entity entity,
			BlockPos pos,
			CallbackInfoReturnable<Boolean> cir
	) {
		if (entity instanceof Cushion) {
			boolean matches = entity.getPistonPushReaction() == PushReaction.PUSH_PULL
					&& Math.abs(entity.getY() - stickyBox.minY) <= 0.15
					&& entity.getX() >= stickyBox.minX
					&& entity.getX() <= stickyBox.maxX
					&& entity.getZ() >= stickyBox.minZ
					&& entity.getZ() <= stickyBox.maxZ;
			cir.setReturnValue(matches);
		}
	}

	/**
	 * Feature 4 (Sticky Piston Pulling): When a sticky piston retracts without pulling a block,
	 * pull any cushions directly touching the front of the retracting sticky piston head.
	 */
	@Inject(
			method = "tick",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;moveStuckEntities(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;FLnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;)V",
					shift = At.Shift.AFTER
			)
	)
	private static void cushionsfixed$pullWithStickyPiston(
			Level level,
			BlockPos pos,
			BlockState state,
			PistonMovingBlockEntity be,
			CallbackInfo ci
	) {
		if (!be.isSourcePiston() || be.isExtending() || !be.getMovedState().is(Blocks.STICKY_PISTON)) {
			return;
		}
		Direction pistonFacing = be.getDirection();
		BlockPos headPos = pos.relative(pistonFacing);
		// If the sticky piston is already pulling a solid block into headPos, let the moving block handle entities
		if (level.getBlockEntity(headPos) instanceof PistonMovingBlockEntity) {
			return;
		}
		float currentProgress = ((PistonMovingBlockEntityMixin) (Object) be).progress;
		float nextProgress = Math.min(1.0F, currentProgress + 0.5F);
		double step = nextProgress - currentProgress;
		if (step <= 0.0) {
			return;
		}
		// At currentProgress, the front face of the retracting sticky head is at (1.0 - currentProgress) ahead of headPos,
		// so a cushion attached to its face is inside the box shifted by (1.0 - currentProgress) along pistonFacing from headPos.
		double offset = 1.0 - currentProgress;
		AABB pullBox = new AABB(headPos)
				.move(pistonFacing.getStepX() * offset, pistonFacing.getStepY() * offset, pistonFacing.getStepZ() * offset)
				.deflate(0.05);
		List<Cushion> cushions = level.getEntitiesOfClass(Cushion.class, pullBox);
		if (cushions.isEmpty()) {
			return;
		}
		Direction pullDir = pistonFacing.getOpposite();
		Vec3 delta = new Vec3(pullDir.getStepX() * step, pullDir.getStepY() * step, pullDir.getStepZ() * step);
		for (Cushion cushion : cushions) {
			if (cushion instanceof CushionAccess access) {
				access.cushionsfixed$moveByPiston(delta);
			}
		}
	}
}
