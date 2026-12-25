package com.lumitier.itemdroptweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Mod-weiter Zustand + Config.
 *
 * Statische Felder, damit die Renderer-Mixins im Hot-Path ohne Lookup und ohne
 * Allokation darauf zugreifen koennen. Die YACL-Oberflaeche schreibt direkt
 * hinein (Live-Wirkung), save()/load() persistiert als JSON.
 */
public final class ItemDropTweaks {

	public static final String MOD_ID = "itemdroptweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private ItemDropTweaks() {}

	// ------------------------------------------------------------------
	// Config-Felder (Phase 1: nur der globale Schalter)
	// ------------------------------------------------------------------

	/** Mod global an/aus. */
	public static volatile boolean enabled = true;

	/**
	 * Vom Server abgeschaltet (LumiLibControlPlugin ueber LumiLib).
	 *
	 * Bewusst ein EIGENES Feld und nicht "enabled = false": Das hier gilt
	 * nur fuer die aktuelle Verbindung und wird nie gespeichert. Sonst
	 * waere die Mod nach dem Besuch eines einzigen Servers dauerhaft aus.
	 */
	public static volatile boolean serverDisabled = false;

	/** Wirkt die Mod gerade? Eigener Schalter UND der Server muessen es erlauben. */
	public static boolean active() {
		return enabled && !serverDisabled;
	}

	// ------------------------------------------------------------------
	// FAIR: NIE AUFFAELLIGER ALS VANILLA
	//
	// Groesse, Streuung, Schwebehoehe und Schwebetempo gehen nur nach unten.
	// Groessere Items ragten neben Tueren und schmalen Bloecken heraus und
	// verrieten, was dahinter liegt - das waere ein Vorteil gegenueber
	// Spielern ohne die Mod. Diese Grenze gilt ueberall, auch fuer Werte, die
	// jemand von Hand in die Datei schreibt.
	//
	// Ein Eigenleuchten gibt es aus demselben Grund nicht mehr: Damit sah man
	// Items im Dunkeln, die andere nicht sehen.
	//
	// Und alles gilt immer fuer ALLE Items gleich. Namen, Anzahl, Regeln je
	// Item oder Verzauberung, Groesse nach Stapel und das Ausblenden sind raus:
	// Damit las man am Boden ab, was dort liegt und wie viel davon, oder liess
	// nur gutes Loot uebrig. Bitte nichts davon wieder einbauen.
	// ------------------------------------------------------------------

	/** Obergrenze fuer alles, was ein Item groesser oder auffaelliger macht. */
	public static final float VANILLA = 1.0F;

	/**
	 * Kleinste Groesse: die Haelfte von Vanilla. Winzige Items waeren dasselbe
	 * wie Ausblenden, und das ist raus, weil es freiere Sicht gab.
	 */
	public static final float MIN_SCALE = 0.5F;

	// ------------------------------------------------------------------
	// Darstellung. Alle Defaults entsprechen exakt Vanilla - frisch
	// installiert aendert sich nichts.
	// ------------------------------------------------------------------

	/** Groessenfaktor. 1.0 = Vanilla. */
	public static volatile float scale = 1.0F;

	/** Schatten mit der Groesse mitskalieren. */
	public static volatile boolean scaleShadow = true;

	/** Drehgeschwindigkeit. 1.0 = Vanilla, 0 = steht still. */
	public static volatile float spinSpeed = 1.0F;

	/** Schwebegeschwindigkeit. 1.0 = Vanilla, 0 = eingefroren. */
	public static volatile float bobSpeed = 1.0F;

	/** Schwebehoehe. 1.0 = Vanilla, 0 = kein Auf und Ab. */
	public static volatile float bobHeight = 1.0F;

	/** Streuung der Kopien im Haufen. 1.0 = Vanilla (+-0.15). */
	public static volatile float spread = 1.0F;

	/** Groesse, die der Renderer wirklich nimmt. */
	public static float effectiveScale() {
		return active() ? clamp(scale, MIN_SCALE, VANILLA) : VANILLA;
	}

	// ------------------------------------------------------------------
	// Clamp-Helfer
	// ------------------------------------------------------------------

	public static float clamp(float v, float min, float max) {
		if (Float.isNaN(v)) {
			return min;
		}
		return v < min ? min : (v > max ? max : v);
	}

	public static int clampInt(int v, int min, int max) {
		return v < min ? min : (v > max ? max : v);
	}

	/** Alle Werte in gueltige Bereiche zwingen. */
	public static void sanitize() {
		scale     = clamp(scale,     MIN_SCALE, VANILLA);
		spinSpeed = clamp(spinSpeed, 0.0F, 5.0F);
		bobSpeed  = clamp(bobSpeed,  0.0F, VANILLA);
		bobHeight = clamp(bobHeight, 0.0F, VANILLA);
		spread    = clamp(spread,    0.0F, VANILLA);
	}

	// ------------------------------------------------------------------
	// Persistenz (GSON kommt mit Minecraft)
	// ------------------------------------------------------------------

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
	}

	/** Reines Daten-Transferobjekt fuer JSON. */
	private static final class Data {
		boolean enabled = true;
		float scale = 1.0F;
		boolean scaleShadow = true;
		float spinSpeed = 1.0F;
		float bobSpeed = 1.0F;
		float bobHeight = 1.0F;
		float spread = 1.0F;
	}

	public static void load() {
		Path p = configPath();
		try {
			if (Files.exists(p)) {
				try (Reader r = Files.newBufferedReader(p)) {
					Data d = GSON.fromJson(r, Data.class);
					if (d != null) {
						enabled       = d.enabled;
						scale         = d.scale;
						scaleShadow   = d.scaleShadow;
						spinSpeed     = d.spinSpeed;
						bobSpeed      = d.bobSpeed;
						bobHeight     = d.bobHeight;
						spread        = d.spread;
					}
				}
			}
		} catch (Exception e) {
			LOGGER.warn("[Item Drop Tweaks] Config konnte nicht geladen werden, nutze Defaults.", e);
		}
		sanitize();
		save();
	}

	public static void save() {
		sanitize();
		Path p = configPath();
		try {
			Files.createDirectories(p.getParent());
			Data d = new Data();
			d.enabled       = enabled;
			d.scale         = scale;
			d.scaleShadow   = scaleShadow;
			d.spinSpeed     = spinSpeed;
			d.bobSpeed      = bobSpeed;
			d.bobHeight     = bobHeight;
			d.spread        = spread;
			try (Writer w = Files.newBufferedWriter(p)) {
				GSON.toJson(d, w);
			}
		} catch (Exception e) {
			LOGGER.warn("[Item Drop Tweaks] Config konnte nicht gespeichert werden.", e);
		}
	}
}
