package dev.cushionsfixed;

/**
 * Computes fall damage mitigation and soft bounce velocity when landing on cushions.
 *
 * <ul>
 *   <li>1 cushion: 50% fall damage reduction (multiplier 0.5)</li>
 *   <li>2 cushions: 75% fall damage reduction (multiplier 0.25)</li>
 *   <li>3 cushions: 90% fall damage reduction (multiplier 0.1)</li>
 *   <li>4+ cushions: 100% fall damage immunity (multiplier 0.0)</li>
 * </ul>
 */
public final class CushionFallHelper {
	private CushionFallHelper() {
	}

	public static float damageMultiplierForCount(int cushionCount) {
		if (cushionCount <= 0) {
			return 1.0F;
		}
		return switch (cushionCount) {
			case 1 -> 0.5F;
			case 2 -> 0.25F;
			case 3 -> 0.1F;
			default -> 0.0F;
		};
	}

	/**
	 * Returns upward bounce Y velocity when landing from a fall onto cushions (0 when sneaking or fall too small).
	 */
	public static double bounceVelocity(int cushionCount, double fallDistance, boolean suppressingBounce) {
		if (suppressingBounce || cushionCount < 2 || fallDistance < 3.0) {
			return 0.0;
		}
		double base = Math.min(0.65, 0.22 + 0.05 * Math.min(cushionCount, 4) + Math.sqrt(fallDistance) * 0.06);
		return base;
	}
}
