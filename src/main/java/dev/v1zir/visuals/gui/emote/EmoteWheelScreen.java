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
 * The emote wheel: a ring of eight glass pills round a dark disc, each with its emote's icon, unfolding one after
 * another as the wheel opens. The pill the mouse points at (from the middle outwards) lifts out in the accent, a
 * pointer on the disc's rim turns towards it, and in the disc your own player does that emote, with its name. Letting
 * go of the wheel's key plays it, as does a click; choosing the emote that is playing stops it; a right click or
 * Escape closes the wheel. The mouse wheel turns the pages (dots under the name) when there are more than eight. It
 * shrinks to fit small windows.
 * <p>
 * Adapted from bkclient's EmoteWheelScreen (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): choosing by the pointer's angle, release to play and pages; the design is this mod's own.
 */
public final class EmoteWheelScreen extends Screen {
	private static final int SLOTS = 8;
	/** The ring's outer radius and the pills' thickness. */
	private static final float OUTER = 118f;
	private static final float THICK = 26f;
	/** Degrees between a pill's two round ends' centres (the ends add the rest of its eighth, less a small gap). */
	private static final float SPAN = 28f;
	/** The middle disc: your player doing the emote pointed at. */
	private static final float CENTER = 62f;
	/** Pointing closer to the middle than this chooses nothing. */
	private static final float DEAD_ZONE = 40f;
	private static final float DEG = (float) (Math.PI / 180.0);

