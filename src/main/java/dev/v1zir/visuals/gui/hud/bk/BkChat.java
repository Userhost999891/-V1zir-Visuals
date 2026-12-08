package dev.v1zir.visuals.gui.hud.bk;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.mixin.ChatHudAccessor;
import dev.v1zir.visuals.mixin.ChatScreenAccessor;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.hud.ChatModule;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.ui.ShapeElement;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import dev.v1zir.visuals.util.Tween;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.network.message.ChatVisibility;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The chat in bkclient's design, its Custom Chat: every message a rounded bubble, yours at the right in the accent
 * colour and the others' at the left in dark glass, each sliding in from its side with a small bounce, fading out
 * towards the top; with the chat open all of them, scrolled smoothly, and the input as a glass pill under them with a
 * send button. Links and commands in a message are clicked on its bubble.
 * <p>
 * Ported from bkclient's CustomChat and CustomChatModule (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the design, its sizes, colours and animations. Changes: this mod's fonts, icons and words;
 * the messages and the input are the game's own (its chat lines and text field, drawn anew); the message colours of
 * the text are kept; closed, it shows only the last ten seconds as the game's chat does; no emoji picker or direct
 * messages.
 */
public final class BkChat {
	private static final float MAX_WIDTH = 240f;
	private static final float PAD_H = 6f;
	private static final float PAD_V = 3f;
	private static final float GAP = 3f;
	private static final float INPUT_H = 20f;
	private static final float RADIUS = 6f;
	private static final float FONT = 6f;
	private static final float FEATHER = 15f;
	private static final float SEND_W = 34f;
	private static final float BUTTON_H = 16f;
	/** Half the game's hotbar, and the narrowest input worth stopping short of it for. */
	private static final float HOTBAR_HALF = 91f;
	private static final float MIN_INPUT = 120f;
	/** How long a message shows with the chat closed (ticks), as the game's chat. */
	private static final int SHOWN_TICKS = 200;

	private static ChatModule module;
	private static final Map<ChatHudLine, Bubble> BUBBLES = new IdentityHashMap<>();
	private static final List<Region> REGIONS = new ArrayList<>();
	private static final Tween INPUT = new Tween(200L, 0f, Tween.OUT_CUBIC);
	/** A wheel notch's push (pixels a second), how fast it dies away and how fast the bubbles follow (per second). */
	private static final float FLING = 512f;
	private static final float FRICTION = 7.7f;
	private static final float FOLLOW = 7.7f;
	private static float scroll;
	private static float targetScroll;
	/** Pixels a second. */
	private static float velocity;
	private static long lastFrame;
	private static float content;
	private static boolean follow = true;
	private static boolean seeded;
	private static float areaX;
	private static float areaY;
	private static float areaW;
	private static float areaH;
	/** The input's width: the chat's, or less so it stops short of the hotbar (area). */
	private static float inputW;
	private static float sendX = -1f;
	private static float sendY;

	private BkChat() {
	}

	private static ChatModule module() {
		if (module == null) module = ModuleManager.get(ChatModule.class);
		return module;
	}

	/** Whether the chat is drawn as bubbles (the Chat module is on). */
	public static boolean on() {
		ChatModule m = module();
		return m != null && m.isEnabled();
	}

	private record Span(int start, int end, int color, Style style) {
	}

	private record Region(float x, float y, float w, float h, Style style) {
	}

	/** One message as a bubble: its text and colours, whether it is yours, how it came in, its lines as laid out. */
	private static final class Bubble {
		final String text;
		final List<Span> spans = new ArrayList<>();
		final boolean own;
		final Tween entry = new Tween(200L, 0f, Tween.OUT_CUBIC);
		List<int[]> lines = List.of();
		float wrapAt = -1f;
		float size = -1f;
		float width;
		float height;
		boolean seen;

		Bubble(Text content, String username) {
			StringBuilder sb = new StringBuilder();
			content.visit((style, part) -> {
				TextColor color = style.getColor();
				int start = sb.length();
				sb.append(part);
				spans.add(new Span(start, sb.length(), color == null ? 0 : 0xFF000000 | color.getRgb(), style.getClickEvent() != null ? style : null));
				return Optional.empty();
			}, Style.EMPTY);
			text = sb.toString();
			own = !username.isEmpty() && text.startsWith("<" + username + ">");
		}

