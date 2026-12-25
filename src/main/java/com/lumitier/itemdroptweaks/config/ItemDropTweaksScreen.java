package com.lumitier.itemdroptweaks.config;

import com.lumitier.itemdroptweaks.ItemDropTweaks;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * YACL-Config-Screen, gleicher Aufbau wie bei Experience Orb Tweaks:
 *   Tab "General"    - nur der Hauptschalter
 *   Tab "Item Drops" - alle Einstellungen in aufklappbaren Gruppen
 *
 * Verifiziert gegen das YACL-Jar 3.8.2+1.21.11-fabric (javap):
 *   OptionGroup.createBuilder().name(..).collapsed(boolean).option(..).build()
 *   ColorControllerBuilder.create(Option&lt;java.awt.Color&gt;).allowAlpha(boolean)
 *   IntegerSliderControllerBuilder.create(Option&lt;Integer&gt;)
 *   FloatSliderControllerBuilder.create(Option&lt;Float&gt;)
 *   BooleanControllerBuilder.create(Option&lt;Boolean&gt;).yesNoFormatter().coloured(boolean)
 *
 * Alle vier Helfer stehen schon bereit, damit Phase 2 nur noch Optionen
 * eintragen muss. Der zweite Tab kommt dann dazu - ein Tab ohne Optionen
 * waere jetzt nur eine leere Seite.
 */
public final class ItemDropTweaksScreen {

	private ItemDropTweaksScreen() {}

	private static Component key(String id) {
		return Component.translatable("itemdroptweaks.option." + id);
	}

	private static OptionDescription desc(String id) {
		return OptionDescription.createBuilder()
			.text(Component.translatable("itemdroptweaks.option." + id + ".desc"))
			.build();
	}

	private static Option<Boolean> toggle(String id, boolean def,
	                                      java.util.function.Supplier<Boolean> getter,
	                                      java.util.function.Consumer<Boolean> setter) {
		return Option.<Boolean>createBuilder()
			.name(key(id))
			.description(desc(id))
			.binding(def, getter, setter)
			.controller(opt -> BooleanControllerBuilder.create(opt).yesNoFormatter().coloured(true))
			.build();
	}

	private static Option<Float> slider(String id,
	                                    float def, float min, float max, float step,
	                                    java.util.function.Supplier<Float> getter,
	                                    java.util.function.Consumer<Float> setter) {
		return Option.<Float>createBuilder()
			.name(key(id))
			.description(desc(id))
			.binding(def, getter, setter)
			.controller(opt -> FloatSliderControllerBuilder.create(opt).range(min, max).step(step))
			.build();
	}

	public static Screen create(Screen parent) {
		return YetAnotherConfigLib.createBuilder()
			.title(Component.translatable("itemdroptweaks.title"))

			// ================= Tab 1: General =================
			.category(ConfigCategory.createBuilder()
				.name(Component.translatable("itemdroptweaks.category.general"))
				.option(toggle("mod_enabled", true,
					() -> ItemDropTweaks.enabled, v -> ItemDropTweaks.enabled = v))
				.build())

			// ================= Tab 2: Item Drops =================
			.category(ConfigCategory.createBuilder()
				.name(Component.translatable("itemdroptweaks.category.drops"))

				.group(OptionGroup.createBuilder()
					.name(Component.translatable("itemdroptweaks.group.scale"))
					.option(slider("scale", 1.0F, ItemDropTweaks.MIN_SCALE, ItemDropTweaks.VANILLA, 0.05F,
						() -> ItemDropTweaks.scale, v -> ItemDropTweaks.scale = v))
					.option(toggle("scale_shadow", true,
						() -> ItemDropTweaks.scaleShadow, v -> ItemDropTweaks.scaleShadow = v))
					.build())

				.group(OptionGroup.createBuilder()
					.name(Component.translatable("itemdroptweaks.group.animation"))
					.option(slider("spin_speed", 1.0F, 0.0F, 5.0F, 0.05F,
						() -> ItemDropTweaks.spinSpeed, v -> ItemDropTweaks.spinSpeed = v))
					.option(slider("bob_speed", 1.0F, 0.0F, ItemDropTweaks.VANILLA, 0.05F,
						() -> ItemDropTweaks.bobSpeed, v -> ItemDropTweaks.bobSpeed = v))
					.option(slider("bob_height", 1.0F, 0.0F, ItemDropTweaks.VANILLA, 0.05F,
						() -> ItemDropTweaks.bobHeight, v -> ItemDropTweaks.bobHeight = v))
					.build())

				.group(OptionGroup.createBuilder()
					.name(Component.translatable("itemdroptweaks.group.pile"))
					.option(slider("spread", 1.0F, 0.0F, ItemDropTweaks.VANILLA, 0.05F,
						() -> ItemDropTweaks.spread, v -> ItemDropTweaks.spread = v))
					.build())

				.build())

			.save(ItemDropTweaks::save)
			.build()
			.generateScreen(parent);
	}
}
