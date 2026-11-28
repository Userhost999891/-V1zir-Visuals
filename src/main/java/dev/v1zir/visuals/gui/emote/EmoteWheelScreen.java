package dev.v1zir.visuals.gui.emote;

import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The emote wheel: eight emotes round a circle, the one the mouse points at (from the middle outwards) lit and named
 * in the middle. Letting go of the wheel's key plays it, as does a click; choosing the emote that is playing stops it;
 * a right click or Escape closes the wheel. The mouse wheel turns the pages when there are more than eight.
 * <p>
 * Adapted from bkclient's EmoteWheelScreen (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): its layout, choosing by the pointer's angle, release to play and pages; drawn here with
 * the theme's glass and this mod's icons.
 */
public final class EmoteWheelScreen extends Screen {
	private static final int SLOTS = 8;
	private static final float RADIUS = 92f;
	private static final float TILE = 46f;
	/** Pointing closer to the middle than this chooses nothing. */
	private static final float DEAD_ZONE = 30f;

	private final int openKey;
	private final long openedAt = System.currentTimeMillis();
	private int page;
	private int hovered = -1;
	private float appear;

	public EmoteWheelScreen(int openKey) {
		super(Text.literal("Emotes"));
		this.openKey = openKey;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private static int pages() {
		return (Emote.ALL.size() + SLOTS - 1) / SLOTS;
	}

	@Nullable
	private Emote emoteAt(int slot) {
		int index = page * SLOTS + slot;
		return slot >= 0 && index < Emote.ALL.size() ? Emote.ALL.get(index) : null;
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// The world stays in view, only dimmed (render()).
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		appear = Math.min(1f, appear + 0.12f);
		float cx = width / 2f;
		float cy = height / 2f;
		float scale = 0.6f + 0.4f * appear;
		float dx = mouseX - cx;
		float dy = mouseY - cy;
		hovered = -1;
		if (Math.sqrt(dx * dx + dy * dy) > DEAD_ZONE) {
			double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0 + 180.0 / SLOTS;
			hovered = (int) (((angle % 360.0) + 360.0) % 360.0 / (360.0 / SLOTS)) % SLOTS;
			if (emoteAt(hovered) == null) hovered = -1;
		}
		// Let go of the key (once the wheel has been up a moment): the emote pointed at plays.
		if (openKey > 0 && System.currentTimeMillis() - openedAt > 250L && !keyDown(openKey)) {
			choose(hovered);
			return;
		}
		float alpha = appear;
		Render2D.setAlpha(alpha);
		Render2D.rect(ctx, 0f, 0f, width, height, 0x5F000000);
		float outer = RADIUS * scale + 38f;
		Render2D.shadow(ctx, cx - outer, cy - outer, outer * 2f, outer * 2f, outer, 18f, 0x66000000);
		Render2D.panel(ctx, cx - outer, cy - outer, outer * 2f, outer * 2f, outer);
		Emote playing = EmotePlayer.current();
		int accent = Theme.accent();
		for (int slot = 0; slot < SLOTS; slot++) {
			Emote emote = emoteAt(slot);
			if (emote == null) continue;
			double a = Math.toRadians(-90.0 + slot * 360.0 / SLOTS);
			float x = cx + (float) Math.cos(a) * RADIUS * scale - TILE / 2f;
			float y = cy + (float) Math.sin(a) * RADIUS * scale - TILE / 2f;
			boolean hot = slot == hovered;
			boolean active = emote == playing;
			float grow = hot ? 4f : 0f;
			int plate = active ? ColorUtil.withAlpha(accent, 120) : hot ? 0x46FFFFFF : 0x1AFFFFFF;
			Render2D.round(ctx, x - grow, y - grow, TILE + grow * 2f, TILE + grow * 2f, 12f, plate);
			if (hot || active) Render2D.outline(ctx, x - grow, y - grow, TILE + grow * 2f, TILE + grow * 2f, 12f, 1f, ColorUtil.withAlpha(accent, 200));
			int ink = ColorUtil.withAlpha(0xFFFFFF, hot || active ? 255 : 210);
			Render2D.icon(ctx, emote.icon, x + TILE / 2f, y + TILE / 2f, 20f + grow, ink);
		}
		SdfFont title = Fonts.semibold();
		SdfFont small = Fonts.medium();
		Emote shown = hovered >= 0 ? emoteAt(hovered) : playing;
		String label = shown != null ? shown.title : "Emotes";
		float tw = title.width(label, 9f);
		Render2D.text(ctx, title, label, cx - tw / 2f, cy - 9f, 9f, Theme.text());
		String hint = shown == null ? "Point at an emote" : shown == playing ? "Click to stop"
			: pages() > 1 ? "Scroll: page " + (page + 1) + "/" + pages() : "Release or click to play";
		float hw = small.width(hint, 6.5f);
		Render2D.text(ctx, small, hint, cx - hw / 2f, cy + 4f, 6.5f, Theme.textDim());
		Render2D.setAlpha(1f);
	}

	private boolean keyDown(int key) {
		return key >= 32 && key <= GLFW.GLFW_KEY_LAST && client != null
			&& GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
	}

	private void choose(int slot) {
		Emote emote = emoteAt(slot);
		close();
		if (emote != null) EmotePlayer.toggle(emote);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			choose(hovered);
			return true;
		}
		if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			close();
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (vertical != 0.0 && pages() > 1) {
			page = Math.floorMod(page + (vertical < 0.0 ? 1 : -1), pages());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		return super.keyPressed(input);
	}
}
