package dev.v1zir.visuals.gui.emote;

import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The emote wheel: eight emotes round a circle, each tile showing your own player doing it over and over, the one the
 * mouse points at (from the middle outwards) lit, grown and played large in the middle with its name. Letting go of
 * the wheel's key plays it, as does a click; choosing the emote that is playing stops it; a right click or Escape
 * closes the wheel. The mouse wheel turns the pages when there are more than eight. It shrinks to fit small windows.
 * <p>
 * Adapted from bkclient's EmoteWheelScreen (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): its layout, choosing by the pointer's angle, release to play and pages; drawn here with
 * the theme's glass, with the players in the tiles instead of bkclient's pictures.
 */
public final class EmoteWheelScreen extends Screen {
	private static final int SLOTS = 8;
	private static final float RADIUS = 104f;
	private static final float TILE_W = 52f;
	private static final float TILE_H = 64f;
	/** The middle: a larger player doing the emote pointed at. */
	private static final float MIDDLE = 46f;
	/** Pointing closer to the middle than this chooses nothing. */
	private static final float DEAD_ZONE = 34f;
	private static final float DEG = (float) (Math.PI / 180.0);

	private final int openKey;
	private final long openedAt = System.currentTimeMillis();
	private int page;
	private int hovered = -1;
	private float appear;
	private final Anim[] grow = new Anim[SLOTS];
	private final Anim middleFade = new Anim(0f, 10f);
	/** One of each per preview (the tiles and the middle): they are drawn later in the frame, from what they hold. */
	private final EmotePose[] poses = new EmotePose[SLOTS + 1];
	private final Quaternionf[] rotations = new Quaternionf[SLOTS + 1];
	private final Quaternionf[] cameras = new Quaternionf[SLOTS + 1];
	private final Vector3f[] translations = new Vector3f[SLOTS + 1];
	private final Vector2f cornerA = new Vector2f();
	private final Vector2f cornerB = new Vector2f();

