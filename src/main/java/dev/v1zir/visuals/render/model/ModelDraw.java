package dev.v1zir.visuals.render.model;

import net.minecraft.client.render.VertexConsumer;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Predicate;

/**
 * Writes a posed Bedrock model's faces as entity vertices (position, colour, texture, overlay, light, normal), every
 * box through its bone's transform and its own pivot and rotation. Parts with no size in their pose (a hidden or
 * parked one) are left out. A mirroring transform keeps the faces turned the right way out.
 * <p>
 * A bone with a tint of its own is drawn in that colour (keeping the alpha asked for); a texture made of frames
 * stacked from top to bottom shows the frame asked for.
 * <p>
 * Ported from bkclient's CosmeticRenderer (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the vertex layout of its models, tints and texture frames.
 */
public final class ModelDraw {
	private ModelDraw() {
	}

	/** Every face of the model posed as pose (per bone, from the root), placed by transform. */
	public static void emit(BedrockModel model, Matrix4f[] pose, Matrix4f transform, VertexConsumer vertices, int light, int overlay, int color) {
		emit(model, pose, transform, vertices, light, overlay, color, null, 0, 1);
	}

	/**
	 * The faces of the bones include lets through (all with null), placed by transform; the texture is frames tall
	 * frames stacked from top to bottom, frame the one shown.
	 */
	public static void emit(BedrockModel model, Matrix4f[] pose, Matrix4f transform, VertexConsumer vertices, int light, int overlay, int color,
							@Nullable Predicate<BedrockModel.Bone> include, int frame, int frames) {
		Matrix4f matrix = new Matrix4f();
		Matrix3f normals = new Matrix3f();
		Vector3f normal = new Vector3f();
		Vector3f point = new Vector3f();
		int count = Math.max(1, frames);
		float frameShift = Math.floorMod(frame, count);
		Matrix4f boneMatrix = new Matrix4f();
		Matrix3f boneNormals = new Matrix3f();
		for (int i = 0; i < model.bones.size(); i++) {
			BedrockModel.Bone bone = model.bones.get(i);
			if (bone.cubes().isEmpty() || include != null && !include.test(bone)) continue;
			int boneColor = bone.tint() == 0xFFFFFF ? color : color & 0xFF000000 | bone.tint();
			// The bone's transform, its normals and its handedness once; most of its boxes are not turned on their own.
			boneMatrix.set(transform).mul(pose[i]);
			float boneDeterminant = boneMatrix.determinant();
			if (Math.abs(boneDeterminant) < 1.0e-12f) continue;
			boneMatrix.normal(boneNormals);
			for (BedrockModel.Cube cube : bone.cubes()) {
				float[] r = cube.rotation();
				float determinant;
				if (r[0] == 0f && r[1] == 0f && r[2] == 0f) {
					matrix.set(boneMatrix);
					normals.set(boneNormals);
					determinant = boneDeterminant;
				} else {
					matrix.set(boneMatrix);
					BedrockModel.transform(matrix, cube.pivot(), r, null);
					determinant = matrix.determinant();
					if (Math.abs(determinant) < 1.0e-12f) continue;
					matrix.normal(normals);
				}
				for (BedrockModel.Face face : cube.faces()) {
					normals.transform(-face.nx(), face.ny(), face.nz(), normal).normalize();
					float[] v = face.vertices();
					float[] uv = face.uv();
					for (int corner = 0; corner < 4; corner++) {
						int ordered = determinant < 0f ? 3 - corner : corner;
						int p = ordered * 3;
						int t = ordered * 2;
						matrix.transformPosition(-v[p] / 16f, v[p + 1] / 16f, v[p + 2] / 16f, point);
						float v0 = count == 1 ? uv[t + 1] : (uv[t + 1] + frameShift) / count;
						vertices.vertex(point.x, point.y, point.z, boneColor, uv[t], v0, overlay, light, normal.x, normal.y, normal.z);
					}
				}
			}
		}
	}
}