	private final int openKey;
	private final long openedAt = System.currentTimeMillis();
	private int page;
	private int hovered = -1;
	private final Anim[] grow = new Anim[SLOTS];
	private final Anim middleFade = new Anim(0f, 10f);
	private final Anim pointer = new Anim(0f, 14f);
	/** Where the pointer on the disc's rim points, degrees clockwise from twelve o'clock (eased round). */
	private float pointerAngle;
	private long lastFrame;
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
		float seconds = (System.currentTimeMillis() - openedAt) / 1000f;
		float open = ease(Math.clamp(seconds / 0.24f, 0f, 1f));
		float cx = width / 2f;
		float cy = height / 2f;
		float outer = OUTER + 16f;
		// Smaller windows get a smaller wheel.
		float fit = Math.min(1f, (Math.min(width, height) - 16f) / (outer * 2f));
		float scale = fit * (0.9f + 0.1f * open);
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
		long now = System.nanoTime();
		float dt = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1.0e9f);
		lastFrame = now;
		Render2D.setAlpha(open);
		Render2D.rect(ctx, 0f, 0f, width, height, 0x70000000);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		m.scale(scale, scale);
		int accent = Theme.accent();
		// A soft dark pool under the ring, and two hairline guides round it.
		Render2D.shadow(ctx, -outer, -outer, outer * 2f, outer * 2f, outer, 26f, 0x5C000000);
		Render2D.ring(ctx, 0f, 0f, OUTER + 10f, 1f, 0x1AFFFFFF);
		Render2D.ring(ctx, 0f, 0f, OUTER - THICK - 9f, 1f, 0x14FFFFFF);
		Emote playing = EmotePlayer.current();
		// The pills round the ring, unfolding one after another as the wheel opens.
		for (int slot = 0; slot < SLOTS; slot++) {
			Emote emote = emoteAt(slot);
			float in = ease(Math.clamp((seconds - 0.03f - slot * 0.035f) / 0.2f, 0f, 1f));
			float g = grow[slot].target(slot == hovered ? 1f : 0f).get();
			if (in <= 0f) continue;
			boolean active = emote != null && emote == playing;
			float radius = OUTER + 6f * g;
			float thick = THICK + 5f * g;
			float sweep = SPAN * in;
			int base = emote == null ? 0x30141418 : 0xD8141419;
			int fill = active ? ColorUtil.lerp(base, ColorUtil.withAlpha(accent, 150), 0.6f) : base;
			fill = ColorUtil.lerp(fill, ColorUtil.withAlpha(accent, 235), g);
			m.pushMatrix();
			m.rotate((slot * (360f / SLOTS) - SPAN / 2f) * DEG);
			if (g > 0.01f) Render2D.arc(ctx, 0f, 0f, radius + 5f, thick + 10f, sweep / 360f, ColorUtil.withAlpha(accent, Math.round(55 * g)));
			Render2D.arc(ctx, 0f, 0f, radius, thick, sweep / 360f, fill);
			// The glass's lit outer edge.
			Render2D.arc(ctx, 0f, 0f, radius, 1.2f, sweep / 360f, ColorUtil.withAlpha(0xFFFFFF, Math.round(36 + 70 * g)));
			m.popMatrix();
			if (emote == null) continue;
			double a = Math.toRadians(-90.0 + slot * 360.0 / SLOTS);
			float r = radius - thick / 2f;
			float ix = (float) Math.cos(a) * r;
			float iy = (float) Math.sin(a) * r;
			int iconColor = ColorUtil.withAlpha(0xFFFFFF, Math.round((g > 0.5f || active ? 255 : 205) * in));
			Render2D.icon(ctx, emote.icon, ix, iy, 11f + 2.5f * g, iconColor);
			// A dot on the one playing.
			if (active) Render2D.circle(ctx, ix, iy + 10f + g, 1.6f, ColorUtil.withAlpha(0xFFFFFF, Math.round(230 * in)));
		}
		// The middle: a dark disc with a pointer of the accent on its rim, turning to where you point.
		float disc = CENTER * (0.86f + 0.14f * open);
		Render2D.circle(ctx, 0f, 0f, disc + 1f, 0x2EFFFFFF);
		Render2D.circle(ctx, 0f, 0f, disc, 0xEB0D0D11);
		float point = pointer.target(hovered >= 0 ? 1f : 0f).get();
		if (hovered >= 0) {
			float target = hovered * (360f / SLOTS);
			float diff = ((target - pointerAngle) % 360f + 540f) % 360f - 180f;
			pointerAngle += diff * Math.min(1f, dt * 16f);
		}
		if (point > 0.01f) {
			m.pushMatrix();
			m.rotate((pointerAngle - 18f) * DEG);
			Render2D.arc(ctx, 0f, 0f, disc + 5f, 3f, 36f / 360f, ColorUtil.withAlpha(accent, Math.round(230 * point)));
			m.popMatrix();
		}
		// The emote pointed at (or playing), your player doing it, its name and what a click does.
		Emote shown = hovered >= 0 ? emoteAt(hovered) : playing;
		float mid = middleFade.target(shown != null ? 1f : 0f).get();
		float stage = ease(Math.clamp((seconds - 0.12f) / 0.22f, 0f, 1f));
		if (shown != null && mid > 0.02f && stage > 0f) {
			float pw = disc * 1.2f;
			float ph = disc * 1.18f;
			float inset = 0.1f * (1f - stage);
			preview(ctx, SLOTS, shown, seconds, -pw / 2f + pw * inset, -disc * 0.92f + ph * inset, pw * (1f - 2f * inset), ph * (1f - 2f * inset), 24f);
		} else {
			Render2D.icon(ctx, dev.v1zir.visuals.render.font.Icons.SMILE, 0f, -disc * 0.28f, 22f, ColorUtil.withAlpha(0xFFFFFF, 60));
		}
		SdfFont title = Fonts.semibold();
		SdfFont font = Fonts.medium();
		String label = shown != null ? shown.title : "Emotes";
		float tw = title.width(label, 8f);
		Render2D.text(ctx, title, label, -tw / 2f, disc * 0.36f, 8f, Theme.text());
		String hint = shown == null ? "Point at an emote" : shown == playing ? "Click to stop" : "Release or click";
		float hw = font.width(hint, 5.3f);
		Render2D.text(ctx, font, hint, -hw / 2f, disc * 0.36f + 10f, 5.3f, Theme.textDim());
		// The pages, as dots, when there are more than one (the mouse wheel turns them).
		int pages = pages();
		if (pages > 1) {
			float dotsW = (pages - 1) * 6f;
			for (int i = 0; i < pages; i++) {
				Render2D.circle(ctx, -dotsW / 2f + i * 6f, disc * 0.36f + 21f, i == page ? 1.8f : 1.3f,
					i == page ? ColorUtil.withAlpha(accent, 230) : 0x66FFFFFF);
			}
		}
		m.popMatrix();
		Render2D.setAlpha(1f);
	}

	private static float ease(float t) {
		return 1f - (1f - t) * (1f - t) * (1f - t);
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
