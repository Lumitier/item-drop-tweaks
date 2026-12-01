package com.lumitier.itemdroptweaks.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Kleines Fenster zum Aussuchen eines Items: Suchfeld oben, darunter ein
 * Raster aller Items.
 *
 * WOZU, es gab doch schon "Item aus der Hand":
 * Die Hand gibt es nur in einer Welt. Wer die Einstellungen im Hauptmenue
 * oeffnet, hatte vorher keine Moeglichkeit, das Item einer Zeile zu
 * aendern. Hier geht es ueberall.
 *
 * WARUM EIN EIGENES FENSTER UND KEIN AUFKLAPPMENUE:
 * YACL bringt zwar eine Item-Auswahl mit, aber als eigenstaendiges
 * Bedienelement fuer eine ganze Zeile. In einer Zeile, die daneben schon
 * Bild, Name und Regler traegt, ist dafuer kein Platz. Ein Fenster davor
 * loest das, ohne YACL nachzubauen.
 *
 * ZUR LISTE:
 * Sie wird einmal beim Oeffnen gebaut, nicht pro Bild. Luft bleibt dabei
 * aussen vor - ein unsichtbares Item als Drop-Groesse einzustellen ergibt
 * keinen Sinn.
 */
public final class ItemPickerScreen extends Screen {

	private static final int CELL = 18;
	private static final int COLUMNS = 13;
	private static final int ROWS = 8;
	private static final int TOP = 56;

	private final Screen parent;
	private final Consumer<Item> onPick;
	/** Items, die eine andere Zeile schon belegt - ausgegraut und gesperrt. */
	private final Predicate<Item> blocked;

	/** Alle Items, einmal gesammelt. */
	private final List<Item> all = new ArrayList<>();
	/** Was gerade zur Suche passt. */
	private final List<Item> shown = new ArrayList<>();

	private EditBox search;
	private int scroll;

	public ItemPickerScreen(Screen parent, Consumer<Item> onPick, Predicate<Item> blocked) {
		super(Component.translatable("itemdroptweaks.picker.title"));
		this.parent = parent;
		this.onPick = onPick;
		this.blocked = blocked;
	}

	@Override
	protected void init() {
		if (all.isEmpty()) {
			for (Item item : BuiltInRegistries.ITEM) {
				if (item != net.minecraft.world.item.Items.AIR) {
					all.add(item);
				}
			}
		}

		int gridW = COLUMNS * CELL;
		int left = (this.width - gridW) / 2;

		this.search = new EditBox(this.font, left, 30, gridW, 18,
			Component.translatable("itemdroptweaks.picker.search"));
		this.search.setMaxLength(48);
		this.search.setHint(Component.translatable("itemdroptweaks.picker.search"));
		this.search.setResponder(q -> {
			scroll = 0;
			filter(q);
		});
		addRenderableWidget(this.search);
		setInitialFocus(this.search);

		filter(this.search.getValue());
	}

	/** Trefferliste neu bauen. Sucht in Anzeigename und Kennung. */
	private void filter(String query) {
		shown.clear();
		String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		for (Item item : all) {
			if (q.isEmpty()
				|| item.getName(item.getDefaultInstance()).getString().toLowerCase(Locale.ROOT).contains(q)
				|| BuiltInRegistries.ITEM.getKey(item).toString().contains(q)) {
				shown.add(item);
			}
		}
	}

	// ------------------------------------------------------------------
	// Zeichnen
	// ------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
		super.extractRenderState(context, mouseX, mouseY, delta);

		int gridW = COLUMNS * CELL;
		int left = (this.width - gridW) / 2;

		context.centeredText(this.font, this.title,
			this.width / 2, 12, 0xFFFFFFFF);

		Item held = heldItem();

		// Raster
		int first = scroll * COLUMNS;
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			int index = first + i;
			if (index >= shown.size()) {
				break;
			}
			int x = left + (i % COLUMNS) * CELL;
			int y = TOP + (i / COLUMNS) * CELL;

			Item item = shown.get(index);
			boolean used = blocked.test(item);
			boolean hover = !used && mouseX >= x && mouseX < x + CELL
				&& mouseY >= y && mouseY < y + CELL;
			if (hover) {
				context.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
			}
			context.item(item.getDefaultInstance(), x + 1, y + 1);
			// Belegtes Item: dunkler Schleier darueber, Klick geht ins Leere.
			if (used) {
				context.fill(x, y, x + CELL, y + CELL, 0xB0101010);
			}
		}

		// Fusszeile: Trefferzahl und Hinweis zum Blaettern.
		String info = shown.size() + " / " + all.size();
		context.centeredText(this.font, Component.literal(info),
			this.width / 2, TOP + ROWS * CELL + 6, 0xFFA0A0A0);

		// Quickpick-Feld unter dem Raster, nur in einer Welt.
		if (held != null) {
			int qx = left;
			int qy = TOP + ROWS * CELL + 20;
			boolean usedHand = blocked.test(held);
			boolean hover = !usedHand && mouseX >= qx && mouseX < qx + gridW
				&& mouseY >= qy && mouseY < qy + CELL;
			context.fill(qx, qy, qx + gridW, qy + CELL,
				usedHand ? 0x20FFFFFF : (hover ? 0x60FFFFFF : 0x30FFFFFF));
			context.item(held.getDefaultInstance(), qx + 1, qy + 1);
			context.text(this.font,
				Component.translatable("itemdroptweaks.picker.in_hand", held.getName(held.getDefaultInstance())),
				qx + CELL + 4, qy + (CELL - this.font.lineHeight) / 2 + 1,
				usedHand ? 0xFF808080 : 0xFFFFFFFF, true);
		}
	}

	// ------------------------------------------------------------------
	// Bedienen
	// ------------------------------------------------------------------

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent click, boolean doubled) {
		double mouseX = click.x();
		double mouseY = click.y();

		int gridW = COLUMNS * CELL;
		int left = (this.width - gridW) / 2;

		// Erst die Schnellauswahl, sie liegt ausserhalb des Rasters.
		Item held = heldItem();
		if (held != null) {
			int qy = TOP + ROWS * CELL + 20;
			if (mouseX >= left && mouseX < left + gridW
				&& mouseY >= qy && mouseY < qy + CELL) {
				if (!blocked.test(held)) {
					pick(held);
				}
				return true;
			}
		}

		int first = scroll * COLUMNS;
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			int index = first + i;
			if (index >= shown.size()) {
				break;
			}
			int x = left + (i % COLUMNS) * CELL;
			int y = TOP + (i / COLUMNS) * CELL;
			if (mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL) {
				Item item = shown.get(index);
				if (!blocked.test(item)) {
					pick(item);
				}
				return true;
			}
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		int rows = (shown.size() + COLUMNS - 1) / COLUMNS;
		int maxScroll = Math.max(0, rows - ROWS);
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(vertical)));
		return true;
	}

	private void pick(Item item) {
		onPick.accept(item);
		onClose();
	}

	@Override
	public void onClose() {
		Minecraft client = this.minecraft == null ? Minecraft.getInstance() : this.minecraft;
		client.gui.setScreen(parent);
	}

	/** Item in der Haupthand, oder null ausserhalb einer Welt. */
	private static Item heldItem() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return null;
		}
		ItemStack held = client.player.getMainHandItem();
		return held.isEmpty() ? null : held.getItem();
	}
}
