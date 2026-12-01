package com.lumitier.itemdroptweaks.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-Entrypoint.
 *
 * Phase 1: Lade-Nachweis und Config, noch keine Renderer-Hooks.
 */
@net.neoforged.fml.common.Mod(value = "itemdroptweaks", dist = net.neoforged.api.distmarker.Dist.CLIENT)
public class ItemDropTweaksClient {

	public static final String MOD_ID = "itemdroptweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public ItemDropTweaksClient(net.neoforged.bus.api.IEventBus modBus, net.neoforged.fml.ModContainer container) {
		container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
			(net.neoforged.neoforge.client.gui.IConfigScreenFactory) (mod, parent) -> com.lumitier.itemdroptweaks.config.ModMenuIntegration.create(parent));

		com.lumitier.itemdroptweaks.ItemDropTweaks.load();
		LOGGER.info("[Item Drop Tweaks] Client-Init ok. (Phase 1: Geruest + Config, noch keine Renderer-Hooks.)");

		// LumiLib ist optional - deshalb erst fragen, dann anfassen.
		// Der Fang um Throwable ist Absicht: LumiLib hat einen eigenen
		// Versionsrhythmus. Aendert sich dort etwas, soll DIESE Mod
		// weiterlaufen und nur nicht im Hub auftauchen.
		if (com.lumitier.lumilib.Platform.isModLoaded("lumilib")) {
			try {
				LumiLibCompat.register();
			} catch (Throwable t) {
				LOGGER.warn("[Item Drop Tweaks] LumiLib-Anmeldung fehlgeschlagen.", t);
			}
		}
	}
}
