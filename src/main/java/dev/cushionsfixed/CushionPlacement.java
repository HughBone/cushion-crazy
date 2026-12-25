package dev.cushionsfixed;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PostSpawnProcessor;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Overhauled, intuitive cushion placement and stacking geometry.
 *
 * <ul>
 *   <li>Right-clicking an existing cushion while holding a cushion stacks directly on top (+0.25 blocks).</li>
 *   <li>Clicking the TOP face of a block places on top, and auto-stacks onto any existing cushion column in that cell.</li>
 *   <li>Clicking a SIDE face places in the adjacent block snapped to quarter-block heights (0.00, 0.25, 0.50, 0.75),
 *       or eighth-block heights (0.00, 0.125, ..., 0.875) while sneaking.</li>
 *   <li>Clicking the BOTTOM face places flush against the underside of the block (y - 0.25).</li>
 *   <li>No support block below is required; cushions can float and stack freely without snow layers.</li>
 * </ul>
 */
public final class CushionPlacement {
	public static final double CUSHION_HEIGHT = 0.25;
	public static final double FINE_STEP = 0.125;
	private static final double OVERLAP_EPSILON = 0.005;

	private CushionPlacement() {
	}

	/**
	 * Snaps a click Y coordinate within {@code blockY} to quarter-block (or eighth-block when sneaking) increments.
	 */
	public static double snapSideHeight(int blockY, double clickY, boolean sneaking) {
		double frac = Math.clamp(clickY - blockY, 0.0, 0.9999);
		double step = sneaking ? FINE_STEP : CUSHION_HEIGHT;
		double maxOffset = 1.0 - step;
		double snappedFrac = Math.floor(frac / step) * step;
		if (snappedFrac < 0.0) {
			snappedFrac = 0.0;
		} else if (snappedFrac > maxOffset) {
			snappedFrac = maxOffset;
		}
		return blockY + snappedFrac;
	}

	/**
	 * Computes the target spawn position for placing a cushion against a block face.
	 */
	public static Vec3 computeBlockFaceSpawnPos(
			Level level,
			BlockPos clickedPos,
			Direction clickedFace,
			Vec3 clickLocation,
			boolean sneaking
	) {
		if (clickedFace == Direction.UP) {
			BlockPos targetCol = BlockPos.containing(clickLocation.x, clickLocation.y + 0.001, clickLocation.z);
			// Keep horizontal position centered on the clicked block column
			double baseY = clickLocation.y;
			double stackedY = findAutoStackY(level, clickedPos.getX(), clickedPos.getZ(), baseY);
			return new Vec3(clickedPos.getX() + 0.5, stackedY, clickedPos.getZ() + 0.5);
		}
		if (clickedFace == Direction.DOWN) {
			return new Vec3(clickedPos.getX() + 0.5, clickedPos.getY() - CUSHION_HEIGHT, clickedPos.getZ() + 0.5);
		}
		// Horizontal side face: place in adjacent block at snapped height
		BlockPos adjacent = clickedPos.relative(clickedFace);
		double snappedY = snapSideHeight(clickedPos.getY(), clickLocation.y, sneaking);
		return new Vec3(adjacent.getX() + 0.5, snappedY, adjacent.getZ() + 0.5);
	}

	/**
	 * If a cushion already occupies {@code baseY} in the {@code (blockX, blockZ)} column, climbs up in
	 * {@link #CUSHION_HEIGHT} increments to the top of the contiguous cushion stack.
	 */
	public static double findAutoStackY(Level level, int blockX, int blockZ, double baseY) {
		double candidateY = baseY;
		for (int i = 0; i < 16; i++) {
			AABB candidateBox = EntityTypes.CUSHION.getSpawnAABB(new Vec3(blockX + 0.5, candidateY, blockZ + 0.5));
			List<Cushion> overlapping = level.getEntitiesOfClass(Cushion.class, candidateBox.deflate(OVERLAP_EPSILON));
			if (overlapping.isEmpty()) {
				return candidateY;
			}
			double highestTop = candidateY + CUSHION_HEIGHT;
			for (Cushion c : overlapping) {
				highestTop = Math.max(highestTop, c.getBoundingBox().maxY);
			}
			// Round cleanly to nearest 1/16 to avoid floating-point drift
			candidateY = Math.round(highestTop * 16.0) / 16.0;
		}
		return candidateY;
	}

	/**
	 * Checks whether a cushion can be placed at {@code spawnAABB}: allows floating and stacking,
	 * only rejects overlapping another cushion or being completely buried inside suffocating full blocks.
	 */
	public static boolean canPlaceAt(Level level, AABB spawnAABB) {
		if (isCoveredBySuffocatingBlocks(level, spawnAABB)) {
			return false;
		}
		return level.getEntitiesOfClass(Cushion.class, spawnAABB.deflate(OVERLAP_EPSILON)).isEmpty();
	}

	private static boolean isCoveredBySuffocatingBlocks(Level level, AABB aabb) {
		AABB inner = aabb.deflate(OVERLAP_EPSILON);
		for (BlockPos pos : BlockPos.betweenClosed(inner)) {
			if (!level.getBlockState(pos).isSuffocating(level, pos)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Spawns a cushion from {@code stack} at {@code spawnPos} with {@code yRot}, plays sound, emits game event,
	 * consumes 1 item from {@code stack} (if not creative), and notifies nearby comparators.
	 */
	@Nullable
	public static Cushion spawnCushion(
			ServerLevel serverLevel,
			ItemStack stack,
			@Nullable LivingEntity placer,
			Vec3 spawnPos,
			float yRot
	) {
		AABB spawnAABB = EntityTypes.CUSHION.getSpawnAABB(spawnPos);
		if (!canPlaceAt(serverLevel, spawnAABB)) {
			return null;
		}
		BlockPos blockPos = BlockPos.containing(spawnPos);
		PostSpawnProcessor<Cushion> config = EntityType.createDefaultStackConfig(serverLevel, stack, placer);
		Cushion cushion = EntityTypes.CUSHION.create(
				serverLevel,
				config,
				blockPos,
				EntitySpawnReason.SPAWN_ITEM_USE,
				true,
				true
		);
		if (cushion == null) {
			return null;
		}
		float snappedRot = Direction.fromYRot(yRot).toYRot();
		cushion.snapTo(spawnPos, snappedRot, 0.0F);
		serverLevel.addFreshEntity(cushion);
		cushion.destroyIfInFire(serverLevel);
		serverLevel.playSound(
				null,
				cushion.getX(),
				cushion.getY(),
				cushion.getZ(),
				SoundEvents.CUSHION_PLACE,
				SoundSource.BLOCKS,
				0.75F,
				0.8F
		);
		cushion.gameEvent(GameEvent.ENTITY_PLACE, placer);
		stack.consume(1, placer);
		CushionRedstone.notifyComparators(serverLevel, cushion.blockPosition());
		return cushion;
	}

	/**
	 * Snaps horizontal coordinates to block centers (x.5, z.5) and vertical Y to nearest 1/16 block
	 * so piston pushes never accumulate floating-point or +0.01 overshoot drift.
	 */
	public static Vec3 snapToGrid(Vec3 pos) {
		double snappedX = Math.round(pos.x - 0.5) + 0.5;
		double snappedY = Math.round(pos.y * 16.0) / 16.0;
		double snappedZ = Math.round(pos.z - 0.5) + 0.5;
		return new Vec3(snappedX, snappedY, snappedZ);
	}
}
