package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ClickGuiModule;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;
import dev.v1zir.visuals.render.cosmetic.CosmeticMotion;
import dev.v1zir.visuals.render.cosmetic.CosmeticPreview;
import dev.v1zir.visuals.render.cosmetic.CustomCapes;
import dev.v1zir.visuals.render.cosmetic.TextureCape;
import dev.v1zir.visuals.render.model.Wearable;
import dev.v1zir.visuals.render.model.Wearables;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Cosmetics tab: your own player on the left wearing the current selection (drag to turn it round, it sways
 * gently on its own), and on the right the shelves (hats, wings, capes, back, ears, tails, paws, stockings, heads)
 * with a card per item, each a small live picture of it moving as it would when worn: bkclient's cosmetics first,
 * as your player wears them, then this mod's own. Clicking a card puts the item on or takes it off. The module's
 * switch and settings sit in the header.
 */
final class CosmeticsPage {
	private static final Shelf[] SLOTS = Shelf.values();
	/** Every card of every shelf, bkclient's cosmetics first, then this mod's own; and each one's place. */
	private static final List<Object> ALL = new ArrayList<>();
	private static final Map<Object, Integer> INDEX = new IdentityHashMap<>();

	static {
		for (Shelf shelf : SLOTS) {
			for (Object item : shelf.items()) {
				INDEX.put(item, ALL.size());
				ALL.add(item);
			}
		}
	}

	private static final String SUBTITLE = ALL.size() + " items, all client side";
	private static final float DEG = (float) (Math.PI / 180.0);
	private static final float GAP = 10f;
	private static final float PAD = 12f;
	private static final float CHIP_H = 18f;
	private static final float CARD_H = 74f;
	private static final float CARD_GAP = 8f;
	private static final float GEAR = 18f;
	private static final float SUPERSAMPLE = 2f;

	// Shared by every screen instance, so GPU targets are made once.
	private static final CosmeticPreview[] CARDS = new CosmeticPreview[Cosmetic.values().length];

	static {
		for (Cosmetic c : Cosmetic.values()) CARDS[c.ordinal()] = new CosmeticPreview("V1zir cosmetic card " + c.title());
	}

	private static final Quaternionf ROTATION = new Quaternionf();
	private static final Quaternionf CAMERA = new Quaternionf();
	private static final Vector3f TRANSLATION = new Vector3f();
	private static final Vector2f CORNER_A = new Vector2f();
	private static final Vector2f CORNER_B = new Vector2f();

	private final Consumer<Module> openSettings;
	private final Scroller scroller = new Scroller();
	private final Anim[] chipHover = new Anim[SLOTS.length];
	private final Anim[] chipActive = new Anim[SLOTS.length];
	// Per card, by its item: your own capes come in after the page was made (CustomCapes), so made when first drawn.
	private final Map<Object, Anim> cardHover = new IdentityHashMap<>();
	private final Map<Object, Anim> cardOn = new IdentityHashMap<>();
	private final Anim power = new Anim(0f, 18f);
	private final Anim powerHover = new Anim(0f, 22f);
	private final Anim gearHover = new Anim(0f, 22f);
	private final Anim idle = new Anim(1f, 4f);
	private final Appear appear = new Appear();
	private final Label stateWidth = new Label();
	private final Label[] chipWidth = new Label[SLOTS.length];
	/** The shelf shown, kept while the GUI is closed and opened again. */
	private static int shelf;
	private Shelf slot = SLOTS[Math.clamp(shelf, 0, SLOTS.length - 1)];
	// Layout of the last frame.
	private float viewX;
	private float viewY;
	private float viewW;
	private float viewH;
	private float previewX;
	private float previewY;
	private float previewW;
	private float previewH;
	private float gridX;
	private float gridY;
	private float gridW;
	private float gridH;
	private float cardW;
	private int cols = 2;
	private float scroll;
	private final float[] chipX = new float[SLOTS.length];
	private final float[] chipW = new float[SLOTS.length];
	private float chipY;
	private float chipsX;
	private float chipsW;
	/** The chips are one row; when it is wider than the room it scrolls sideways (the wheel over it). */
	private float chipScroll;
	private float chipScrollTarget;
	private float chipsTotal;
	/** False until the chips have been laid out once (then the chosen one is scrolled into view). */
	private boolean chipsLaidOut;
	private double mouseX;
	private double mouseY;
	private float powerX;
	private float powerY;
	private float powerW;
	private float gearX;
	private float gearY;
	private boolean dragging;
	private double dragX;
	private double dragY;
	private float userYaw = 150f;
	private float userPitch = 6f;
	private float clock;
	private long lastFrame;

