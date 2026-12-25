package dev.cushionsfixed;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CushionsFixedMod implements ModInitializer {
	public static final String MOD_ID = "cushions-fixed";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Cushion Crazy initialized.");
	}
}
