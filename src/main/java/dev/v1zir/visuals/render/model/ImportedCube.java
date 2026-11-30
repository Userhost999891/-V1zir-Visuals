package dev.v1zir.visuals.render.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * A box of an imported cosmetic (one worn on the head, the body, the paws or the legs rather than at its own place on
 * the back): its corners from the box's two opposite points, the faces wound for the part it is worn on, flat boxes
 * given a hair of thickness so both sides show, and the texture mapped by the box layout or per face.
 * <p>
 * Ported from bkclient's ImportedCosmeticCube (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
final class ImportedCube {
	private static final String[] FACE_NAMES = {"north", "south", "west", "east", "up", "down"};
	/** Each face's corners (bit 4: high x, 2: high y, 1: high z) with a per-face texture... */
	private static final int[][] FACE_CORNERS = {{6, 4, 0, 2}, {3, 1, 5, 7}, {2, 0, 1, 3}, {7, 5, 4, 6}, {2, 3, 7, 6}, {4, 5, 1, 0}};
	/** ...and with the box layout. */
	private static final int[][] BOX_CORNERS = {{0, 2, 6, 4}, {5, 7, 3, 1}, {1, 3, 2, 0}, {4, 6, 7, 5}, {2, 3, 7, 6}, {1, 0, 4, 5}};
	private static final int[][] NORMALS = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

	private ImportedCube() {
	}

	/** relative: a legacy hat, whose boxes are given the other way up and round. */
	static BedrockModel.Cube parse(JsonObject json, int width, int height, boolean boneMirror, boolean relative) {
		float[] origin = BedrockModel.vector(json.get("origin"), 0f);
		float[] size = BedrockModel.vector(json.get("size"), 0f);
		float inflate = BedrockModel.number(json, "inflate", 0f);
		boolean mirror = boneMirror || BedrockModel.bool(json, "mirror", false);
		float[] low = new float[3];
		float[] high = new float[3];
		for (int axis = 0; axis < 3; axis++) {
			float padding = inflate + (size[axis] == 0f ? 8.0e-4f : 0f);
			low[axis] = origin[axis] - padding;
			high[axis] = origin[axis] + size[axis] + padding;
		}
		JsonElement uv = json.get("uv");
		boolean perFace = uv != null && uv.isJsonObject();
		float[] base = BedrockModel.vector(uv, 0f);
		float u = base[0];
		float v = base[1];
		float w = size[0];
		float h = size[1];
		float d = size[2];
		float[][] box = {{u + d, v + d, w, h}, {u + 2f * d + w, v + d, w, h}, {u, v + d, d, h}, {u + d + w, v + d, d, h},
			{u + d + w, v, w, d}, {u + d, v, w, d}};
		List<BedrockModel.Face> faces = new ArrayList<>(6);
		for (int face = 0; face < FACE_NAMES.length; face++) {
			float[] rectangle = box[face];
			int[] corners = BOX_CORNERS[face];
			if (perFace) {
				JsonObject detail = uv.getAsJsonObject().getAsJsonObject(FACE_NAMES[face]);
				if (detail == null || !detail.has("uv")) continue;
				float[] start = BedrockModel.vector(detail.get("uv"), 0f);
				float[] extent = detail.has("uv_size") ? BedrockModel.vector(detail.get("uv_size"), 0f) : new float[]{rectangle[2], rectangle[3]};
				rectangle = new float[]{start[0], start[1], extent[0], extent[1]};
				corners = FACE_CORNERS[face];
			} else if (face == 1 && d == 0f) {
				// A flat box shows its front on both sides.
				rectangle = box[0];
				corners = new int[]{1, 3, 7, 5};
			} else if (face == 3 && w == 0f) {
				rectangle = box[2];
				corners = new int[]{5, 7, 6, 4};
			} else if (face == 4 && h == 0f) {
				rectangle = box[5];
				corners = new int[]{3, 2, 6, 7};
			}
			float[] vertices = new float[12];
			for (int i = 0; i < corners.length; i++) {
				int bits = corners[i];
				vertices[i * 3] = ((bits & 4) != 0) == relative ? high[0] : low[0];
				vertices[i * 3 + 1] = ((bits & 2) != 0) != relative ? high[1] : low[1];
				vertices[i * 3 + 2] = (bits & 1) != 0 ? high[2] : low[2];
			}
			float left = rectangle[0] / width;
			float right = (rectangle[0] + rectangle[2]) / width;
			if (mirror) {
				float swap = left;
				left = right;
				right = swap;
			}
			float top = rectangle[1] / height;
			float bottom = (rectangle[1] + rectangle[3]) / height;
			int[] normal = NORMALS[face];
			faces.add(new BedrockModel.Face(vertices, new float[]{left, top, left, bottom, right, bottom, right, top},
				relative ? normal[0] : -normal[0], relative ? -normal[1] : normal[1], normal[2]));
		}
		return new BedrockModel.Cube(BedrockModel.vector(json.get("pivot"), 0f), BedrockModel.vector(json.get("rotation"), 0f), List.copyOf(faces));
	}
}