	CosmeticsPage(Consumer<Module> openSettings) {
		// Your own capes: the folder looked at again each time the click GUI opens.
		CustomCapes.refresh();
		this.openSettings = openSettings;
		for (int i = 0; i < SLOTS.length; i++) {
			chipHover[i] = new Anim(0f, 22f);
			chipActive[i] = new Anim(i == slot.ordinal() ? 1f : 0f, 16f);
			chipWidth[i] = new Label();
		}

		CosmeticsModule module = ModuleManager.get(CosmeticsModule.class);
		if (module != null) power.snap(module.isEnabled() ? 1f : 0f);
	}

	void reset() {
		scroller.reset();
		appear.restart();
	}

	// ------------------------------------------------------------------ header

	void renderHeader(DrawContext ctx, float subtitleX, float right, float mid, double mx, double my) {
		Render2D.textMiddle(ctx, Fonts.medium(), SUBTITLE, subtitleX, mid + 1f, Ui.TINY, Theme.textFaint());
		CosmeticsModule module = ModuleManager.get(CosmeticsModule.class);
		if (module == null) return;
		gearX = right - GEAR;
		gearY = mid - GEAR / 2f;
		float gh = gearHover.target(Ui.inside(mx, my, gearX, gearY, GEAR, GEAR) ? 1f : 0f).get();
		Ui.iconButton(ctx, gearX, gearY, GEAR, Icons.SETTINGS, gh, 0f);
		boolean on = module.isEnabled();
		String state = on ? "Enabled" : "Disabled";
		float textW = stateWidth.width(Fonts.medium(), state, Ui.SMALL);
		powerW = textW + 8f + Ui.SWITCH_W + 16f;
		powerX = gearX - 8f - powerW;
		powerY = mid - 10f;
		float ph = powerHover.target(Ui.inside(mx, my, powerX, powerY, powerW, 20f) ? 1f : 0f).get();
		float t = power.target(on ? 1f : 0f).get();
		Render2D.matte(ctx, powerX, powerY, powerW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(10 + 10 * ph)), Ui.LIT);
		Render2D.rim(ctx, powerX, powerY, powerW, 20f, Ui.CELL_RADIUS + 2f, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 16 * ph)),
			ColorUtil.withAlpha(Theme.accent(), 150), t), Ui.LIT);
		Render2D.textMiddle(ctx, Fonts.medium(), state, powerX + 8f, mid, Ui.SMALL, ColorUtil.lerp(Theme.textDim(), Theme.text(), t));
		Ui.toggle(ctx, powerX + powerW - 8f - Ui.SWITCH_W, mid - Ui.SWITCH_H / 2f, t, ph);
	}

	// ------------------------------------------------------------------ page

	void render(DrawContext ctx, float x, float y, float w, float h, double mx, double my, boolean mouseFree) {
		viewX = x;
		viewY = y;
		viewW = w;
		viewH = h;
		CosmeticsModule module = ModuleManager.get(CosmeticsModule.class);
		if (module == null) return;
		long now = System.nanoTime();
		float dt = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1.0e9f);
		lastFrame = now;
		clock += dt;
		appear.frame(slot.items().size(), dt);
		double hx = mouseFree ? mx : -1000;
		double hy = mouseFree ? my : -1000;
		float panelW = Math.max(150f, Math.min(230f, w * 0.36f));
		renderPlayer(ctx, module, x, y, panelW, h, hx, hy);
		float rx = x + panelW + GAP;
		float rw = w - panelW - GAP;
		mouseX = mx;
		mouseY = my;
		renderChips(ctx, module, rx, y, rw, hx, hy, dt);
		gridX = rx;
		gridY = y + CHIP_H + 10f;
		gridW = rw;
		gridH = h - CHIP_H - 10f;
		renderGrid(ctx, module, hx, hy, pixelScale() * SUPERSAMPLE);
	}

	/** Your player wearing the selection, on a soft pedestal of light; what is worn listed under it. */
	private void renderPlayer(DrawContext ctx, CosmeticsModule module, float x, float y, float w, float h, double mx, double my) {
		Render2D.matte(ctx, x, y, w, h, Ui.PANEL_RADIUS, Theme.raised(), Ui.LIT);
		Render2D.rim(ctx, x, y, w, h, Ui.PANEL_RADIUS, Ui.HAIRLINE, Ui.LIT);
		previewX = x + 6f;
		previewY = y + 8f;
		previewW = w - 12f;
		previewH = h - 52f;
		float cx = previewX + previewW / 2f;
		Render2D.glow(ctx, cx - previewW * 0.3f, previewY + previewH * 0.82f, previewW * 0.6f, 8f, 4f, 14f,
			ColorUtil.withAlpha(Theme.accent(), 60), ColorUtil.withAlpha(Theme.accent2(), 40));
		float sway = idle.target(dragging ? 0f : 1f).get();
		drawPlayer(ctx, previewX, previewY, previewW, previewH, userYaw + 14f * (float) Math.sin(clock * 0.5f) * sway, userPitch);
		if (Ui.inside(mx, my, previewX, previewY, previewW, previewH) && !dragging) {
			Render2D.icon(ctx, Icons.ROTATE_CCW, previewX + previewW - 10f, previewY + 8f, 7f, ColorUtil.withAlpha(Theme.textDim(), 160));
		}
		// What is worn: up to three shelves, and how many more.
		float ly = y + h - 38f;
		int shown = 0;
		int more = 0;
		for (Shelf shelf : SLOTS) {
			String worn = shelf.worn(module);
			if (worn == null) continue;
			if (shown == 3) {
				more++;
				continue;
			}
			float rowY = ly + shown * 11f;
			Render2D.textMiddle(ctx, Fonts.medium(), shelf.title, x + PAD, rowY, Ui.TINY, Theme.textFaint());
			Render2D.textMiddle(ctx, Fonts.semibold(), worn, x + PAD + 46f, rowY, Ui.TINY, Theme.text());
			shown++;
		}
		if (shown == 0) Render2D.textMiddle(ctx, Fonts.medium(), "Nothing worn", x + PAD, ly, Ui.TINY, Theme.textDim());
		if (more > 0) {
			Render2D.textMiddle(ctx, Fonts.medium(), "+" + more + " more", x + w - PAD - 40f, ly + 22f, Ui.TINY, Theme.textFaint());
		}
	}

	/** The player model through the GUI's entity renderer, which draws the player's features, so the cosmetics too. */
	private static void drawPlayer(DrawContext ctx, float x, float y, float w, float h, float yaw, float pitch) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) {
			Render2D.icon(ctx, Icons.SHIRT, x + w / 2f, y + h / 2f, 22f, Theme.textFaint());
			return;
		}
		// As the inventory does: the player's render state, fully lit, without outline or shadow.
		EntityRenderState state = mc.getEntityRenderDispatcher().getAndUpdateRenderState(mc.player, 1f);
		// The cosmetics are worn by the player: shown on the player even while you are a character.
		((MarkedRenderState) state).v1zir$setPlain(true);
		state.light = 0xF000F0;
		state.outlineColor = 0;
		state.shadowPieces.clear();
		if (state instanceof LivingEntityRenderState living) {
			living.bodyYaw = 180f + yaw;
			living.relativeHeadYaw = 0f;
			living.pitch = 0f;
			living.width = living.width / living.baseScale;
			living.height = living.height / living.baseScale;
			living.baseScale = 1f;
		}
		// Entity previews are placed in screen space: take the rectangle through the GUI's own transform.
		Matrix3x2f m = ctx.getMatrices();
		m.transformPosition(x, y, CORNER_A);
		m.transformPosition(x + w, y + h, CORNER_B);
		float scale = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
		float size = h * 0.4f * scale;
		ROTATION.rotationZ((float) Math.PI);
		CAMERA.rotationX(pitch * DEG);
		ROTATION.mul(CAMERA);
		TRANSLATION.set(0f, state.height / 2f + 0.05f, 0f);
		ctx.addEntity(state, size, TRANSLATION, ROTATION, CAMERA, (int) CORNER_A.x, (int) CORNER_A.y, (int) Math.ceil(CORNER_B.x),
			(int) Math.ceil(CORNER_B.y));
	}

	/**
	 * Chips for the shelves in one row, a dot on those with something worn; a row wider than the room scrolls sideways
	 * under the wheel, its chips fading at the edges, and keeps the chosen shelf's chip in view.
	 */
	private void renderChips(DrawContext ctx, CosmeticsModule module, float x, float y, float width, double mx, double my, float dt) {
		chipY = y;
		chipsX = x;
		chipsW = width;
		float total = 0f;
		for (int i = 0; i < SLOTS.length; i++) {
			float tw = chipWidth[i].width(Fonts.semibold(), SLOTS[i].title, Ui.SMALL);
			chipW[i] = tw + (SLOTS[i].worn(module) != null ? 30f : 22f);
			total += chipW[i] + (i > 0 ? 6f : 0f);
		}
		chipsTotal = total;
		float max = Math.max(0f, total - width);
		chipScrollTarget = Math.clamp(chipScrollTarget, 0f, max);
		chipScroll += (chipScrollTarget - chipScroll) * Math.min(1f, dt * 14f);
		boolean inRow = Ui.inside(mx, my, x, y, width, CHIP_H);
		ctx.enableScissor((int) Math.floor(x - 2f), (int) Math.floor(y - 2f), (int) Math.ceil(x + width + 2f), (int) Math.ceil(y + CHIP_H + 2f));
		float alpha = Render2D.alpha();
		float cx = x - chipScroll;
		float rowY = y;
		for (int i = 0; i < SLOTS.length; i++) {
			Shelf s = SLOTS[i];
			String label = s.title;
			boolean worn = s.worn(module) != null;
			chipX[i] = cx;
			// Chips half out of the row fade there.
			Render2D.setAlpha(alpha * (max > 0f ? Ui.edgeFade(cx, cx + chipW[i], x, x + width) : 1f));
			float hv = chipHover[i].target(inRow && Ui.inside(mx, my, cx, rowY, chipW[i], CHIP_H) ? 1f : 0f).get();
			float on = chipActive[i].target(s == slot ? 1f : 0f).get();
			Render2D.matte(ctx, cx, rowY, chipW[i], CHIP_H, CHIP_H / 2f, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(10 + 10 * hv)),
				ColorUtil.withAlpha(Theme.accent(), 60), on), Ui.LIT);
			Render2D.rim(ctx, cx, rowY, chipW[i], CHIP_H, CHIP_H / 2f, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(20 + 16 * hv)),
				ColorUtil.withAlpha(Theme.accent(), 180), on), Ui.LIT);
			Render2D.textMiddle(ctx, Fonts.semibold(), label, cx + 11f, rowY + CHIP_H / 2f, Ui.SMALL,
				ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(on, hv)));
			// A dot when something of this shelf is worn.
			if (worn) Render2D.circle(ctx, cx + chipW[i] - 11f, rowY + CHIP_H / 2f, 2.2f, Theme.accent());
			cx += chipW[i] + 6f;
		}
		Render2D.setAlpha(alpha);
		ctx.disableScissor();
		if (!chipsLaidOut) {
			// Opened on a shelf further along: its chip in view from the start.
			chipsLaidOut = true;
			showChip(slot.ordinal());
			chipScroll = chipScrollTarget;
		}
	}

	/** Scrolls the chips so the chosen shelf's chip is in view. */
	private void showChip(int i) {
		float left = chipX[i] + chipScroll - chipsX;
		if (left < chipScrollTarget) chipScrollTarget = Math.max(0f, left - 12f);
		else if (left + chipW[i] > chipScrollTarget + chipsW) chipScrollTarget = left + chipW[i] - chipsW + 12f;
	}

	/** The selected shelf's items: a card each, with a live picture, its name, and the accent when worn. */
	private void renderGrid(DrawContext ctx, CosmeticsModule module, double mx, double my, float pixels) {
		List<Object> items = slot.items();
		cols = gridW >= 360f ? 4 : gridW >= 250f ? 3 : 2;
		cardW = (gridW - CARD_GAP * (cols - 1)) / cols;
		int rows = (items.size() + cols - 1) / cols;
		float content = rows * (CARD_H + CARD_GAP) - CARD_GAP;
		scroll = scroller.update(content, gridH);
		boolean inView = Ui.inside(mx, my, gridX, gridY, gridW, gridH);
		double cmx = inView ? mx : -1000;
		double cmy = inView ? my : -1000;
		CosmeticMotion motion = CosmeticMotion.preview();
		ctx.enableScissor((int) Math.floor(gridX - 4f), (int) Math.floor(gridY), (int) Math.ceil(gridX + gridW + 4f), (int) Math.ceil(gridY + gridH));
		float alpha = Render2D.alpha();
		for (int i = 0; i < items.size(); i++) {
			Object item = items.get(i);
			float cx = gridX + (i % cols) * (cardW + CARD_GAP);
			float cy = gridY + (i / cols) * (CARD_H + CARD_GAP) - scroll;
			boolean hovered = Ui.inside(cmx, cmy, cx, cy, cardW, CARD_H);
			float hv = cardHover.computeIfAbsent(item, k -> new Anim(0f, 20f)).target(hovered ? 1f : 0f).get();
			boolean worn = item instanceof Wearable w ? module.wears(w)
				: item instanceof TextureCape c ? module.textureCape() == c
				: module.item(((Cosmetic) item).slot) == item;
			float on = cardOn.computeIfAbsent(item, k -> new Anim(0f, 14f)).target(worn ? 1f : 0f).get();
			if (cy + CARD_H < gridY || cy > gridY + gridH) continue;
			Render2D.setAlpha(alpha * Ui.edgeFade(cy, cy + CARD_H, gridY, gridY + gridH));
			float top = cy - hv * 1.5f;
			if (on > 0.01f) Render2D.shadow(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, 10f, ColorUtil.withAlpha(Theme.accent(), Math.round(40 * on)));
			Render2D.matte(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, ColorUtil.lerp(Theme.raised(), Theme.raisedLit(), Math.max(hv, on * 0.6f)), Ui.LIT);
			Render2D.rim(ctx, cx, top, cardW, CARD_H, Ui.CARD_RADIUS, ColorUtil.lerp(ColorUtil.withAlpha(0xFFFFFF, Math.round(18 + 22 * hv)),
				ColorUtil.withAlpha(Theme.accent(), 210), on), Ui.LIT);
			float iw = cardW - 8f;
			float ih = CARD_H - 22f;
			float turn = (float) Math.sin(clock * 0.8f + i) * (10f + 14f * hv);
			// Each picture grows into place in its turn.
			float in = appear.of(i);
			float px = cx + 4f + Appear.inset(iw, in);
			float py = top + 4f + Appear.inset(ih, in) + Appear.rise(in);
			float pw = iw - 2f * Appear.inset(iw, in);
			float ph = ih - 2f * Appear.inset(ih, in);
			String title;
			boolean drawn = false;
			if (item instanceof Wearable wearable) {
				title = wearable.title();
				// As your player wears it: worn on the back seen from behind, a tail from the side, the rest from the front.
				float yaw = switch (wearable.slot()) {
					case WINGS, BACKPACK -> 160f;
					case TAIL -> 120f;
					default -> 25f;
				} + turn;
				if (in > 0f) drawn = Previews.wearable(ctx, px, py, pw, ph, yaw, 10f, 0.92f, wearable, clock * 20f);
			} else if (item instanceof TextureCape cape) {
				title = cape.title();
				// The cape's outside, standing up in the card with a soft shadow, swaying a touch on hover.
				TextureCape.Image image = in > 0f ? cape.image() : null;
				if (image != null) {
					float ch = ph * 0.94f;
					float cw = ch * 10f / 16f;
					float ccx = px + (pw - cw) / 2f;
					float ccy = py + (ph - ch) / 2f - hv * 1.2f;
					Render2D.shadow(ctx, ccx, ccy, cw, ch, 2f, 6f, ColorUtil.withAlpha(0x000000, Math.round(90 * in)));
					int tint = Math.round(255f * in) << 24 | 0xFFFFFF;
					Render2D.image(ctx, image.setup(), ccx, ccy, cw, ch, 2f, tint, TextureCape.Image.U0, TextureCape.Image.V0, TextureCape.Image.U1,
						TextureCape.Image.V1, image.flags());
					drawn = true;
				}
			} else {
				Cosmetic cosmetic = (Cosmetic) item;
				title = cosmetic.title();
				float yaw = switch (cosmetic.slot) {
					case HAT -> 205f;
					case WINGS -> 12f;
					case CAPE -> 18f;
				} + turn;
				if (in > 0f) {
					TextureSetup image = CARDS[cosmetic.ordinal()].render(cosmetic, Math.round(iw * pixels), Math.round(ih * pixels), 0.86f, yaw, 14f, motion);
					int tint = Math.round(255f * in) << 24 | 0xFFFFFF;
					if (image != null) Render2D.image(ctx, image, px, py, pw, ph, 0f, tint, 0f, 1f, 1f, 0f, 0);
					drawn = image != null;
				}
			}
			if (!drawn) Render2D.icon(ctx, Icons.SHIRT, cx + cardW / 2f, top + 4f + ih / 2f, 12f, Theme.textFaint());
			else if (in < 1f) Render2D.icon(ctx, Icons.SHIRT, cx + cardW / 2f, top + 4f + ih / 2f, 12f, ColorUtil.fade(Theme.textFaint(), 1f - in));
			Render2D.textMiddle(ctx, Fonts.semibold(), fit(title, cardW - 26f), cx + 8f, top + CARD_H - 10f, Ui.SMALL,
				ColorUtil.lerp(Theme.textDim(), Theme.text(), Math.max(hv, on)));
			if (on > 0.01f) Render2D.icon(ctx, Icons.CHECK, cx + cardW - 10f, top + CARD_H - 10f, 6.5f, ColorUtil.fade(Theme.accent(), on));
		}
		Render2D.setAlpha(alpha);
		ctx.disableScissor();
		scroller.drawBar(ctx, gridX + gridW + 3f, gridY, gridH, content, inView);
	}

	/** The name cut to fit the card, with an ellipsis. */
	private static String fit(String text, float width) {
		if (Fonts.semibold().width(text, Ui.SMALL) <= width) return text;
		String cut = text;
		while (cut.length() > 1 && Fonts.semibold().width(cut + "…", Ui.SMALL) > width) cut = cut.substring(0, cut.length() - 1);
		return cut.stripTrailing() + "…";
	}

	private static float pixelScale() {
		ClickGuiModule gui = ModuleManager.get(ClickGuiModule.class);
		float scale = gui != null ? gui.scale.f() : 1f;
		return scale * (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
	}

	// ------------------------------------------------------------------ input

	boolean mouseClicked(double mx, double my, int button) {
		CosmeticsModule module = ModuleManager.get(CosmeticsModule.class);
		if (module == null) return false;
		if (Ui.inside(mx, my, powerX, powerY, powerW, 20f)) {
			module.toggle();
			return true;
		}
		if (Ui.inside(mx, my, gearX, gearY, GEAR, GEAR)) {
			openSettings.accept(module);
			return true;
		}
		if (!Ui.inside(mx, my, viewX, viewY, viewW, viewH)) return false;
		if (Ui.inside(mx, my, chipsX, chipY, chipsW, CHIP_H)) {
			for (int i = 0; i < SLOTS.length; i++) {
				if (!Ui.inside(mx, my, chipX[i], chipY, chipW[i], CHIP_H)) continue;
				if (slot != SLOTS[i]) {
					slot = SLOTS[i];
					shelf = i;
					scroller.reset();
					appear.restart();
				}
				showChip(i);
				return true;
			}
			return true;
		}
		if (Ui.inside(mx, my, previewX, previewY, previewW, previewH)) {
			dragging = true;
			dragX = mx;
			dragY = my;
			return true;
		}
		if (Ui.inside(mx, my, gridX, gridY, gridW, gridH)) {
			List<Object> items = slot.items();
			for (int i = 0; i < items.size(); i++) {
				float cx = gridX + (i % cols) * (cardW + CARD_GAP);
				float cy = gridY + (i / cols) * (CARD_H + CARD_GAP) - scroll;
				if (!Ui.inside(mx, my, cx, cy, cardW, CARD_H)) continue;
				if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) openSettings.accept(module);
				else {
					Object item = items.get(i);
					if (item instanceof Wearable wearable) module.toggle(wearable);
					else if (item instanceof TextureCape cape) module.toggle(cape);
					else module.toggle((Cosmetic) item);
					// Putting something on with the module off turns it on, so the choice shows.
					if (!module.isEnabled() && slot.worn(module) != null) module.toggle();
				}
				return true;
			}
		}
		return false;
	}

	void mouseDragged(double mx, double my) {
		if (!dragging) return;
		userYaw += (float) (mx - dragX) * 1.6f;
		userPitch = Math.max(-30f, Math.min(30f, userPitch + (float) (my - dragY) * 0.6f));
		dragX = mx;
		dragY = my;
	}

	void mouseReleased() {
		dragging = false;
	}

	void scroll(double amount) {
		// Over the chips (when they do not all fit), the wheel moves them sideways.
		if (chipsTotal > chipsW && Ui.inside(mouseX, mouseY, chipsX, chipY, chipsW, CHIP_H)) {
			chipScrollTarget -= (float) amount * 28f;
			return;
		}
		scroller.scroll(amount);
	}

	/** A shelf of the tab: bkclient's cosmetics of a slot and this mod's own of the matching slot. */
	private enum Shelf {
		HATS("Hats", Cosmetic.Slot.HAT, Wearable.Slot.HAT),
		WINGS("Wings", Cosmetic.Slot.WINGS, Wearable.Slot.WINGS),
		CAPES("Capes", Cosmetic.Slot.CAPE, null),
		BACK("Back", null, Wearable.Slot.BACKPACK),
		EARS("Ears", null, Wearable.Slot.EARS),
		TAILS("Tails", null, Wearable.Slot.TAIL),
		PAWS("Paws", null, Wearable.Slot.PAWS),
		STOCKINGS("Stockings", null, Wearable.Slot.STOCKINGS),
		HEADS("Heads", null, Wearable.Slot.HEAD);

		final String title;
		private final Cosmetic.Slot ours;
		private final Wearable.Slot theirs;
		private List<Object> items;
		private int itemsVersion = -1;

		Shelf(String title, Cosmetic.Slot ours, Wearable.Slot theirs) {
			this.title = title;
			this.ours = ours;
			this.theirs = theirs;
		}

		/** Its cards: bkclient's first, then this mod's own; the capes are bkclient's and your own pictures. */
		List<Object> items() {
			if (items == null || ours == Cosmetic.Slot.CAPE && itemsVersion != CustomCapes.version()) {
				itemsVersion = CustomCapes.version();
				List<Object> out = new ArrayList<>();
				if (theirs != null) out.addAll(Wearables.of(theirs));
				if (ours == Cosmetic.Slot.CAPE) out.addAll(TextureCape.all());
				else if (ours != null) out.addAll(Cosmetic.of(ours));
				items = List.copyOf(out);
			}
			return items;
		}

		/** The name of what is worn on it, or null. */
		String worn(CosmeticsModule module) {
			if (theirs != null) {
				Wearable w = module.wearable(theirs);
				if (w != null) return w.title();
			}
			if (ours == Cosmetic.Slot.CAPE) {
				TextureCape picture = module.textureCape();
				if (picture != null) return picture.title();
			}
			if (ours != null) {
				Cosmetic c = module.item(ours);
				if (c != null) return c.title();
			}
			return null;
		}
	}
}