		/** Lays the text out in lines no wider than maxWidth (by words, a word too long by letters). */
		void layout(SdfFont font, float size, float maxWidth) {
			if (wrapAt == maxWidth && this.size == size) return;
			wrapAt = maxWidth;
			this.size = size;
			List<int[]> out = new ArrayList<>();
			int start = 0;
			int n = text.length();
			while (start < n) {
				int end = start;
				int lastSpace = -1;
				float w = 0f;
				while (end < n) {
					char c = text.charAt(end);
					if (c == '\n') break;
					float cw = font.width(String.valueOf(c), size);
					if (w + cw > maxWidth && end > start) break;
					if (c == ' ') lastSpace = end;
					w += cw;
					end++;
				}
				if (end < n && text.charAt(end) != '\n' && lastSpace > start) end = lastSpace + 1;
				out.add(new int[]{start, end});
				start = end < n && text.charAt(end) == '\n' ? end + 1 : end;
			}
			if (out.isEmpty()) out.add(new int[]{0, 0});
			lines = out;
			float widest = 0f;
			for (int[] line : out) widest = Math.max(widest, font.width(text.substring(line[0], line[1]).stripTrailing(), size));
			width = widest;
			float lineH = font.lineHeight(size) + 2f;
			height = Math.max(font.lineHeight(size) + 6f, out.size() * lineH + PAD_V * 2f);
		}
	}

	/** Where the chat sits: bkclient's 240 by 150 (at most 70% and 35% of the screen) at the bottom left, over the input. */
	private static void area(int sw, int sh) {
		ChatModule m = module();
		float wScale = m != null ? m.width.f() / 100f : 1f;
		float hScale = m != null ? m.height.f() / 100f : 1f;
		areaW = Math.min(Math.min(MAX_WIDTH, sw * 0.7f) * wScale, Math.max(80f, sw - 8f));
		areaH = Math.min(Math.min(150f, sh * 0.35f) * hScale, Math.max(40f, sh - 36f));
		areaX = 2f;
		areaY = sh - areaH - INPUT_H - 6f;
		// The input sits level with the hotbar: it stops short of it while that leaves a useful field.
		float beside = sw / 2f - HOTBAR_HALF - 6f - areaX;
		inputW = beside >= MIN_INPUT ? Math.min(areaW, beside) : areaW;
	}

