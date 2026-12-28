package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.ChunkAnimatorModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL20;

/**
 * Chunk Animator: each chunk section comes in over a moment after it first shows, rising from below, dropping from
 * above or sliding in from further away, and settles where it belongs. Sections that load close to the player (inside
 * the game's own no-fade radius) stay still, so the ground under you never moves; a section is moved only while it
 * comes in, never again on a block change.
 *
 * <p>Two renderers, one look. The game's: each section's draw has its own model-view matrix, which is moved here while
 * it comes in (ChunkAnimatorMixin); when the section first showed is the time the game keeps for its chunk fade
 * (BuiltChunkMixin). Sodium's: its chunk shader already has the time each section first showed, for the same fade; the
 * shader is given a few lines that move a section's vertices by that time (patch, SodiumShaderLoaderMixin), and one
 * uniform with the settings each pass (sodiumPass, SodiumShaderInterfaceMixin). The way it is done follows bkclient's
 * Chunk Animator; the code is this mod's own.
 */
public final class ChunkAnimation {
	/** Squared distance from the camera inside which a section that loads stays still (the game's no-fade radius). */
	private static final double STILL_RADIUS_SQ = 768.0;
	private static final String UNIFORM = "u_V1zirChunkAnim";
	/** The line of Sodium's chunk vertex shader that places a vertex in the world, and the time data it keeps. */
	private static final String SODIUM_POSITION = "vec3 position = _vert_position + translation;";

	private static boolean active;
	private static int style;
	private static int easing;
	private static float durationMs = 800f;
	private static float distance = 12f;
	private static long now;
	private static double camX;
	private static double camY;
	private static double camZ;
	private static boolean warned;
	/** Sections the game's renderer moved in the last frame, and in the one being drawn (tests). */
	private static int moved;
	private static int moving;

	private ChunkAnimation() {
	}

	/** A built chunk section of the game's renderer, as BuiltChunkMixin makes it. */
	public interface Section {
		/** When the section first showed since it was last cleared (Util.getMeasuringTimeMs), 0 before that. */
		long v1zir$shownAt();

		/** The shownAt this section's coming in was decided for (0: not yet). */
		long v1zir$decidedFor();

		void v1zir$decide(long shownAt, boolean moves);

		/** Whether the section is still coming in. */
		boolean v1zir$moves();
	}

	/** The settings, read once a frame (or once a Sodium pass). */
	private static void read() {
		ChunkAnimatorModule module = ModuleManager.get(ChunkAnimatorModule.class);
		active = module != null && module.isEnabled();
		if (!active) return;
		style = module.style.index();
		easing = module.easing.index();
		durationMs = Math.max(50f, module.duration.f() * 1000f);
		distance = module.distance.f();
	}

	// The game's renderer.

	/** Render thread, before the game lays out the sections' draws: the time, the camera and the settings. */
	public static void beginVanilla() {
		read();
		moved = moving;
		moving = 0;
		if (!active) return;
		now = Util.getMeasuringTimeMs();
		Vec3d camera = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
		camX = camera.x;
		camY = camera.y;
		camZ = camera.z;
	}

	/** The model-view matrix of one section's draws: moved while the section comes in. */
	public static Matrix4fc vanilla(Matrix4fc modelView, ChunkBuilder.BuiltChunk chunk) {
		if (!active || !(chunk instanceof Section section)) return modelView;
		long shownAt = section.v1zir$shownAt();
		if (shownAt == 0L) return modelView;
		BlockPos origin = chunk.getOrigin();
		double dx = origin.getX() + 8.0 - camX;
		double dz = origin.getZ() + 8.0 - camZ;
		if (section.v1zir$decidedFor() != shownAt) {
			// Decided once per load, at its first frame: close sections stay still.
			double dy = origin.getY() + 8.0 - camY;
			section.v1zir$decide(shownAt, dx * dx + dy * dy + dz * dz >= STILL_RADIUS_SQ);
		}
		if (!section.v1zir$moves()) return modelView;
		float t = (now - shownAt) / durationMs;
		if (t >= 1f || t < 0f) {
			section.v1zir$decide(shownAt, false);
			return modelView;
		}
		float left = (1f - ease(t, easing)) * distance;
		moving++;
		Matrix4f matrix = modelView instanceof Matrix4f own ? own : new Matrix4f(modelView);
		return switch (style) {
			case 1 -> matrix.translate(0f, left, 0f);
			case 2 -> {
				double length = Math.sqrt(dx * dx + dz * dz);
				yield length < 0.001 ? matrix : matrix.translate((float) (dx / length * left), 0f, (float) (dz / length * left));
			}
			default -> matrix.translate(0f, -left, 0f);
		};
	}

	/** How many sections the game's renderer moved in the last whole frame (tests). */
	public static int movedLastFrame() {
		return moved;
	}

