package dev.cushionsfixed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

class CushionRedstoneTest {
	@Test
	void signalsOneThroughFifteenMapToFifteenUniqueColors() {
		Set<DyeColor> seen = new HashSet<>();
		assertNull(CushionRedstone.colorForSignal(0));
		assertNull(CushionRedstone.colorForSignal(-1));
		assertNull(CushionRedstone.colorForSignal(16));

		for (int signal = 1; signal <= 15; signal++) {
			DyeColor color = CushionRedstone.colorForSignal(signal);
			assertNotNull(color, "Signal " + signal + " should map to a DyeColor");
			assertTrue(seen.add(color), "Duplicate color for signal " + signal + ": " + color);
			assertEquals(signal, CushionRedstone.signalForColor(color), "Comparator round-trip mismatch for " + color);
		}
		assertEquals(15, seen.size());
		assertEquals(0, CushionRedstone.signalForColor(DyeColor.BROWN));
		assertEquals(0, CushionRedstone.signalForColor(null));
	}

	@Test
	void pulseLatchesColorWhenSignalTurnsOff() {
		DyeColor color = DyeColor.WHITE;

		// Rising edge to signal 5 (RED)
		color = CushionRedstone.applyPulse(color, 0, 5);
		assertEquals(DyeColor.RED, color);

		// Signal drops back to 0 -> latched color stays RED!
		color = CushionRedstone.applyPulse(color, 5, 0);
		assertEquals(DyeColor.RED, color);

		// Steady 0 -> stays RED
		color = CushionRedstone.applyPulse(color, 0, 0);
		assertEquals(DyeColor.RED, color);

		// Rising edge to signal 12 (BLUE)
		color = CushionRedstone.applyPulse(color, 0, 12);
		assertEquals(DyeColor.BLUE, color);

		// Signal ramps directly from 12 to 7 (YELLOW) without dropping to 0
		color = CushionRedstone.applyPulse(color, 12, 7);
		assertEquals(DyeColor.YELLOW, color);

		// Constant signal 7 does NOT override a manual dye change while signal stays constant
		DyeColor manuallyDyed = DyeColor.BROWN;
		assertEquals(DyeColor.BROWN, CushionRedstone.applyPulse(manuallyDyed, 7, 7));

		// Dropping signal to 0 re-arms, so next pulse of 7 sets YELLOW again
		assertEquals(DyeColor.BROWN, CushionRedstone.applyPulse(manuallyDyed, 7, 0));
		assertEquals(DyeColor.YELLOW, CushionRedstone.applyPulse(manuallyDyed, 0, 7));
	}
}