	/** The bubbles, with the HUD (HudRenderer, in place of the game's chat). */
	public static void render(DrawContext ctx, int sw, int sh) {
		MinecraftClient mc = V1zir.mc();
		REGIONS.clear();
		if (mc.player == null || mc.options.getChatVisibility().getValue() == ChatVisibility.HIDDEN) return;
		ChatModule m = module();
		area(sw, sh);
		boolean open = mc.currentScreen instanceof ChatScreen;
		INPUT.curve(open ? Tween.BACK_OUT : Tween.OUT_CUBIC);
		INPUT.update(open);
		List<ChatHudLine> lines = ((ChatHudAccessor) mc.inGameHud.getChatHud()).v1zir$messages();
		String username = mc.getSession().getUsername();
		SdfFont font = Fonts.medium();
		float size = FONT * (m != null ? m.textSize.f() / 100f : 1f);
		float maxText = areaW - PAD_H * 2f - 10f;
		int now = mc.inGameHud.getTicks();
		// The bubbles of the messages, oldest first; those of messages gone from the chat are dropped.
		for (Bubble b : BUBBLES.values()) b.seen = false;
		List<Bubble> shown = new ArrayList<>();
		List<Integer> ages = new ArrayList<>();
		for (int i = lines.size() - 1; i >= 0; i--) {
			ChatHudLine line = lines.get(i);
			int age = now - line.creationTick();
			Bubble b = BUBBLES.get(line);
			if (b == null) {
				b = new Bubble(line.content(), username);
				// What was there before (a world joined, a message older than a moment) is just there, not coming in.
				if (!seeded || age > 40 || m == null || !m.animate.on()) b.entry.snap(1f);
				BUBBLES.put(line, b);
			}
			b.seen = true;
			if (!open && m != null && m.hideOld.on() && age > SHOWN_TICKS) continue;
			b.layout(font, size, maxText);
			shown.add(b);
			ages.add(age);
		}
		seeded = true;
		BUBBLES.values().removeIf(b -> !b.seen);
		float total = 0f;
		for (Bubble b : shown) total += b.height + GAP;
		content = total;
		float min = Math.min(0f, areaH - total);
		if (!open) {
			follow = true;
			velocity = 0f;
		}
		// By the frame's time, so the wheel's push dies away and the bubbles follow alike at any frame rate.
		long frame = System.nanoTime();
		float dt = lastFrame == 0L ? 0f : Math.min((frame - lastFrame) / 1.0e9f, 0.1f);
		lastFrame = frame;
		float decay = (float) Math.exp(-FRICTION * dt);
		targetScroll += velocity * (1f - decay) / FRICTION;
		velocity *= decay;
		if (Math.abs(velocity) < 30f) velocity = 0f;
		if (follow) targetScroll = min;
		targetScroll = Math.max(min, Math.min(0f, targetScroll));
		if (targetScroll <= min + 1f) follow = true;
		scroll += (targetScroll - scroll) * (1f - (float) Math.exp(-FOLLOW * dt));
		if (Math.abs(scroll - targetScroll) < 0.1f) scroll = targetScroll;
		float drawY = areaY + scroll;
		ctx.enableScissor((int) Math.floor(areaX), (int) Math.floor(areaY - FEATHER), (int) Math.ceil(areaX + areaW), (int) Math.ceil(areaY + areaH + FEATHER));
		boolean glass = Theme.style() == Theme.Style.GLASS;
		for (int i = 0; i < shown.size(); i++) {
			Bubble b = shown.get(i);
			float h = b.height;
			if (drawY + h < areaY - FEATHER || drawY > areaY + areaH + FEATHER) {
				drawY += h + GAP;
				continue;
			}
			// Closed, a message fades over its last second as the game's chat lets it go.
			float life = 1f;
			if (!open && m != null && m.hideOld.on()) life = Math.max(0f, Math.min(1f, (SHOWN_TICKS - ages.get(i)) / 20f));
			float p = b.entry.update(1f);
			float inv = 1f - p;
			float bubbleW = b.width + PAD_H * 2f;
			float slide = (bubbleW + 8f) * inv * (b.own ? 1f : -1f);
			float pulse = 1f + 0.05f * (float) Math.sin(p * Math.PI * 2.5) * inv;
			float bx = (b.own && m != null && m.ownRight.on() ? areaX + areaW - bubbleW - 4f : areaX + 4f) + slide;
			float by = drawY + h * 0.25f * inv;
			float fade = Math.max(0f, Math.min(1f, (by + h - (areaY - FEATHER)) / (FEATHER * 2f))) * life;
			if (fade > 0.004f) {
				int bg = b.own ? ColorUtil.withAlpha(Theme.accent(), Math.round(200f * fade)) : ColorUtil.withAlpha(0x28282D, Math.round(220f * fade));
				Matrix3x2fStack mx = ctx.getMatrices();
				mx.pushMatrix();
				mx.translate(bx + bubbleW / 2f, by + h / 2f);
				mx.scale(pulse, pulse);
				mx.translate(-(bx + bubbleW / 2f), -(by + h / 2f));
				if (glass) {
					// Glass fades as a whole: a thinner tint would only turn it into lighter, clearer glass.
					float was = Render2D.alpha();
					Render2D.setAlpha(was * fade);
					Render2D.glass(ctx, bx, by, bubbleW, h, RADIUS, 0, ShapeElement.FILL | ShapeElement.MATTE | ShapeElement.FROSTED,
						b.own ? ColorUtil.withAlpha(Theme.accent(), 200) : Theme.frostTint());
					Render2D.setAlpha(was);
				} else Render2D.round(ctx, bx, by, bubbleW, h, RADIUS, bg);
				mx.popMatrix();
				int base = b.own ? BkHud.white(230f / 255f * fade) : BkHud.white(200f / 255f * fade);
				float ty = by + PAD_V + 1f;
				float lineH = font.lineHeight(size) + 2f;
				for (int[] line : b.lines) {
					drawLine(ctx, font, b, line[0], line[1], bx + PAD_H, ty, size, base, fade, open);
					ty += lineH;
				}
			}
			drawY += h + GAP;
		}
		ctx.disableScissor();
	}

