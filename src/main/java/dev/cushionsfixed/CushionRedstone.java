package dev.cushionsfixed;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Maps redstone signal strengths 1..15 to 15 distinct cushion colors (grayscale ramp + full spectrum)
 * and provides comparator output reading for cushions.
 *
 * <p>Signal 1..4: Black, Gray, Light Gray, White (4-shade grayscale for dark/bright display pixels).
 * <p>Signal 5..15: Red, Orange, Yellow, Lime, Green, Cyan, Light Blue, Blue, Purple, Magenta, Pink.
 * <p>Brown remains available via manual/dispenser dyeing (16 total colors; comparator outputs 0 for brown).
 */
public final class CushionRedstone {
	private static final DyeColor[] SIGNAL_TO_COLOR = new DyeColor[] {
			null,               // 0: no signal (latch preserves current color)
			DyeColor.BLACK,     // 1
			DyeColor.GRAY,      // 2
			DyeColor.LIGHT_GRAY,// 3
			DyeColor.WHITE,     // 4
			DyeColor.RED,       // 5
			DyeColor.ORANGE,    // 6
			DyeColor.YELLOW,    // 7
			DyeColor.LIME,      // 8
			DyeColor.GREEN,     // 9
			DyeColor.CYAN,      // 10
			DyeColor.LIGHT_BLUE,// 11
			DyeColor.BLUE,      // 12
			DyeColor.PURPLE,    // 13
			DyeColor.MAGENTA,   // 14
			DyeColor.PINK       // 15
	};

	private static final Map<DyeColor, Integer> COLOR_TO_SIGNAL = new EnumMap<>(DyeColor.class);

	static {
		for (int s = 1; s < SIGNAL_TO_COLOR.length; s++) {
			COLOR_TO_SIGNAL.put(SIGNAL_TO_COLOR[s], s);
		}
	}

	private CushionRedstone() {
	}

	/**
	 * Returns the DyeColor mapped to redstone signal strength {@code 1..15}, or {@code null} for {@code 0}.
	 */
	@Nullable
	public static DyeColor colorForSignal(int signal) {
		if (signal < 1 || signal > 15) {
			return null;
		}
		return SIGNAL_TO_COLOR[signal];
	}

	/**
	 * Returns the comparator signal strength {@code 1..15} for a cushion color, or {@code 0} for unmapped colors (Brown).
	 */
	public static int signalForColor(@Nullable DyeColor color) {
		if (color == null) {
			return 0;
		}
		return COLOR_TO_SIGNAL.getOrDefault(color, 0);
	}

	/**
	 * Computes the next latched color given the current color, previous redstone signal, and current redstone signal.
	 * Only changes color on a non-zero signal that differs from {@code previousSignal}, so a pulse latches the color
	 * even after the signal drops back to 0.
	 */
	public static DyeColor applyPulse(DyeColor currentColor, int previousSignal, int currentSignal) {
		int clamped = Math.clamp(currentSignal, 0, 15);
		if (clamped > 0 && clamped != previousSignal) {
			DyeColor next = colorForSignal(clamped);
			if (next != null) {
				return next;
			}
		}
		return currentColor;
	}

	/**
	 * Reads the highest cushion in {@code pos} and returns its comparator signal strength (0..15).
	 */
	public static int getComparatorSignalAt(Level level, BlockPos pos) {
		AABB box = new AABB(pos);
		List<Cushion> cushions = level.getEntitiesOfClass(Cushion.class, box);
		if (cushions.isEmpty()) {
			return 0;
		}
		Cushion top = cushions.getFirst();
		for (int i = 1; i < cushions.size(); i++) {
			Cushion c = cushions.get(i);
			if (c.getY() > top.getY()) {
				top = c;
			}
		}
		return signalForColor(top.getColor());
	}

	/**
	 * Notifies nearby comparators (both directly adjacent and behind a redstone conductor) that a cushion changed.
	 */
	public static void notifyComparators(Level level, BlockPos pos) {
		if (!level.isClientSide()) {
			level.updateNeighbourForOutputSignal(pos, Blocks.AIR);
		}
	}
}