	public EmoteWheelScreen(int openKey) {
		super(Text.literal("Emotes"));
		this.openKey = openKey;
		for (int i = 0; i < SLOTS; i++) grow[i] = new Anim(0f, 14f);
		for (int i = 0; i <= SLOTS; i++) {
			poses[i] = new EmotePose();
			rotations[i] = new Quaternionf();
			cameras[i] = new Quaternionf();
			translations[i] = new Vector3f();
		}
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
		float outer = RADIUS + TILE_H / 2f + 12f;
		// Smaller windows get a smaller wheel.
		float fit = Math.min(1f, (Math.min(width, height) - 16f) / (outer * 2f));
		float scale = fit * (0.7f + 0.3f * Anim.easeOutCubic(appear));
		float dx = (mouseX - cx) / scale;
		float dy = (mouseY - cy) / scale;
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
		Render2D.rect(ctx, 0f, 0f, width, height, 0x66000000);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		m.scale(scale, scale);
		Render2D.shadow(ctx, -outer, -outer, outer * 2f, outer * 2f, outer, 22f, 0x70000000);
		Render2D.panel(ctx, -outer, -outer, outer * 2f, outer * 2f, outer);
		int accent = Theme.accent();
		// A soft light in the direction pointed at.
		if (hovered >= 0) {
			double a = Math.toRadians(-90.0 + hovered * 360.0 / SLOTS);
			float hx = (float) Math.cos(a) * RADIUS;
			float hy = (float) Math.sin(a) * RADIUS;
			Render2D.glow(ctx, hx - 30f, hy - 30f, 60f, 60f, 30f, 28f, ColorUtil.withAlpha(accent, 70), ColorUtil.withAlpha(accent, 70));
		}
		Emote playing = EmotePlayer.current();
		float seconds = (System.currentTimeMillis() - openedAt) / 1000f;
		for (int slot = 0; slot < SLOTS; slot++) {
			Emote emote = emoteAt(slot);
			if (emote == null) continue;
			double a = Math.toRadians(-90.0 + slot * 360.0 / SLOTS);
			float tx = (float) Math.cos(a) * RADIUS;
			float ty = (float) Math.sin(a) * RADIUS;
			boolean hot = slot == hovered;
			boolean active = emote == playing;
			float g = grow[slot].target(hot ? 1f : 0f).get();
			float w = TILE_W * (1f + 0.12f * g);
			float h = TILE_H * (1f + 0.12f * g);
			float x = tx - w / 2f;
			float y = ty - h / 2f;
			int plate = active ? ColorUtil.withAlpha(accent, 90) : ColorUtil.withAlpha(0xFFFFFF, Math.round(18 + 30 * g));
			if (g > 0.01f) Render2D.shadow(ctx, x, y, w, h, 12f, 10f, ColorUtil.withAlpha(accent, Math.round(80 * g)));
			Render2D.round(ctx, x, y, w, h, 12f, plate);
			Render2D.outline(ctx, x, y, w, h, 12f, 1f, hot || active ? ColorUtil.withAlpha(accent, 210) : 0x24FFFFFF);
			// The player doing it (each tile at its own point of the loop), coming in round the wheel one tile after
			// another as it opens; its name under it, and a small icon.
			float in = Math.clamp((seconds - 0.05f - slot * 0.035f) / 0.22f, 0f, 1f);
			in = in * in * (3f - 2f * in);
			if (in > 0f) {
				float iw = (w - 6f) * 0.1f * (1f - in);
				float ih = (h - 13f) * 0.1f * (1f - in);
				preview(ctx, slot, emote, seconds + slot * 0.37f, x + 3f + iw, y + 2f + ih + 2.5f * (1f - in), w - 6f - 2f * iw, h - 13f - 2f * ih, 20f);
			}
			SdfFont small = Fonts.semibold();
			float nw = small.width(emote.title, 5.5f);
			Render2D.text(ctx, small, emote.title, tx - nw / 2f, y + h - 9.5f, 5.5f, hot || active ? Theme.text() : Theme.textDim());
			Render2D.icon(ctx, emote.icon, x + 8f, y + 8f, 6.5f, ColorUtil.withAlpha(hot || active ? accent : 0xFFFFFF, 200));
		}
		// The middle: the emote pointed at (or playing), large, with its name and what a click does.
		Emote shown = hovered >= 0 ? emoteAt(hovered) : playing;
		float mid = middleFade.target(shown != null ? 1f : 0f).get();
		Render2D.round(ctx, -MIDDLE, -MIDDLE, MIDDLE * 2f, MIDDLE * 2f, MIDDLE, 0x26000000);
		if (shown != null && mid > 0.02f) {
			Render2D.setAlpha(alpha * mid);
			preview(ctx, SLOTS, shown, seconds, -MIDDLE * 0.7f, -MIDDLE * 0.92f, MIDDLE * 1.4f, MIDDLE * 1.3f, 30f);
			Render2D.setAlpha(alpha);
		}
		SdfFont title = Fonts.semibold();
		SdfFont font = Fonts.medium();
		String label = shown != null ? shown.title : "Emotes";
		float tw = title.width(label, 8.5f);
		Render2D.text(ctx, title, label, -tw / 2f, MIDDLE * 0.5f, 8.5f, Theme.text());
		String hint = shown == null ? "Point at an emote" : shown == playing ? "Click to stop"
			: pages() > 1 ? "Scroll: page " + (page + 1) + "/" + pages() : "Release or click";
		float hw = font.width(hint, 5.5f);
		Render2D.text(ctx, font, hint, -hw / 2f, MIDDLE * 0.5f + 10f, 5.5f, Theme.textDim());
		m.popMatrix();
		Render2D.setAlpha(1f);
	}

	/**
	 * Your player in (x, y, w, h), doing the emote t seconds into it (the ones that end start again after a pause),
	 * turned yaw degrees from facing you, lit as in the inventory. The GUI draws it later in the frame, from the
	 * state, pose and rotations of its own index.
	 */
	private void preview(DrawContext ctx, int index, Emote emote, float t, float x, float y, float w, float h, float yaw) {
		if (client == null || client.player == null) return;
		float time = emote.loop ? t : Math.min(t % (emote.length + 0.6f), emote.length);
		EntityRenderState state = client.getEntityRenderDispatcher().getAndUpdateRenderState(client.player, 1f);
		// The emotes are the player's: shown on the player even while you are a character.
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
			// Standing still whatever the player is doing.
			living.limbSwingAnimationProgress = 0f;
			living.limbSwingAmplitude = 0f;
		}
		if (state instanceof ArmedEntityRenderState armed) armed.handSwingProgress = 0f;
		EmotePose pose = poses[index];
		pose.show(emote, emote.loop ? emote.wrap(time) : time);
		((MarkedRenderState) state).v1zir$setEmote(pose);
		// Entity previews are placed in screen space: take the rectangle through the GUI's own transform.
		Matrix3x2fStack m = ctx.getMatrices();
		m.transformPosition(x, y, cornerA);
		m.transformPosition(x + w, y + h, cornerB);
		float scale = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
		float size = h * 0.42f * scale;
		Quaternionf rotation = rotations[index];
		Quaternionf camera = cameras[index];
		rotation.rotationZ((float) Math.PI);
		camera.rotationX(8f * DEG);
		rotation.mul(camera);
		translations[index].set(0f, state.height / 2f + 0.06f, 0f);
		ctx.addEntity(state, size, translations[index], rotation, camera, (int) cornerA.x, (int) cornerA.y,
			(int) Math.ceil(cornerB.x), (int) Math.ceil(cornerB.y));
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
