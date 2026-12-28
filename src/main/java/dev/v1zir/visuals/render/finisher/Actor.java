package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.render.model.BedrockAnimation;
import dev.v1zir.visuals.render.model.BedrockModel;
import dev.v1zir.visuals.render.model.CharacterPose;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.ModelDraw;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Function;
import java.util.function.Predicate;

/** A character that comes to finish somebody off: one of the mod's models, standing where and posed how it is told. */
public final class Actor {
	private static final float RAD = (float) (Math.PI / 180.0);

	public final ModelAsset asset;
	private final CharacterPose.Fit fit;
	/** Where it stands, and how it faces (degrees). */
	public double x, y, z;
	public float yaw;
	/** Its size: 1 is a player's. */
	public float size;
	/** Its size on the way in and out, and how far it is drawn up (more than 1) or pressed down. */
	public float grow = 1f;
	public float stretch = 1f;
	/** Leaning about its feet, in degrees: back (pitch) and to its right (roll). */
	public float pitch, roll;
	/** Tipped about its middle, nose up (degrees): for things that fall. */
	public float nose;
	/** How high that middle is, in blocks of the model. */
	public float pivot = 0.5f;
	/** Flashes white, 0 to 1; lit at least this much by itself (0 to 15); multiplies its colours. */
	public float white;
	public int glow;
	public int tint = -1;
	/** Drawn as light one can see through: an image left behind, not somebody who is there. */
	public boolean ghost;
	/** Which of its bones are drawn: null for all of them. */
	@Nullable
	public Predicate<BedrockModel.Bone> only;
	private Matrix4f[] pose;

	private Actor(ModelAsset asset, float size) {
		this.asset = asset;
		this.fit = Characters.fit(asset);
		this.size = size;
		pose(bone -> BedrockAnimation.Pose.IDENTITY);
	}

	/** The character with this file name, or null if its model cannot be loaded. */
	@Nullable
	public static Actor of(String id, float size) {
		ModelAsset asset = ModelAsset.get("characters", id);
		return asset == null ? null : new Actor(asset, size);
	}

	public void pose(Function<String, BedrockAnimation.Pose> sampler) {
		pose = asset.model.pose(sampler);
	}

	/** Turns to face the point. */
	public void face(double px, double pz) {
		yaw = (float) Math.toDegrees(Math.atan2(-(px - x), pz - z));
	}

	private Matrix4f place(double cx, double cy, double cz) {
		float s = fit.scale() * size * Math.max(0f, grow);
		float wide = s / (float) Math.sqrt(Math.max(0.2f, stretch));
		Matrix4f m = new Matrix4f().translation((float) (x - cx), (float) (y - cy), (float) (z - cz)).rotateY((180f - yaw) * RAD);
		if (nose != 0f) {
			float middle = pivot * s;
			m.translate(0f, middle, 0f).rotateX(nose * RAD).translate(0f, -middle, 0f);
		}
		return m.rotateX(pitch * RAD).rotateZ(-roll * RAD).scale(wide, s * stretch, wide).translate(0f, -fit.floor(), 0f);
	}

	/** Where a point of a bone is in the world (px, py, pz as in the model's file: pixels). */
	public Vec3d point(String bone, float px, float py, float pz) {
		int index = -1;
		for (int i = 0; i < asset.model.bones.size(); i++) if (asset.model.bones.get(i).name().equals(bone)) index = i;
		Matrix4f m = place(x, y, z);
		if (index >= 0) m.mul(pose[index]);
		Vector3f p = m.transformPosition(-px / 16f, py / 16f, pz / 16f, new Vector3f());
		return new Vec3d(x + p.x, y + p.y, z + p.z);
	}

	/** Queues it with the world's entities; (cx, cy, cz) is the camera. */
	public void submit(MatrixStack matrices, OrderedRenderCommandQueue queue, double cx, double cy, double cz) {
		if (grow <= 0.01f) return;
		int overlay = OverlayTexture.packUv(OverlayTexture.getU(Math.clamp(white, 0f, 1f)), OverlayTexture.getV(false));
		int light = Ground.light(x, y + 0.9 * size, z, glow);
		RenderLayer layer = ghost ? RenderLayers.entityTranslucentEmissiveNoOutline(asset.texture) : Characters.layer(asset);
		if (only == null) queue.submitCustom(matrices, layer, new Characters.Draw(asset.model, pose, place(cx, cy, cz), light, overlay, tint));
		else queue.submitCustom(matrices, layer, new Piece(asset.model, pose, place(cx, cy, cz), light, overlay, tint, only));
	}

	/** Some of a model's bones. */
	private record Piece(BedrockModel model, Matrix4f[] pose, Matrix4f place, int light, int overlay, int color, Predicate<BedrockModel.Bone> only)
		implements OrderedRenderCommandQueue.Custom {
		@Override
		public void render(MatrixStack.Entry entry, VertexConsumer consumer) {
			ModelDraw.emit(model, pose, new Matrix4f(entry.getPositionMatrix()).mul(place), consumer, light, overlay, color, only, 0, 1);
		}
	}

	/** Poses it as one of its own clips has it at seconds into it. */
	public void play(String clip, float seconds) {
		BedrockAnimation.Clip c = asset.clip(clip);
		pose(bone -> CharacterPose.bone(c, bone, seconds));
	}

	/** Between two moments of its clips: weight 0 is the first, 1 the second. */
	public void blend(String from, float a, String to, float b, float weight) {
		BedrockAnimation.Clip c = asset.clip(from), d = asset.clip(to);
		pose(bone -> mix(CharacterPose.bone(c, bone, a), CharacterPose.bone(d, bone, b), weight));
	}

	/** Part of the way from one pose of a bone to another. */
	static BedrockAnimation.Pose mix(BedrockAnimation.Pose a, BedrockAnimation.Pose b, float t) {
		if (t <= 0f) return a;
		if (t >= 1f) return b;
		return new BedrockAnimation.Pose(mix(a.position(), b.position(), t), mix(a.rotation(), b.rotation(), t), mix(a.scale(), b.scale(), t));
	}

	private static float[] mix(float[] a, float[] b, float t) {
		return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
	}
}