	/** 0..1 to 0..1: how far in a section is. Smooth slows into place; Bounce lands and bounces; Back overshoots a little. */
	static float ease(float t, int easing) {
		switch (easing) {
			case 1 -> {
				// Lands at 0.36 and bounces twice, lower each time.
				if (t < 1f / 2.75f) return 7.5625f * t * t;
				if (t < 2f / 2.75f) {
					float u = t - 1.5f / 2.75f;
					return 7.5625f * u * u + 0.75f;
				}
				if (t < 2.5f / 2.75f) {
					float u = t - 2.25f / 2.75f;
					return 7.5625f * u * u + 0.9375f;
				}
				float u = t - 2.625f / 2.75f;
				return 7.5625f * u * u + 0.984375f;
			}
			case 2 -> {
				float u = t - 1f;
				return 1f + u * u * (2.70158f * u + 1.70158f);
			}
			default -> {
				float u = 1f - t;
				return 1f - u * u * u;
			}
		}
	}

	// Sodium's renderer.

	/**
	 * Sodium's chunk vertex shader with the lines that move a section's vertices while it comes in. The time each
	 * section first showed (or -1: it loaded close by) is Sodium's own, kept for its fade (u_chunkFades, u_CurrentTime).
	 * If the shader is not the one these lines know, it is left as it is (and the chunks simply show).
	 */
	public static String patchSodium(String source) {
		int main = source.indexOf("void main()");
		int position = source.indexOf(SODIUM_POSITION);
		if (main < 0 || position < main || !source.contains("u_chunkFades") || !source.contains("u_CurrentTime")) {
			if (!warned) {
				warned = true;
				V1zir.LOGGER.warn("Chunk Animator: Sodium's chunk shader is not the one it knows; chunks show without it");
			}
			return source;
		}
		String functions = """
			// Aesthetic Visuals, Chunk Animator: a section comes in over a moment after it first shows.
			// x: style (0 off, 1 rise, 2 drop, 3 slide), y: 1 / duration in ms, z: distance in blocks, w: easing.
			uniform vec4 u_V1zirChunkAnim;

			float v1zir_ease(float t) {
			    if (u_V1zirChunkAnim.w > 1.5) {
			        float u = t - 1.0;
			        return 1.0 + u * u * (2.70158 * u + 1.70158);
			    }
			    if (u_V1zirChunkAnim.w > 0.5) {
			        if (t < 1.0 / 2.75) return 7.5625 * t * t;
			        if (t < 2.0 / 2.75) { float u = t - 1.5 / 2.75; return 7.5625 * u * u + 0.75; }
			        if (t < 2.5 / 2.75) { float u = t - 2.25 / 2.75; return 7.5625 * u * u + 0.9375; }
			        float u = t - 2.625 / 2.75;
			        return 7.5625 * u * u + 0.984375;
			    }
			    float u = 1.0 - t;
			    return 1.0 - u * u * u;
			}

			vec3 v1zir_comingIn(uint drawId, vec3 origin) {
			    if (u_V1zirChunkAnim.x < 0.5) return vec3(0.0);
			    int id = int(drawId);
			    int shown = u_chunkFades[id >> 2][id & 3];
			    if (shown < 0) return vec3(0.0);
			    float t = float(u_CurrentTime - shown) * u_V1zirChunkAnim.y;
			    if (t >= 1.0 || t < 0.0) return vec3(0.0);
			    float left = (1.0 - v1zir_ease(t)) * u_V1zirChunkAnim.z;
			    if (u_V1zirChunkAnim.x < 1.5) return vec3(0.0, -left, 0.0);
			    if (u_V1zirChunkAnim.x < 2.5) return vec3(0.0, left, 0.0);
			    vec2 away = origin.xz + 8.0;
			    float length2 = dot(away, away);
			    return length2 < 0.000001 ? vec3(0.0) : vec3(away * (left * inversesqrt(length2)), 0.0).xzy;
			}

			""";
		String moved = SODIUM_POSITION + "\n    position += v1zir_comingIn(_draw_id, translation);";
		V1zir.LOGGER.info("Chunk Animator: on Sodium's chunk shader");
		return source.substring(0, main) + functions + source.substring(main, position) + moved
			+ source.substring(position + SODIUM_POSITION.length());
	}

	/** Render thread, each Sodium terrain pass, its chunk program bound: the settings into the patched shader. */
	public static void sodiumPass() {
		read();
		int program = GL20.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		if (program <= 0) return;
		int location = GL20.glGetUniformLocation(program, UNIFORM);
		if (location < 0) return;
		if (active) GL20.glUniform4f(location, style + 1, 1f / durationMs, distance, easing);
		else GL20.glUniform4f(location, 0f, 0f, 0f, 0f);
	}
}
