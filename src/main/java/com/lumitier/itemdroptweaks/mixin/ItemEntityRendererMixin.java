package com.lumitier.itemdroptweaks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lumitier.itemdroptweaks.ItemDropTweaks;
import com.lumitier.itemdroptweaks.duck.ItemCountHolder;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.RandomSource;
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
 *     matrices.pushPose();
 *     float y = -box.minY + 0.0625F + sin(age / 10.0F + uniqueOffset) * 0.1F + 0.1F;
 *     matrices.translate(0, y, 0);
 *     matrices.mulPose(rotation(ItemEntity.getRotation(age, uniqueOffset)));
 *     render(matrices, queue, state.light, state, random, box);   [statisch, 6 Args]
 *     matrices.popPose();
 *     super.render(...);
 *
 *   renderMultipleFromCount(matrices, queue, light, state, random):
 *     int amount = state.count;                 // 1..5
 *     irs.render(...);                                   // erste Kopie
 *     for (int i = 1; i &lt; amount; i++) {
 *         matrices.pushPose();
 *         matrices.translate((rnd*2-1)*0.15F, (rnd*2-1)*0.15F, (rnd*2-1)*0.15F);
 *         irs.render(...);
 *         matrices.popPose();
 *     }
 *
 *   ItemClusterRenderState.update(...):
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
	// Items komplett ausblenden
	// ------------------------------------------------------------------

	@Inject(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void itemdroptweaks$maybeSkip(ItemEntityRenderState state, PoseStack matrices,
	                                      MultiBufferSource consumers, int light,
	                                      CallbackInfo ci) {
		if (ItemDropTweaks.active() && !ItemDropTweaks.renderDrops) {
			ci.cancel();
		}
	}

	// ------------------------------------------------------------------
	// Echte Stapelgroesse mitfuehren, Vanillas Deckel ersetzen,
	// Schatten und Eigenleuchten
	// ------------------------------------------------------------------

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
		at = @At("RETURN")
	)
	private void itemdroptweaks$updateState(ItemEntity entity, ItemEntityRenderState state,
	                                        float tickDelta, CallbackInfo ci) {
		int count = entity.getItem().getCount();
		((ItemCountHolder) state).itemdroptweaks$setCount(count);

		// Eigene Einstellungen dieses Items: einmal hier nachschlagen,
		// nicht im Zeichenpfad. null heisst "steht nicht in der Liste".
		ItemDropTweaks.ItemSettings own =
			ItemDropTweaks.settingsFor(entity.getItem());

		// Fertige Groesse gleich mitablegen. Der Zeichenpfad liest dann
		// nur noch diesen Float und rechnet nichts mehr.
		float finalScale = ItemDropTweaks.active()
			? ItemDropTweaks.totalScale(count, own)
			: 1.0F;
		((ItemCountHolder) state).itemdroptweaks$setItemScale(finalScale);

		// Der RenderState wird wiederverwendet - Faktoren immer neu setzen.
		((ItemCountHolder) state).itemdroptweaks$setShadowScale(1.0F);
		((ItemCountHolder) state).itemdroptweaks$setGlow(0);
		if (!ItemDropTweaks.active()) {
			return;
		}

		if (ItemDropTweaks.copiesByCount) {
			state.count = ItemDropTweaks.copiesFor(count);
		}

		// Schatten und Leuchten: Listeneintrag schlaegt die allgemeine
		// Einstellung, sonst gilt die allgemeine.
		boolean shadow = own != null ? own.shadow : ItemDropTweaks.scaleShadow;
		// 1.21.8: angewendet in EntityRenderDispatcherMixin.
		((ItemCountHolder) state).itemdroptweaks$setShadowScale(shadow ? finalScale : 1.0F);

		int g = ItemDropTweaks.clampInt(
			own != null ? own.glow : ItemDropTweaks.glow, 0, 15);
		// 1.21.8: Licht steht nicht im RenderState, sondern kommt als
		// Parameter in render(). Hier nur merken, angewendet wird es dort.
		((ItemCountHolder) state).itemdroptweaks$setGlow(g);

		// Name ueber dem Item. Vanilla zeichnet ihn selbst: ItemEntityRenderer
		// ruft am Ende super.render(), und EntityRenderer zeichnet displayName
		// an nameLabelPos. Wir fuellen nur die beiden Felder.
		float range = ItemDropTweaks.labelRange;
		if (ItemDropTweaks.labels && state.distanceToCameraSq <= range * range) {
			ItemStack stack = entity.getItem();
			MutableComponent label = stack.getHoverName().copy().withStyle(stack.getRarity().color());
			if (ItemDropTweaks.labelCount && count > 1) {
				label.append(Component.literal(" \u00d7" + count).withStyle(ChatFormatting.GRAY));
			}
			state.nameTag = label;
			// Knapp ueber dem hoechsten Punkt des Schwebens, mit der Groesse
			// mitwachsend. Vanilla legt beim Zeichnen noch 0.5 drauf.
			float bob = ItemDropTweaks.clamp(ItemDropTweaks.bobHeight, 0.0F, 3.0F);
			state.nameTagAttachment = new Vec3(0.0, 0.1F * bob + 0.25F * finalScale - 0.05F, 0.0);
			// Nie durch Waende: wie bei einem schleichenden Spieler nur sichtbar,
			// wenn das Item selbst zu sehen ist.
			state.isDiscrete = true;
		}
	}

	// ------------------------------------------------------------------
	// Groesse. Eigene push/pop-Klammer statt Inject in render(), damit der
	// Matrix-Stack garantiert ausbalanciert bleibt.
	// ------------------------------------------------------------------

	@WrapOperation(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;renderMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V")
	)
	private void itemdroptweaks$scaled(PoseStack matrices, MultiBufferSource queue, int light,
	                                   ItemClusterRenderState state, RandomSource random, AABB box,
	                                   Operation<Void> original) {
		// Schon in updateRenderState ausgerechnet.
		float f = ((ItemCountHolder) state).itemdroptweaks$getItemScale();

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
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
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
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "CONSTANT", args = "floatValue=10.0")
	)
	private float itemdroptweaks$bobDivisor(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		float sp = ItemDropTweaks.clamp(ItemDropTweaks.bobSpeed, 0.0F, 5.0F);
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
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "CONSTANT", args = "floatValue=0.1", ordinal = 0)
	)
	private float itemdroptweaks$bobHeight(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		return original * ItemDropTweaks.clamp(ItemDropTweaks.bobHeight, 0.0F, 3.0F);
	}

	// ------------------------------------------------------------------
	// Streuung der Kopien im Haufen.
	//
	// ACHTUNG: Die gleichnamige Methode renderMultipleFromCount() enthaelt dieselbe Logik,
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
		method = "renderMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V",
		at = @At(value = "CONSTANT", args = "floatValue=0.15")
	)
	private static float itemdroptweaks$spread(float original) {
		if (!ItemDropTweaks.active()) {
			return original;
		}
		return original * ItemDropTweaks.clamp(ItemDropTweaks.spread, 0.0F, 3.0F);
	}

	// Leuchten anwenden: das Licht ist auf 1.21.8 ein Parameter von render().
	// Nie abdunkeln: nur anheben, wenn das Umgebungslicht niedriger ist.
	@org.spongepowered.asm.mixin.injection.ModifyVariable(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"),
		argsOnly = true
	)
	private int itemdroptweaks$glowLight(int light, ItemEntityRenderState state) {
		int g = ((ItemCountHolder) state).itemdroptweaks$getGlow();
		if (!ItemDropTweaks.active() || g <= 0) {
			return light;
		}
		return Math.max(light, LightTexture.pack(g, g));
	}
}
