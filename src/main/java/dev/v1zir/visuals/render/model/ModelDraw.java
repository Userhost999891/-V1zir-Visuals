package dev.v1zir.visuals.render.model;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Writes a posed Bedrock model's faces as entity vertices (position, colour, texture, overlay, light, normal), every
 * box through its bone's transform and its own pivot and rotation. Parts with no size in their pose (a hidden or
 * parked one) are left out. A mirroring transform keeps the faces turned the right way out.
 * <p>
 * Ported from bkclient's CosmeticRenderer (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md): the vertex layout of its models. Changes: no emissive, holy or animated-texture parts.
 */
public final class ModelDraw {
	private ModelDraw() {
	}

	/** Every face of the model posed as pose (per bone, from the root), placed by transform. */
	public static void emit(BedrockModel model, Matrix4f[] pose, Matrix4f transform, VertexConsumer vertices, int light, int overlay, int color) {
		Matrix4f matrix = new Matrix4f();
		Matrix3f normals = new Matrix3f();
		Vector3f normal = new Vector3f();
		Vector3f point = new Vector3f();
		for (int i = 0; i < model.bones.size(); i++) {
			BedrockModel.Bone bone = model.bones.get(i);
			for (BedrockModel.Cube cube : bone.cubes()) {
				matrix.set(transform).mul(pose[i]);
				BedrockModel.transform(matrix, cube.pivot(), cube.rotation(), null);
				float determinant = matrix.determinant();
				if (Math.abs(determinant) < 1.0e-12f) continue;
				matrix.normal(normals);
				for (BedrockModel.Face face : cube.faces()) {
					normals.transform(-face.nx(), face.ny(), face.nz(), normal).normalize();
					float[] v = face.vertices();
					float[] uv = face.uv();
					for (int corner = 0; corner < 4; corner++) {
						int ordered = determinant < 0f ? 3 - corner : corner;
						int p = ordered * 3;
						int t = ordered * 2;
						matrix.transformPosition(-v[p] / 16f, v[p + 1] / 16f, v[p + 2] / 16f, point);
						vertices.vertex(point.x, point.y, point.z, color, uv[t], uv[t + 1], overlay, light, normal.x, normal.y, normal.z);
					}
				}
			}
		}
	}
}