	/** One line of a bubble, each part in its own colour (white where the message gives none); links become clickable. */
	private static void drawLine(DrawContext ctx, SdfFont font, Bubble b, int from, int to, float x, float y, float size, int base,
								 float fade, boolean open) {
		float cx = x;
		for (Span span : b.spans) {
			int a = Math.max(from, span.start());
			int e = Math.min(to, span.end());
			if (a >= e) continue;
			String part = b.text.substring(a, e);
			int color = span.color() == 0 || b.own ? base : BkHud.fade(span.color(), fade);
			float w = Render2D.text(ctx, font, part, cx, y, size, color);
			if (open && span.style() != null) REGIONS.add(new Region(cx, y, w, font.lineHeight(size), span.style()));
			cx += w;
		}
	}

	/** The input under the bubbles while the chat is open: a glass pill round the game's own text field, and Send. */
	public static void renderInput(DrawContext ctx, ChatScreen screen) {
		float a = Math.max(0f, INPUT.value());
		sendX = -1f;
		if (a <= 0.004f) return;
		area(screen.width, screen.height);
		float y = areaY + areaH + 4f + (1f - Math.min(1f, a)) * 12f;
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(areaX + inputW / 2f, y + INPUT_H / 2f);
		m.scale(a, a);
		m.translate(-(areaX + inputW / 2f), -(y + INPUT_H / 2f));
		BkHud.panel(ctx, areaX, y, inputW, INPUT_H, 10f, false);
		float bx = areaX + inputW - SEND_W - 3f;
		float by = y + (INPUT_H - BUTTON_H) / 2f;
		Render2D.round(ctx, bx, by, SEND_W, BUTTON_H, 7f, ColorUtil.withAlpha(Theme.accent(), Math.round(162f * Math.min(1f, a))));
		Render2D.icon(ctx, Icons.SEND_HORIZONTAL, bx + SEND_W / 2f, by + BUTTON_H / 2f, 9f, BkHud.white(200f / 255f));
		m.popMatrix();
		sendX = bx;
		sendY = by;
	}

	/** Lays the chat screen's text field into the pill (ScreenEvents.AFTER_INIT). */
	public static void layoutField(ChatScreen screen) {
		area(screen.width, screen.height);
		TextFieldWidget field = ((ChatScreenAccessor) screen).v1zir$chatField();
		if (field == null) return;
		field.setX(Math.round(areaX + 10f));
		field.setY(Math.round(areaY + areaH + 4f + (INPUT_H - 8f) / 2f));
		field.setWidth(Math.round(inputW - 10f - SEND_W - 9f));
	}

	/** A click with the chat open: Send, or a link or command in a bubble; true if it was used. */
	public static boolean click(ChatScreen screen, double mx, double my, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
		if (sendX >= 0f && mx >= sendX && mx <= sendX + SEND_W && my >= sendY && my <= sendY + BUTTON_H) {
			TextFieldWidget field = ((ChatScreenAccessor) screen).v1zir$chatField();
			String text = field != null ? field.getText() : "";
			if (!text.isBlank()) screen.sendMessage(text, true);
			V1zir.mc().setScreen(null);
			return true;
		}
		for (Region r : REGIONS) {
			if (mx >= r.x() && mx <= r.x() + r.w() && my >= r.y() && my <= r.y() + r.h()) {
				((ChatScreenAccessor) screen).v1zir$handleClickEvent(r.style(), false);
				return true;
			}
		}
		return false;
	}

	/** The wheel over the bubbles scrolls them; true if it was used. */
	public static boolean scroll(double mx, double my, double amount) {
		if (content <= areaH || mx < areaX || mx > areaX + areaW || my < areaY || my > areaY + areaH + INPUT_H + 4f) return false;
		velocity += (float) (amount * FLING);
		if (amount > 0) follow = false;
		return true;
	}
}
