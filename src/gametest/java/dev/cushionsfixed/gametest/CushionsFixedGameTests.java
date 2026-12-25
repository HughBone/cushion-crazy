package dev.cushionsfixed.gametest;

import dev.cushionsfixed.CushionAccess;
import dev.cushionsfixed.CushionRedstone;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class CushionsFixedGameTests {

	private static Cushion spawnCushionAt(GameTestHelper helper, Vec3 relativePos, DyeColor color) {
		ServerLevel level = helper.getLevel();
		Vec3 abs = helper.absoluteVec(relativePos);
		Cushion cushion = EntityTypes.CUSHION.create(level, EntitySpawnReason.COMMAND);
		if (cushion == null) {
			throw new AssertionError("Failed to create Cushion");
		}
		cushion.setColor(color);
		cushion.snapTo(abs, 0.0F, 0.0F);
		level.addFreshEntity(cushion);
		return cushion;
	}

	private static final int[] SHOVELS_FOR_SIGNAL = {
			0, 1, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24, 26, 27
	};

	private static void setBarrelSignal(GameTestHelper helper, BlockPos barrelRel, int signal) {
		BarrelBlockEntity barrel = helper.getBlockEntity(barrelRel, BarrelBlockEntity.class);
		barrel.clearContent();
		int count = SHOVELS_FOR_SIGNAL[signal];
		for (int i = 0; i < count; i++) {
			barrel.setItem(i, new ItemStack(Items.WOODEN_SHOVEL));
		}
		barrel.setChanged();
	}

	/**
	 * Feature 1a: Applying a redstone pulse of level 1..15 changes the cushion to 15 unique colors,
	 * and removing the signal preserves (latches) that color.
	 */
	@GameTest(maxTicks = 200)
	public void redstoneSignalChangesAllFifteenColorsAndLatches(GameTestHelper helper) {
		// Real display pixel driver: Barrel at (1,2,3) -> Comparator at (2,2,3) -> Stone at (3,2,3) -> Cushion at (3,3,3)
		for (int x = 1; x <= 4; x++) {
			helper.setBlock(x, 1, 3, Blocks.STONE);
		}
		BlockPos barrelRel = new BlockPos(1, 2, 3);
		helper.setBlock(barrelRel, Blocks.BARREL);
		helper.setBlock(2, 2, 3, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
		helper.setBlock(3, 2, 3, Blocks.STONE);
		Cushion cushion = spawnCushionAt(helper, new Vec3(3.5, 3.0, 3.5), DyeColor.BROWN);

		// Pulse signals 1..15 one by one, turning signal off between pulses to verify latching!
		for (int s = 1; s <= 15; s++) {
			final int signal = s;
			int baseTick = (s - 1) * 10 + 1;
			helper.runAfterDelay(baseTick, () -> setBarrelSignal(helper, barrelRel, signal));
			helper.runAfterDelay(baseTick + 4, () -> {
				DyeColor expected = CushionRedstone.colorForSignal(signal);
				helper.assertValueEqual(cushion.getColor(), expected, "Color on pulse " + signal);
				// Turn signal off -> cushion must LATCH the color
				setBarrelSignal(helper, barrelRel, 0);
			});
			helper.runAfterDelay(baseTick + 9, () -> {
				DyeColor expected = CushionRedstone.colorForSignal(signal);
				helper.assertValueEqual(cushion.getColor(), expected, "Latched color after signal " + signal + " turned off");
				if (signal == 15) {
					helper.succeed();
				}
			});
		}
	}

	/**
	 * Feature 1a (display density): Strong-powering one supporting block only changes the cushion above it,
	 * with zero crosstalk to an adjacent cushion pixel.
	 */
	@GameTest(maxTicks = 40)
	public void redstonePixelGridHasNoCrosstalk(GameTestHelper helper) {
		// Two adjacent display pixels on stone blocks at (3,2,3) and (4,2,3)
		helper.setBlock(3, 1, 1, Blocks.STONE);
		helper.setBlock(3, 1, 2, Blocks.STONE);
		helper.setBlock(3, 2, 3, Blocks.STONE);
		helper.setBlock(4, 2, 3, Blocks.STONE);
		Cushion pixelA = spawnCushionAt(helper, new Vec3(3.5, 3.0, 3.5), DyeColor.WHITE);
		Cushion pixelB = spawnCushionAt(helper, new Vec3(4.5, 3.0, 3.5), DyeColor.WHITE);

		// Drive ONLY pixelA's supporting block with signal 5 (RED) via Barrel -> Comparator pointing SOUTH into (3,2,3)
		BlockPos barrelRel = new BlockPos(3, 2, 1);
		helper.setBlock(barrelRel, Blocks.BARREL);
		helper.setBlock(3, 2, 2, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.NORTH));
		setBarrelSignal(helper, barrelRel, 5);

		helper.runAfterDelay(6, () -> {
			helper.assertValueEqual(pixelA.getColor(), DyeColor.RED, "Pixel A should turn RED (signal 5)");
			helper.assertValueEqual(pixelB.getColor(), DyeColor.WHITE, "Adjacent Pixel B should remain WHITE (no crosstalk)");
			helper.succeed();
		});
	}

	/**
	 * Feature 1b: Right-clicking a cushion with dye changes its color and consumes 1 dye in survival.
	 */
	@GameTest(maxTicks = 20)
	public void rightClickWithDyeRecolorsAndConsumesDye(GameTestHelper helper) {
		helper.setBlock(3, 1, 3, Blocks.STONE);
		Cushion cushion = spawnCushionAt(helper, new Vec3(3.5, 2.0, 3.5), DyeColor.WHITE);

		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack dyeStack = new ItemStack(Items.DYE.pick(DyeColor.CYAN), 3);
		player.setItemInHand(InteractionHand.MAIN_HAND, dyeStack);

		InteractionResult result = cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		helper.assertTrue(result.consumesAction(), "Dye interaction should succeed");
		helper.assertValueEqual(cushion.getColor(), DyeColor.CYAN, "Cushion color after dyeing");
		helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "Dye stack should decrement by 1");
		helper.succeed();
	}

	/**
	 * Feature 2: Overhauled intuitive placement — 4 cushions stacked in one block with zero snow layers,
	 * side-face quarter-height and sneak eighth-height snapping, and underside placement.
	 */
	@GameTest(maxTicks = 20)
	public void overhauledPlacementStacksFourInOneBlockAndSupportsAllFaces(GameTestHelper helper) {
		BlockPos baseRel = new BlockPos(3, 1, 3);
		BlockPos baseAbs = helper.absolutePos(baseRel);
		helper.setBlock(baseRel, Blocks.STONE);

		Player player = helper.makeMockPlayer(GameType.CREATIVE);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CUSHION.pick(DyeColor.RED), 16));

		// 1. Place first cushion on TOP of stone block -> y = base + 1.00
		BlockHitResult hitTop = new BlockHitResult(
				new Vec3(baseAbs.getX() + 0.5, baseAbs.getY() + 1.0, baseAbs.getZ() + 0.5),
				Direction.UP,
				baseAbs,
				false
		);
		InteractionResult r1 = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hitTop));
		helper.assertTrue(r1.consumesAction(), "1st cushion placement on UP face");

		List<Cushion> col = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(baseAbs.above()));
		helper.assertValueEqual(col.size(), 1, "1 cushion in block");
		Cushion c1 = col.getFirst();
		helper.assertValueEqual(c1.getY(), (double) baseAbs.getY() + 1.0, "1st cushion Y");

		// 2. Right-click cushion 1 directly with a Blue cushion -> stacks at +0.25!
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CUSHION.pick(DyeColor.BLUE), 16));
		InteractionResult r2 = c1.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		helper.assertTrue(r2.consumesAction(), "2nd cushion stacked directly on cushion 1");

		// 3. Click UP face of stone again -> auto-stacks at +0.50!
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CUSHION.pick(DyeColor.YELLOW), 16));
		InteractionResult r3 = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hitTop));
		helper.assertTrue(r3.consumesAction(), "3rd cushion auto-stacked via UP face");

		// 4. Click cushion 1 again -> climbs stack to +0.75!
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CUSHION.pick(DyeColor.LIME), 16));
		InteractionResult r4 = c1.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		helper.assertTrue(r4.consumesAction(), "4th cushion stacked to fill full 1-block height");

		List<Cushion> stack = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(baseAbs.above()));
		helper.assertValueEqual(stack.size(), 4, "Exactly 4 cushions stacked in 1 block with zero snow layers");

		// 5. Side face placement (EAST of wall block at (3,3,3)) -> quarter-block snapping
		BlockPos wallRel = new BlockPos(3, 3, 3);
		BlockPos wallAbs = helper.absolutePos(wallRel);
		helper.setBlock(wallRel, Blocks.STONE);
		BlockHitResult hitEast = new BlockHitResult(
				new Vec3(wallAbs.getX() + 1.0, wallAbs.getY() + 0.62, wallAbs.getZ() + 0.5),
				Direction.EAST,
				wallAbs,
				false
		);
		InteractionResult rSide = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hitEast));
		helper.assertTrue(rSide.consumesAction(), "Side-face cushion placement");
		List<Cushion> eastCushions = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(wallAbs.east()));
		helper.assertValueEqual(eastCushions.size(), 1, "Side-face cushion spawned in adjacent block");
		helper.assertValueEqual(eastCushions.getFirst().getY(), wallAbs.getY() + 0.50, "Quarter-height snap to 0.50");

		// 6. Sneak + Side face placement (WEST of wall) -> eighth-block snapping
		player.setShiftKeyDown(true);
		BlockHitResult hitWest = new BlockHitResult(
				new Vec3(wallAbs.getX(), wallAbs.getY() + 0.15, wallAbs.getZ() + 0.5),
				Direction.WEST,
				wallAbs,
				false
		);
		InteractionResult rSneakSide = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hitWest));
		helper.assertTrue(rSneakSide.consumesAction(), "Sneak side-face placement");
		List<Cushion> westCushions = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(wallAbs.west()));
		helper.assertValueEqual(westCushions.size(), 1, "Sneak side-face cushion spawned");
		helper.assertValueEqual(westCushions.getFirst().getY(), wallAbs.getY() + 0.125, "Eighth-height snap to 0.125");
		player.setShiftKeyDown(false);

		// 7. Bottom face placement (DOWN of ceiling block at (5,4,3)) -> y - 0.25
		BlockPos ceilRel = new BlockPos(5, 4, 3);
		BlockPos ceilAbs = helper.absolutePos(ceilRel);
		helper.setBlock(ceilRel, Blocks.STONE);
		BlockHitResult hitDown = new BlockHitResult(
				new Vec3(ceilAbs.getX() + 0.5, ceilAbs.getY(), ceilAbs.getZ() + 0.5),
				Direction.DOWN,
				ceilAbs,
				false
		);
		InteractionResult rDown = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hitDown));
		helper.assertTrue(rDown.consumesAction(), "Underside cushion placement");
		List<Cushion> underCushions = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(ceilAbs.below()));
		helper.assertValueEqual(underCushions.size(), 1, "Underside cushion spawned");
		helper.assertValueEqual(underCushions.getFirst().getY(), ceilAbs.getY() - 0.25, "Underside Y flush at -0.25");

		helper.succeed();
	}

	/**
	 * Feature 3: Cushions never pop off when their supporting block is broken or when a solid block is placed on them,
	 * surviving well past the 100-tick vanilla BlockAttachedEntity survival check.
	 */
	@GameTest(maxTicks = 130)
	public void cushionNeverPopsOffWhenSupportBrokenOrSuffocated(GameTestHelper helper) {
		helper.setBlock(2, 2, 3, Blocks.STONE);
		Cushion floating = spawnCushionAt(helper, new Vec3(2.5, 3.0, 3.5), DyeColor.ORANGE);

		helper.setBlock(5, 2, 3, Blocks.STONE);
		Cushion buried = spawnCushionAt(helper, new Vec3(5.5, 3.0, 3.5), DyeColor.PURPLE);

		// Break support under `floating` and place solid stone directly over `buried`
		helper.runAfterDelay(2, () -> {
			helper.setBlock(2, 2, 3, Blocks.AIR);
			helper.setBlock(5, 3, 3, Blocks.STONE);
		});

		// Check after 115 ticks (> 100-tick BlockAttachedEntity.CHECK_INTERVAL)
		helper.runAfterDelay(115, () -> {
			helper.assertTrue(floating.isAlive() && !floating.isRemoved(), "Floating cushion must survive without support");
			helper.assertTrue(buried.isAlive() && !buried.isRemoved(), "Cushion inside block must not pop off");
			helper.succeed();
		});
	}

	/**
	 * Feature 4: Pistons push cushions horizontally and vertically without popping them off,
	 * snapping cleanly to exact grid coordinates with zero drift.
	 */
	@GameTest(maxTicks = 40)
	public void pistonPushesCushionHorizontallyAndVerticallyWithZeroDrift(GameTestHelper helper) {
		// Horizontal push: piston at (1,2,3) facing EAST pushes cushion at (2,2,3) -> (3,2,3)
		helper.setBlock(1, 2, 3, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		Cushion horiz = spawnCushionAt(helper, new Vec3(2.5, 2.0, 3.5), DyeColor.RED);

		// Vertical push: piston at (5,1,3) facing UP pushes cushion at (5,2,3) -> (5,3,3)
		helper.setBlock(5, 1, 3, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.UP));
		Cushion vert = spawnCushionAt(helper, new Vec3(5.5, 2.0, 3.5), DyeColor.BLUE);

		// Power both pistons
		helper.runAfterDelay(2, () -> {
			helper.setBlock(1, 3, 3, Blocks.REDSTONE_BLOCK);
			helper.setBlock(6, 1, 3, Blocks.REDSTONE_BLOCK);
		});

		helper.runAfterDelay(10, () -> {
			helper.assertTrue(horiz.isAlive(), "Horizontally pushed cushion must stay alive");
			helper.assertTrue(vert.isAlive(), "Vertically pushed cushion must stay alive");

			Vec3 expectedHoriz = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
			Vec3 expectedVert = helper.absoluteVec(new Vec3(5.5, 3.0, 3.5));

			helper.assertTrue(
					horiz.position().distanceTo(expectedHoriz) < 1e-4,
					"Horizontal cushion should snap to " + expectedHoriz + " but was " + horiz.position()
			);
			helper.assertTrue(
					vert.position().distanceTo(expectedVert) < 1e-4,
					"Vertical cushion should snap to " + expectedVert + " but was " + vert.position()
			);
			helper.succeed();
		});
	}

	/**
	 * Feature 4 (Chain Push + Passenger): Pushing a row of 3 cushions chain-pushes all 3 cleanly,
	 * and a mob seated on the cushion stays seated while moving!
	 */
	@GameTest(maxTicks = 40)
	public void pistonChainPushesRowOfCushionsAndMovesPassenger(GameTestHelper helper) {
		helper.setBlock(1, 2, 3, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		Cushion c1 = spawnCushionAt(helper, new Vec3(2.5, 2.0, 3.5), DyeColor.RED);
		Cushion c2 = spawnCushionAt(helper, new Vec3(3.5, 2.0, 3.5), DyeColor.YELLOW);
		Cushion c3 = spawnCushionAt(helper, new Vec3(4.5, 2.0, 3.5), DyeColor.LIME);

		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(2.5, 2.0, 3.5));
		pig.startRiding(c1, true, true);

		helper.runAfterDelay(2, () -> helper.setBlock(1, 3, 3, Blocks.REDSTONE_BLOCK));

		helper.runAfterDelay(10, () -> {
			helper.assertTrue(c1.isAlive() && c2.isAlive() && c3.isAlive(), "All 3 chain-pushed cushions survive");
			helper.assertTrue(c1.position().distanceTo(helper.absoluteVec(new Vec3(3.5, 2.0, 3.5))) < 1e-4, "c1 moved +1X");
			helper.assertTrue(c2.position().distanceTo(helper.absoluteVec(new Vec3(4.5, 2.0, 3.5))) < 1e-4, "c2 chain-pushed +1X");
			helper.assertTrue(c3.position().distanceTo(helper.absoluteVec(new Vec3(5.5, 2.0, 3.5))) < 1e-4, "c3 chain-pushed +1X");
			helper.assertTrue(pig.getVehicle() == c1, "Seated passenger stays riding cushion during piston push");
			helper.succeed();
		});
	}

	/**
	 * Feature 4 (Sticky Piston + Honey Block): Sticky pistons can both push and pull cushions,
	 * and honey blocks carry cushions resting on top of them horizontally.
	 */
	@GameTest(maxTicks = 50)
	public void stickyPistonPullsCushionAndHoneyBlockCarriesCushion(GameTestHelper helper) {
		// 1. Sticky piston at (1,2,2) facing EAST pushes cushion at (2,2,2) -> (3,2,2), then retracts -> pulls back to (2,2,2)
		helper.setBlock(1, 2, 2, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		Cushion stickyCushion = spawnCushionAt(helper, new Vec3(2.5, 2.0, 2.5), DyeColor.MAGENTA);

		// 2. Regular piston at (1,2,5) pushes Honey Block at (2,2,5) -> (3,2,5) with cushion on top at (2,3,5) -> (3,3,5)
		helper.setBlock(1, 2, 5, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
		helper.setBlock(2, 2, 5, Blocks.HONEY_BLOCK);
		Cushion honeyCushion = spawnCushionAt(helper, new Vec3(2.5, 3.0, 5.5), DyeColor.YELLOW);

		// Extend both
		helper.runAfterDelay(2, () -> {
			helper.setBlock(1, 3, 2, Blocks.REDSTONE_BLOCK);
			helper.setBlock(1, 3, 5, Blocks.REDSTONE_BLOCK);
		});

		// Verify extended positions, then retract sticky piston
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(
					stickyCushion.position().distanceTo(helper.absoluteVec(new Vec3(3.5, 2.0, 2.5))) < 1e-4,
					"Sticky piston extended cushion to (3.5, 2.0, 2.5), got " + stickyCushion.position()
			);
			helper.assertTrue(
					honeyCushion.position().distanceTo(helper.absoluteVec(new Vec3(3.5, 3.0, 5.5))) < 1e-4,
					"Honey block carried cushion to (3.5, 3.0, 5.5), got " + honeyCushion.position()
			);
			// Retract sticky piston
			helper.setBlock(1, 3, 2, Blocks.AIR);
		});

		// Verify sticky piston pulled cushion back to (2.5, 2.0, 2.5)
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(stickyCushion.isAlive(), "Pulled cushion stays alive");
			helper.assertTrue(
					stickyCushion.position().distanceTo(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5))) < 1e-4,
					"Sticky piston should pull cushion back to (2.5, 2.0, 2.5), got " + stickyCushion.position()
			);
			helper.succeed();
		});
	}

	/**
	 * Bonus: Comparators read cushion color as signal strength 1..15 (directly and through a solid block).
	 */
	@GameTest(maxTicks = 40)
	public void comparatorReadsCushionColorDirectlyAndThroughBlock(GameTestHelper helper) {
		for (int x = 1; x <= 6; x++) {
			helper.setBlock(x, 1, 2, Blocks.STONE);
			helper.setBlock(x, 1, 5, Blocks.STONE);
		}
		// Direct: Cushion at (2,2,2), Comparator at (3,2,2) facing WEST (reading WEST -> outputting EAST to wire at (4,2,2))
		Cushion directCushion = spawnCushionAt(helper, new Vec3(2.5, 2.0, 2.5), DyeColor.RED); // signal 5
		helper.setBlock(3, 2, 2, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
		helper.setBlock(4, 2, 2, Blocks.REDSTONE_WIRE);

		// Through solid block: Cushion at (2,2,5), Stone at (3,2,5), Comparator at (4,2,5) facing WEST, wire at (5,2,5)
		Cushion wallCushion = spawnCushionAt(helper, new Vec3(2.5, 2.0, 5.5), DyeColor.BLUE); // signal 12
		helper.setBlock(3, 2, 5, Blocks.STONE);
		helper.setBlock(4, 2, 5, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
		helper.setBlock(5, 2, 5, Blocks.REDSTONE_WIRE);

		// Trigger initial comparator check by updating color
		helper.runAfterDelay(2, () -> {
			CushionRedstone.notifyComparators(helper.getLevel(), directCushion.blockPosition());
			CushionRedstone.notifyComparators(helper.getLevel(), wallCushion.blockPosition());
		});

		helper.runAfterDelay(8, () -> {
			int directPower = helper.getBlockState(new BlockPos(4, 2, 2)).getValue(BlockStateProperties.POWER);
			int wallPower = helper.getBlockState(new BlockPos(5, 2, 5)).getValue(BlockStateProperties.POWER);
			helper.assertValueEqual(directPower, 5, "Direct comparator output for RED cushion");
			helper.assertValueEqual(wallPower, 12, "Through-block comparator output for BLUE cushion");

			// Re-dye direct cushion to PINK (signal 15) and verify comparator updates!
			directCushion.setColor(DyeColor.PINK);
		});

		helper.runAfterDelay(16, () -> {
			int updatedPower = helper.getBlockState(new BlockPos(4, 2, 2)).getValue(BlockStateProperties.POWER);
			helper.assertValueEqual(updatedPower, 15, "Updated comparator output after recoloring to PINK");
			helper.succeed();
		});
	}

	/**
	 * Bonus: Glow Ink Sac enables backlit OLED mode, Brush removes glow, Sneak+Empty Hand rotates 90°,
	 * and right-clicking while leading a mob seats that mob onto the cushion.
	 */
	@GameTest(maxTicks = 20)
	public void glowInkSacBrushRotateAndSeatLeashedMob(GameTestHelper helper) {
		Cushion cushion = spawnCushionAt(helper, new Vec3(3.5, 2.0, 3.5), DyeColor.WHITE);
		CushionAccess access = (CushionAccess) cushion;
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setPos(cushion.getX(), cushion.getY(), cushion.getZ() + 1.0);

		// 1. Glow Ink Sac enables glowing & consumes 1
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOW_INK_SAC, 2));
		helper.assertTrue(cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Glow ink sac interact");
		helper.assertTrue(access.cushionsfixed$isGlowing(), "Cushion should now glow");
		helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Glow ink sac consumed");

		// 2. Brush clears glowing
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
		helper.assertTrue(cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Brush interact");
		helper.assertTrue(!access.cushionsfixed$isGlowing(), "Brush should remove glow");

		// 3. Sneak + empty hand rotates 90° clockwise
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setShiftKeyDown(true);
		float beforeRot = cushion.getYRot();
		helper.assertTrue(cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Rotate interact");
		helper.assertValueEqual(cushion.getYRot(), (beforeRot + 90.0F) % 360.0F, "Cushion rotated 90 degrees");
		player.setShiftKeyDown(false);

		// 4. Right-click while leading a mob seats the mob
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 2.0, 4.5));
		pig.setLeashedTo(player, false);
		helper.assertTrue(cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Seat leashed pig");
		helper.assertTrue(pig.getVehicle() == cushion, "Leashed pig should now sit on cushion");
		helper.assertTrue(!pig.isLeashed(), "Pig leash should detach upon seating");

		// 5. Sneak + empty hand on occupied cushion dismounts the mob
		player.setShiftKeyDown(true);
		helper.assertTrue(cushion.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "Dismount mob");
		helper.assertTrue(pig.getVehicle() == null, "Pig should be dismounted");

		helper.succeed();
	}

	/**
	 * Bonus: Cushions absorb fall damage (50% for 1 cushion, 100% immunity for 4 stacked cushions),
	 * and Dispensers can place/stack cushions and dye them.
	 */
	@GameTest(maxTicks = 40)
	public void cushionStackAbsorbsFallDamageAndDispenserWorks(GameTestHelper helper) {
		// Fall damage comparison: Sheep on 1 cushion vs Sheep on 4 stacked cushions
		helper.setBlock(2, 1, 2, Blocks.STONE);
		helper.setBlock(5, 1, 2, Blocks.STONE);
		spawnCushionAt(helper, new Vec3(2.5, 2.0, 2.5), DyeColor.WHITE);
		for (int i = 0; i < 4; i++) {
			spawnCushionAt(helper, new Vec3(5.5, 2.0 + i * 0.25, 2.5), DyeColor.LIME);
		}
		Sheep sheepOne = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, new Vec3(2.5, 2.0, 2.5));
		Sheep sheepFour = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, new Vec3(5.5, 2.75, 2.5));

		float hpBeforeOne = sheepOne.getHealth();
		float hpBeforeFour = sheepFour.getHealth();
		// Fall distance 9.0 -> normally 6 damage; 1 cushion -> 3 damage (50%); 4 cushions -> 0 damage (100% immunity!)
		sheepOne.causeFallDamage(9.0, 1.0F, helper.getLevel().damageSources().fall());
		sheepFour.causeFallDamage(9.0, 1.0F, helper.getLevel().damageSources().fall());

		helper.assertValueEqual(hpBeforeOne - sheepOne.getHealth(), 3.0F, "1 cushion absorbs 50% fall damage");
		helper.assertValueEqual(sheepFour.getHealth(), hpBeforeFour, "4 stacked cushions grant 100% fall damage immunity");

		// Dispenser placing + stacking + dyeing cushions
		BlockPos dispRel = new BlockPos(2, 2, 5);
		BlockPos targetRel = new BlockPos(3, 2, 5);
		helper.setBlock(dispRel, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
		DispenserBlockEntity disp = helper.getBlockEntity(dispRel, DispenserBlockEntity.class);
		disp.setItem(0, new ItemStack(Items.CUSHION.pick(DyeColor.WHITE), 1));

		// Fire dispenser 1st time -> places white cushion
		helper.runAfterDelay(2, () -> helper.setBlock(2, 3, 5, Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(6, () -> {
			helper.setBlock(2, 3, 5, Blocks.AIR);
			disp.setItem(0, new ItemStack(Items.CUSHION.pick(DyeColor.WHITE), 1));
		});
		// Fire dispenser 2nd time -> stacks 2nd cushion
		helper.runAfterDelay(10, () -> helper.setBlock(2, 3, 5, Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(14, () -> {
			helper.setBlock(2, 3, 5, Blocks.AIR);
			disp.setItem(0, new ItemStack(Items.DYE.pick(DyeColor.PURPLE), 1));
		});
		// Fire dispenser 3rd time -> dyes both cushions purple!
		helper.runAfterDelay(18, () -> helper.setBlock(2, 3, 5, Blocks.REDSTONE_BLOCK));
		helper.runAfterDelay(24, () -> {
			List<Cushion> dispensed = helper.getLevel().getEntitiesOfClass(Cushion.class, new AABB(helper.absolutePos(targetRel)));
			helper.assertValueEqual(dispensed.size(), 2, "Dispenser placed and stacked 2 cushions");
			for (Cushion c : dispensed) {
				helper.assertValueEqual(c.getColor(), DyeColor.PURPLE, "Dispenser dyed cushions PURPLE");
			}
			helper.succeed();
		});
	}
}
