package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.Arrays;

/**
 * The 27 main inventory slots at a glance, kept simple: the items on a plain panel in a tight grid, with no title and
 * no tiles; an empty slot is only a faint dot (Empty slots), counts sit in the corner and a worn item has its
 * durability bar. A slot whose stack changes glows a moment in the theme's colours. The panel pops in and out as the
 * other elements do. Every pass (dots, glows, items, bars, counts) is drawn in one go, so the GUI renderer can batch
 * each pass into a single layer.
 */
public final class InventoryModule extends HudModule {
	private static final int SLOTS = 27;
	private static final float CELL = 16f;
	private static final float GAP = 2f;
	private static final float PAD = 5f;
	private static final float W = PAD * 2f + CELL * 9f + GAP * 8f;
	private static final float H = PAD * 2f + CELL * 3f + GAP * 2f;
	private static final Render2D.TextStyle COUNT = Render2D.TextStyle.of(0xFFFFFFFF).shadow();

	/** Empty slots as faint dots, so the grid still reads with few items. */
	public final BoolSetting emptySlots = add(new BoolSetting("Empty slots", true));

	private final Item[] items = new Item[SLOTS];
	private final int[] counts = new int[SLOTS];
	private final Anim[] flash = new Anim[SLOTS];
	private final String[] countText = new String[SLOTS];
	private final float[] countWidth = new float[SLOTS];
	private SdfFont countFont;
	private boolean primed;
	private final BkMotion motion = new BkMotion();

	public InventoryModule() {
		super("Inventory", "Your inventory at a glance", 0.995f, 0.66f);
		setSubCategory("Widgets");
		width = W;
		height = H;
		for (int i = 0; i < SLOTS; i++) flash[i] = new Anim(0f, 5f);
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	protected void onEnable() {
		primed = false;
	}

	@Override
	public boolean hasContent() {
		boolean any = editing();
		for (Item item : items) any |= item != null;
		motion.update(any);
		return motion.visible();
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;
		PlayerInventory inventory = mc.player.getInventory();
		for (int i = 0; i < SLOTS; i++) {
			ItemStack stack = inventory.getStack(9 + i);
			Item item = stack.isEmpty() ? null : stack.getItem();
			int count = stack.isEmpty() ? 0 : stack.getCount();
			if (item == items[i] && count == counts[i]) continue;
			if (primed) {
				flash[i].snap(1f);
				flash[i].target(0f);
			}
			items[i] = item;
			counts[i] = count;
			countText[i] = count > 1 ? NumberText.of(count) : null;
			countWidth[i] = -1f;
		}
		primed = true;
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		if (mc.player == null || !motion.push(ctx, x, y, W, H, 1f)) return;
		BkHud.panel(ctx, x, y, W, H, BkHud.RADIUS, false);
		float left = x + PAD;
		float top = y + PAD;

		if (emptySlots.on()) {
			int dot = BkHud.white(0.16f);
			for (int i = 0; i < SLOTS; i++) {
				if (items[i] == null) Render2D.circle(ctx, cellX(left, i) + CELL / 2f, cellY(top, i) + CELL / 2f, 1.1f, dot);
			}
		}
		int accent = Theme.accent();
		int accent2 = Theme.accent2();
		for (int i = 0; i < SLOTS; i++) {
			float f = flash[i].get();
			if (f <= 0.01f) continue;
			int a = Math.round(150 * f);
			Render2D.glow(ctx, cellX(left, i) + 2f, cellY(top, i) + 2f, CELL - 4f, CELL - 4f, 4f, 5f, ColorUtil.withAlpha(accent, a),
				ColorUtil.withAlpha(accent2, a));
		}
		PlayerInventory inventory = mc.player.getInventory();
		for (int i = 0; i < SLOTS; i++) {
			if (items[i] != null) item(ctx, inventory.getStack(9 + i), cellX(left, i), cellY(top, i), 1f);
		}
		// Durability bars and counts go above the icons.
		for (int i = 0; i < SLOTS; i++) {
			ItemStack stack = inventory.getStack(9 + i);
			if (stack.isEmpty() || !stack.isItemBarVisible()) continue;
			float bx = cellX(left, i) + 1.5f;
			float by = cellY(top, i) + CELL - 1.5f;
			Render2D.round(ctx, bx, by, 13f, 1.5f, 0.75f, 0xB0000000);
			Render2D.round(ctx, bx, by, stack.getItemBarStep(), 1.5f, 0.75f, ColorUtil.rgb(stack.getItemBarColor()));
		}
		SdfFont font = Fonts.medium();
		if (font != countFont) {
			countFont = font;
			Arrays.fill(countWidth, -1f);
		}
		for (int i = 0; i < SLOTS; i++) {
			String text = countText[i];
			if (text == null) continue;
			if (countWidth[i] < 0f) countWidth[i] = font.width(text, 6.5f);
			Render2D.textMiddle(ctx, font, text, cellX(left, i) + CELL + 0.5f - countWidth[i], cellY(top, i) + CELL - 3f, 6.5f, COUNT);
		}
		motion.pop(ctx);
	}

	private static float cellX(float left, int slot) {
		return left + slot % 9 * (CELL + GAP);
	}

	private static float cellY(float top, int slot) {
		return top + slot / 9 * (CELL + GAP);
	}
}
