package com.lumitier.itemdroptweaks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lumitier.itemdroptweaks.ItemDropTweaks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eingriffe in den Vanilla-Renderer fallengelassener Items.
 *
 * Verifiziert gegen den disassemblierten 1.21.11-Code (Yarn 1.21.11+build.6).
 * Der relevante Vanilla-Ablauf:
 *
 *   render(state, matrices, queue, camera):            [Instanzmethode]
 *     matrices.push();
 *     float y = -box.minY + 0.0625F + sin(age / 10.0F + uniqueOffset) * 0.1F + 0.1F;
 *     matrices.translate(0, y, 0);
 *     matrices.multiply(rotation(ItemEntity.getRotation(age, uniqueOffset)));
 *     render(matrices, queue, state.light, state, random, box);   [statisch, 6 Args]
 *     matrices.pop();
 *     super.extractRenderState(...);
 *
 *   renderStack(matrices, queue, light, state, random):
 *     int amount = state.renderedAmount;                 // 1..5
 *     irs.render(...);                                   // erste Kopie
 *     for (int i = 1; i &lt; amount; i++) {
 *         matrices.push();
 *         matrices.translate((rnd*2-1)*0.15F, (rnd*2-1)*0.15F, (rnd*2-1)*0.15F);
 *         irs.render(...);
 *         matrices.pop();
 *     }
 *
 *   ItemStackEntityRenderState.update(...):
 *     this.renderedAmount = getRenderedAmount(stack.getCount());
 *
 *   static int getRenderedAmount(int count):
 *     &lt;=1 -&gt; 1, &lt;=16 -&gt; 2, &lt;=32 -&gt; 3, &lt;=48 -&gt; 4, sonst 5    &lt;- Deckel
 *
 * WICHTIG - Bridge-Methoden: render und updateRenderState existieren
 * zusaetzlich als synthetische Bruecken von EntityRenderer. Deshalb ueberall
 * der volle Deskriptor; ein blosser Methodenname wuerde mehrdeutig matchen.
 */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {

	// ------------------------------------------------------------------
	// Schatten mit der Groesse schrumpfen
	// ------------------------------------------------------------------

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
		at = @At("RETURN")
	)
	private void itemdroptweaks$updateState(ItemEntity entity, ItemEntityRenderState state,
	                                        float tickDelta, CallbackInfo ci) {
		if (ItemDropTweaks.active() && ItemDropTweaks.scaleShadow) {
			state.shadowRadius *= ItemDropTweaks.effectiveScale();
		}
	}

	// ------------------------------------------------------------------
	// Groesse. Eigene push/pop-Klammer statt Inject in render(), damit der
	// Matrix-Stack garantiert ausbalanciert bleibt.
	// ------------------------------------------------------------------

	@WrapOperation(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V")
	)
	private void itemdroptweaks$scaled(PoseStack matrices, SubmitNodeCollector queue, int light,
	                                   ItemClusterRenderState state, RandomSource random, AABB box,
	                                   Operation<Void> original) {
		float f = ItemDropTweaks.effectiveScale();

		if (f == 1.0F) {
			original.call(matrices, queue, light, state, random, box);
			return;
		}

		matrices.pushPose();
		matrices.scale(f, f, f);
		original.call(matrices, queue, light, state, random, box);
		matrices.popPose();
	}

	// ------------------------------------------------------------------
	// Drehung. getRotation() liefert einen mit age wachsenden Winkel.
	// Faktor 0 friert die Drehung ein (alle Items zeigen dann gleich).
	// ------------------------------------------------------------------

	@ModifyExpressionValue(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getSpin(FF)F")
	)
	private float itemdroptweaks$spin(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		return original * ItemDropTweaks.clamp(ItemDropTweaks.spinSpeed, 0.0F, 5.0F);
	}

	// ------------------------------------------------------------------
	// Schweben: Vanilla rechnet sin(age / 10.0F + uniqueOffset) * 0.1F + 0.1F.
	// Groesserer Divisor = langsamer. Bei Tempo 0 bleibt sin() konstant,
	// jedes Item ruht dann auf seiner eigenen Hoehe statt alle auf derselben.
	// ------------------------------------------------------------------

	@ModifyExpressionValue(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "CONSTANT", args = "floatValue=10.0")
	)
	private float itemdroptweaks$bobDivisor(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		float sp = ItemDropTweaks.clamp(ItemDropTweaks.bobSpeed, 0.0F, ItemDropTweaks.VANILLA);
		if (sp <= 0.001F) {
			return 1.0E9F;
		}
		return original / sp;
	}

	/**
	 * Schwebehoehe. 0.1F kommt in der Methode ZWEIMAL vor:
	 * einmal als Faktor auf sin(), einmal als fester Sockel.
	 * ordinal = 0 trifft den Faktor - das ist der Wert, der die Amplitude
	 * steuert. Trifft er stattdessen den Sockel, schwebt das Item hoeher
	 * statt staerker; dann gehoert hier ordinal = 1 hin.
	 */
	@ModifyExpressionValue(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "CONSTANT", args = "floatValue=0.1", ordinal = 0)
	)
	private float itemdroptweaks$bobHeight(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		return original * ItemDropTweaks.clamp(ItemDropTweaks.bobHeight, 0.0F, ItemDropTweaks.VANILLA);
	}

	// ------------------------------------------------------------------
	// Streuung der Kopien im Haufen.
	//
	// ACHTUNG: Die gleichnamige Methode renderStack() enthaelt dieselbe Logik,
	// wird aus dem Item-Entity-Pfad aber NIE aufgerufen - sie ist ein
	// oeffentlicher Helfer fuer anderen Code. Ein Hook dort greift sauber und
	// bleibt trotzdem wirkungslos, ohne dass defaultRequire anschlaegt.
	// Das Ziel ist die 6-Arg-render(), die die Instanz-render() aufruft.
	//
	// 0.15F kommt dort fuenfmal vor: dreimal im Zweig fuer 3D-Modelle
	// (x, y, z Zufallsversatz) und zweimal im Zweig fuer flache Sprites.
	// Ohne ordinal werden alle fuenf getroffen - genau so gewollt, damit die
	// Option auch bei flachen Items wirkt.
	// ------------------------------------------------------------------

	@ModifyExpressionValue(
		method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V",
		at = @At(value = "CONSTANT", args = "floatValue=0.15")
	)
	private static float itemdroptweaks$spread(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		return original * ItemDropTweaks.clamp(ItemDropTweaks.spread, 0.0F, ItemDropTweaks.VANILLA);
	}
}
