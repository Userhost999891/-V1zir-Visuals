package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/**
 * One of bkclient's inline HUD pills: a row of values after an icon, in one panel 18 tall, each value with an optional
 * icon of its own, its text and a dim suffix ("60 FPS"). With the chat open a value that can be copied shows a copy
 * icon when pointed at, and a click copies it (the icon turns into a green tick).
 * <p>
 * Ported from bkclient's InlineElement and InlineValue (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the layout, the sizes, the copy animation. Changes: this mod's renderer and settings.
 */
public abstract class BkInlineModule extends HudModule {
	private static final float BIG = 8f;
	private static final float SMALL = 7f;
	private static final int GREEN = 0xFF4ADE80;

	private final int icon;
	private final List<Value> values = new ArrayList<>();
	private final BkMotion motion = new BkMotion();
	private float mouseX = -1f;
	private float mouseY = -1f;

	protected BkInlineModule(String name, String description, float fx, float fy, int icon) {
		super(name, description, fx, fy);
		this.icon = icon;
		setSubCategory("Info");
		height = 18f;
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** One value of the pill. */
	protected final class Value {
		final BoolSetting shown;
		final int icon;
		String text = "?";
		String suffix;
		/** Text and dim parts taking turns (coordinates: "12", "x", " 64", "y"...), or null for text and suffix. */
		String[] segments;
		String copy = "";
		final Tween hover = new Tween(300L, 0f, Tween.SNAPPY);
		final Tween success = new Tween(500L, 0f, Tween.SIZE);
		long copiedAt;

		Value(String name, int icon, String suffix) {
			this.shown = add(new BoolSetting(name, true));
			this.icon = icon;
			this.suffix = suffix.isEmpty() ? "" : " " + suffix;
		}

		public void set(String text) {
			this.text = text;
			this.segments = null;
		}

		public void set(String text, String copy) {
			set(text);
			this.copy = copy;
		}

		public void segments(String copy, String... segments) {
			this.segments = segments;
			this.copy = copy;
		}

		float textWidth(SdfFont font) {
			if (segments != null) {
				float w = 0f;
				for (int i = 0; i < segments.length; i++) w += font.width(segments[i], i % 2 == 1 ? SMALL : BIG);
				return w;
			}
			return font.width(text, BIG) + 8f * Math.max(0f, hover.value()) + font.width(suffix, SMALL);
		}
	}

	protected final Value value(String name, int icon, String suffix) {
		Value v = new Value(name, icon, suffix);
		values.add(v);
		return v;
	}

	/** Refreshes the values (called before each frame's drawing). */
	protected abstract void refresh();

	@Override
	public boolean hasContent() {
		motion.update(true);
		return true;
	}

	private float contentWidth(SdfFont font) {
		float w = 0f;
		for (Value v : values) {
			if (!v.shown.on()) continue;
			w += (v.icon != 0 ? 11f : 0f) + v.textWidth(font) + 6f;
		}
		return w;
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		refresh();
		SdfFont font = Fonts.medium();
		boolean chat = mc.currentScreen instanceof ChatScreen;
		if (chat) {
			mouseX = (float) (mc.mouse.getX() * ctx.getScaledWindowWidth() / Math.max(1, mc.getWindow().getWidth()));
			mouseY = (float) (mc.mouse.getY() * ctx.getScaledWindowHeight() / Math.max(1, mc.getWindow().getHeight()));
		} else {
			mouseX = mouseY = -1f;
		}
		float w = motion.width(15f + contentWidth(font));
		float h = 18f;
		width = w;
		height = h;
		motion.update(true);
		if (!motion.push(ctx, x, y, w, h, 1f)) return;
		BkHud.panel(ctx, x, y, w, h);
		ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		int white = BkHud.white(1f);
		int dim = BkHud.white(0.5f);
		Render2D.icon(ctx, icon, x + 9f, y + 9f, 8.5f, white);
		float offset = 0f;
		long now = System.currentTimeMillis();
		for (Value v : values) {
			if (!v.shown.on()) continue;
			float iconOffset = v.icon != 0 ? 11f : 0f;
			float vx = x + 19f + offset;
			if (v.icon != 0) Render2D.icon(ctx, v.icon, vx + 4f, y + 9f, 8.5f, white);
			float tx = vx + iconOffset;
			boolean hovered = chat && !v.copy.isEmpty() && mouseX >= tx && mouseX <= tx + font.width(v.text, BIG) + 8f && mouseY >= y + 4f && mouseY <= y + 14f;
			if (!hovered || now - v.copiedAt > 1000L) v.copiedAt = 0L;
			float hover = v.hover.update(hovered);
			float success = v.success.update(v.copiedAt != 0L);
			float shift = 8f * Math.max(0f, hover);
			float total;
			if (v.segments != null) {
				float seg = 0f;
				for (int i = 0; i < v.segments.length; i++) {
					boolean small = i % 2 == 1;
					float size = small ? SMALL : BIG;
					Render2D.textMiddle(ctx, font, v.segments[i], tx + seg + shift, y + 9.5f, size, small ? dim : white);
					seg += font.width(v.segments[i], size);
				}
				total = seg;
			} else {
				float textWidth = font.width(v.text, BIG) + shift;
				Render2D.textMiddle(ctx, font, v.text, tx + shift, y + 9.5f, BIG, white);
				if (!v.suffix.isEmpty()) Render2D.textMiddle(ctx, font, v.suffix, tx + textWidth, y + 9.5f, SMALL, dim);
				total = textWidth + font.width(v.suffix, SMALL);
			}
			if (hover > 0.01f) {
				// The copy icon turns a quarter into a green tick once copied.
				Matrix3x2fStack m = ctx.getMatrices();
				float a = Math.min(1f, Math.max(0f, hover));
				m.pushMatrix();
				m.translate(tx + 3f, y + 9f);
				m.rotate((float) Math.toRadians(90f * success));
				Render2D.icon(ctx, Icons.COPY, 0f, 0f, 6.5f, BkHud.white(a * (1f - Math.min(1f, success))));
				m.popMatrix();
				m.pushMatrix();
				m.translate(tx + 3f, y + 9f);
				m.rotate((float) Math.toRadians(-90f + 90f * success));
				Render2D.icon(ctx, Icons.CHECK, 0f, 0f, 6.5f, BkHud.fade(GREEN, a * Math.min(1f, success)));
				m.popMatrix();
			}
			offset += iconOffset + total + 6f;
		}
		ctx.disableScissor();
		motion.pop(ctx);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0 || !(mc.currentScreen instanceof ChatScreen)) return false;
		SdfFont font = Fonts.medium();
		float x = x(mc.getWindow().getScaledWidth());
		float y = y(mc.getWindow().getScaledHeight());
		float offset = 0f;
		for (Value v : values) {
			if (!v.shown.on()) continue;
			float iconOffset = v.icon != 0 ? 11f : 0f;
			float tx = x + 19f + offset + iconOffset;
			if (!v.copy.isEmpty() && mx >= tx && mx <= tx + font.width(v.text, BIG) + 8f && my >= y + 4f && my <= y + 14f) {
				mc.keyboard.setClipboard(v.copy);
				v.copiedAt = System.currentTimeMillis();
				return true;
			}
			offset += iconOffset + v.textWidth(font) + 6f;
		}
		return false;
	}
}
