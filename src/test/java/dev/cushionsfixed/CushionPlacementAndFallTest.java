package dev.cushionsfixed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CushionPlacementAndFallTest {
	@Test
	void sideFaceSnapsToQuarterBlockIncrements() {
		assertEquals(64.00, CushionPlacement.snapSideHeight(64, 64.00, false), 1e-9);
		assertEquals(64.00, CushionPlacement.snapSideHeight(64, 64.24, false), 1e-9);
		assertEquals(64.25, CushionPlacement.snapSideHeight(64, 64.25, false), 1e-9);
		assertEquals(64.25, CushionPlacement.snapSideHeight(64, 64.49, false), 1e-9);
		assertEquals(64.50, CushionPlacement.snapSideHeight(64, 64.50, false), 1e-9);
		assertEquals(64.50, CushionPlacement.snapSideHeight(64, 64.74, false), 1e-9);
		assertEquals(64.75, CushionPlacement.snapSideHeight(64, 64.75, false), 1e-9);
		// Exact top edge of the side face stays inside block 64 at 64.75
		assertEquals(64.75, CushionPlacement.snapSideHeight(64, 65.00, false), 1e-9);
	}

	@Test
	void sneakingSideFaceSnapsToEighthBlockIncrements() {
		for (int i = 0; i < 8; i++) {
			double expected = 64.0 + i * 0.125;
			assertEquals(expected, CushionPlacement.snapSideHeight(64, expected + 0.05, true), 1e-9);
		}
		assertEquals(64.875, CushionPlacement.snapSideHeight(64, 65.0, true), 1e-9);
	}

	@Test
	void pistonGridSnapEliminatesOvershootDrift() {
		// Positive coords with +0.01 / -0.01 piston overshoot
		assertEquals(new Vec3(2.5, 64.0, 0.5), CushionPlacement.snapToGrid(new Vec3(2.51, 64.01, 0.49)));
		assertEquals(new Vec3(2.5, 64.25, 0.5), CushionPlacement.snapToGrid(new Vec3(2.49, 64.26, 0.51)));
		// Negative coords
		assertEquals(new Vec3(-1.5, -10.5, -3.5), CushionPlacement.snapToGrid(new Vec3(-1.51, -10.49, -3.49)));
		assertEquals(new Vec3(-1.5, 64.125, -3.5), CushionPlacement.snapToGrid(new Vec3(-1.49, 64.13, -3.51)));
	}

	@Test
	void fallDamageMitigationScalesWithStackDepth() {
		assertEquals(1.0F, CushionFallHelper.damageMultiplierForCount(0));
		assertEquals(0.5F, CushionFallHelper.damageMultiplierForCount(1));
		assertEquals(0.25F, CushionFallHelper.damageMultiplierForCount(2));
		assertEquals(0.1F, CushionFallHelper.damageMultiplierForCount(3));
		assertEquals(0.0F, CushionFallHelper.damageMultiplierForCount(4));
		assertEquals(0.0F, CushionFallHelper.damageMultiplierForCount(8));
	}

	@Test
	void bounceRequiresStackAndNonSneaking() {
		assertEquals(0.0, CushionFallHelper.bounceVelocity(1, 10.0, false));
		assertEquals(0.0, CushionFallHelper.bounceVelocity(4, 2.0, false));
		assertEquals(0.0, CushionFallHelper.bounceVelocity(4, 10.0, true));
		double bounce = CushionFallHelper.bounceVelocity(4, 10.0, false);
		assertEquals(true, bounce > 0.3 && bounce <= 0.65);
	}
}
