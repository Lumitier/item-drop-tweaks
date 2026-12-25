package com.lumitier.itemdroptweaks.client;

import com.lumitier.lumilib.api.LumiLibApi;
import com.lumitier.lumilib.api.LumiMod;
import com.lumitier.lumilib.api.SettingsPage;
import com.lumitier.itemdroptweaks.ItemDropTweaks;
import com.lumitier.itemdroptweaks.config.ItemDropTweaksScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;

/**
 * Anmeldung bei LumiLib.
 *
 * WARUM EINE EIGENE KLASSE - das ist der wichtige Teil:
 * LumiLib ist OPTIONAL. Stuende der Verweis darauf im Initialisierer der
 * Mod, wuerde die Java-Laufzeit beim Start versuchen, LumiLibs Klassen
 * aufzuloesen - und ohne LumiLib startet die Mod gar nicht mehr. Liegt
 * der Verweis dagegen in einer eigenen Klasse, wird sie erst geladen,
 * wenn jemand sie anfasst. Vorher wird abgefragt, ob LumiLib da ist.
 *
 * NAME, VERSION UND BESCHREIBUNG KOMMEN AUS DER fabric.mod.json:
 * Sie stehen dort ohnehin, Mod Menu und Modrinth lesen dieselben Werte.
 * Sie hier noch einmal einzutragen hiesse, zwei Stellen gleich halten zu
 * muessen - und nach dem naechsten Versionssprung stuende im Hub die
 * alte Nummer.
 *
 * ZUM ICON: nichts zu tun. LumiLib liest es aus dem Jar dieser Mod.
 */
public final class LumiLibCompat {

	private LumiLibCompat() {}

	public static void register() {
		ModContainer container = FabricLoader.getInstance()
			.getModContainer(ItemDropTweaks.MOD_ID).orElse(null);

		String version = container == null ? ""
			: container.getMetadata().getVersion().getFriendlyString();
		String name = container == null ? "Item Drop Tweaks"
			: container.getMetadata().getName();
		String summary = container == null ? ""
			: container.getMetadata().getDescription();

		LumiLibApi.register(new LumiMod(
			ItemDropTweaks.MOD_ID,
			Component.literal(name),
			version,
			Component.literal(summary),
			// Kein eigenes Sprite - LumiLib nimmt das Icon aus dem Jar.
			null,
			// Der bestehende YACL-Bildschirm. Sobald LumiLib Schieberegler
			// und Farbwaehler kann, wird daraus eine SettingsPage und die
			// Einstellungen stehen direkt im Hub.
			// YACL bleibt als Rueckfallebene - Mod Menus Zahnrad
			// oeffnet weiterhin diesen Bildschirm.
			ItemDropTweaksScreen::create,
			LumiLibCompat::settings));

		// Server-Regeln (LumiLibControlPlugin). Eigener Fang: Mit einer
		// LumiLib aelter als 1.3.0 gibt es die Methode nicht - dann soll die
		// Mod trotzdem im Hub stehen, nur eben ohne Server-Steuerung.
		try {
			LumiLibApi.onServerRulesChanged(() ->
				ItemDropTweaks.serverDisabled = LumiLibApi.isDisabledByServer(ItemDropTweaks.MOD_ID));
		} catch (Throwable t) {
			ItemDropTweaks.LOGGER.warn("[Item Drop Tweaks] LumiLib is too old for server control (needs 1.3.0+).");
		}
	}

	/**
	 * Die Einstellungen, wie LumiLibs Hub sie zeichnet.
	 *
	 * DIESELBEN FELDER wie der YACL-Bildschirm, nur anders beschrieben.
	 * Beide Wege schreiben direkt in die statischen Felder von
	 * ItemDropTweaks und rufen dasselbe save().
	 */
	private static SettingsPage settings() {
		return SettingsPage.builder(ItemDropTweaks.MOD_ID)
			.section("general")
				.toggle("mod_enabled",
					() -> ItemDropTweaks.enabled, v -> ItemDropTweaks.enabled = v, true)
			.section("scale")
				.slider("scale", ItemDropTweaks.MIN_SCALE, ItemDropTweaks.VANILLA, 0.05F,
					() -> ItemDropTweaks.scale, v -> ItemDropTweaks.scale = v, 1.0F)
				.toggle("scale_shadow",
					() -> ItemDropTweaks.scaleShadow, v -> ItemDropTweaks.scaleShadow = v, true)
			.section("animation")
				.slider("spin_speed", 0.0F, 5.0F, 0.05F,
					() -> ItemDropTweaks.spinSpeed, v -> ItemDropTweaks.spinSpeed = v, 1.0F)
				.slider("bob_speed", 0.0F, ItemDropTweaks.VANILLA, 0.05F,
					() -> ItemDropTweaks.bobSpeed, v -> ItemDropTweaks.bobSpeed = v, 1.0F)
				.slider("bob_height", 0.0F, ItemDropTweaks.VANILLA, 0.05F,
					() -> ItemDropTweaks.bobHeight, v -> ItemDropTweaks.bobHeight = v, 1.0F)
			.section("pile")
				.slider("spread", 0.0F, ItemDropTweaks.VANILLA, 0.05F,
					() -> ItemDropTweaks.spread, v -> ItemDropTweaks.spread = v, 1.0F)
			.save(ItemDropTweaks::save)
			.build();
	}
}
