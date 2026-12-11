package dev.v1zir.visuals.render.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Heads for the GUI and the HUD, drawn through the rounded image path so they fade, scale and layer with the
 * panel around them, as crisp pixel art: a skin's face and hat, or any other entity's face cut from its own
 * texture the same way.
 */
public final class Heads {
	/** Face and hat regions of a 64x64 skin. */
	private static final float FACE_U = 8f / 64f;
	private static final float HAT_U = 40f / 64f;
	private static final float REGION = 8f / 64f;

	@Nullable
	private static GpuTextureView skinView;
	private static TextureSetup skinSetup;
	private static final Face FACE = new Face();

	private Heads() {
	}

	/** The skin of a player-like entity (players, with or without a tab list entry, and mannequins), or null. */
	@Nullable
	public static SkinTextures skinOf(Entity entity) {
		return entity instanceof ClientPlayerLikeEntity player ? player.getSkin() : null;
	}

	/** A skin's face with its hat layer over it, in a rounded square; color tints it and carries its opacity. */
	public static void skin(DrawContext ctx, SkinTextures skin, float x, float y, float size, float radius, int color) {
		GpuTextureView view = MinecraftClient.getInstance().getTextureManager().getTexture(skin.body().texturePath()).getGlTextureView();
		if (view != skinView) {
			skinView = view;
			skinSetup = TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
		}
		Render2D.image(ctx, skinSetup, x, y, size, size, radius, color, FACE_U, FACE_U, FACE_U + REGION, FACE_U + REGION, ImageElement.PIXEL_ART);
		Render2D.image(ctx, skinSetup, x, y, size, size, radius, color, HAT_U, FACE_U, HAT_U + REGION, FACE_U + REGION, ImageElement.PIXEL_ART);
	}

	/**
	 * Any other entity's face cut from its own texture, drawn like a skin's face in the rounded square (x, y, size).
	 * False when it has no head to cut it from (or its renderer failed): show an icon instead.
	 */
	public static boolean face(DrawContext ctx, LivingEntity entity, float tickDelta, float x, float y, float size, float radius, int color) {
		return FACE.draw(ctx, entity, tickDelta, x, y, size, radius, color);
	}

	/**
	 * The face of the current target as its model shows it from the front: the front (north) faces of the cuboids of
	 * the model's "head" part, which is where a skin keeps its face too, back to front, so hat layers, snouts, beaks
	 * and noses sit on the skull, the whole face fitted in the square (a long or wide one in its middle). Parts turned away
	 * from the front (ears, hat brims) are left out. Laid out once per model; drawing it costs one image per layer.
	 */
	private static final class Face {
		private static final int MAX_LAYERS = 12;
		private static final float EDGE = 1e-3f;
		/** Per layer the rect (x0, y0, x1, y1) and its texture region (u0, v0, u1, v1): model pixels until laid out, then the square's 0 to 1. */
		private final float[] layer = new float[MAX_LAYERS * 8];
		/** How far back each layer's front lies (model pixels), and the corners of the square it shares (those are rounded). */
		private final float[] depth = new float[MAX_LAYERS];
		private final int[] corners = new int[MAX_LAYERS];
		private int layers;
		@Nullable
		private EntityModel<?> model;
		@Nullable
		private LivingEntity entity;
		@Nullable
		private LivingEntity failed;
		private int age;
		@Nullable
		private EntityRenderer<?, ?> renderer;
		@Nullable
		private LivingEntityRenderState state;
		@Nullable
		private Identifier texture;
		@Nullable
		private GpuTextureView view;
		@Nullable
		private TextureSetup setup;

		boolean draw(DrawContext ctx, LivingEntity e, float tickDelta, float x, float y, float size, float radius, int color) {
			if (e == failed) return false;
			// Once a tick: the texture follows the entity's state (a wolf turning angry, a baby growing up).
			if ((e != entity || e.age != age) && !update(e, tickDelta)) {
				failed = e;
				entity = null;
				return false;
			}
			GpuTextureView v = MinecraftClient.getInstance().getTextureManager().getTexture(texture).getGlTextureView();
			if (v != view) {
				view = v;
				setup = TextureSetup.of(v, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
			}
			float[] l = layer;
			for (int i = 0, o = 0; i < layers; i++, o += 8) {
				Render2D.image(ctx, setup, x + l[o] * size, y + l[o + 1] * size, (l[o + 2] - l[o]) * size, (l[o + 3] - l[o + 1]) * size,
					corners[i] != 0 ? radius : 0f, color, l[o + 4], l[o + 5], l[o + 6], l[o + 7], corners[i] | ImageElement.PIXEL_ART);
			}
			return true;
		}

		/** Fresh render state, texture and (for a new model) layout; false if the entity has no face to show. */
		private boolean update(LivingEntity e, float tickDelta) {
			try {
				EntityRenderer<?, ?> current = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(e);
				if (!(current instanceof LivingEntityRenderer<?, ?, ?> living)) return false;
				if (e != entity || current != renderer) {
					entity = e;
					renderer = current;
					state = living.createRenderState();
				}
				age = e.age;
				fill(living, e, state, tickDelta);
				texture = texture(living, state);
				// Checked every time: some renderers swap models with the state (adult and baby).
				EntityModel<?> m = living.getModel();
				if (m != model) {
					model = m;
					layout(find(m.getRootPart()));
				}
			} catch (RuntimeException ex) {
				V1zir.LOGGER.warn("Cannot cut the face of {} from its texture", e, ex);
				model = null;
				return false;
			}
			return layers > 0 && texture != null;
		}

		@SuppressWarnings({"unchecked", "rawtypes"})
		private static void fill(EntityRenderer renderer, LivingEntity entity, LivingEntityRenderState state, float tickDelta) {
			renderer.updateRenderState(entity, state, tickDelta);
		}

		@SuppressWarnings({"unchecked", "rawtypes"})
		private static Identifier texture(LivingEntityRenderer renderer, LivingEntityRenderState state) {
			return renderer.getTexture(state);
		}

		/** The part called "head": a child of the root in most models, deeper in some (a horse's, an axolotl's). */
		@Nullable
		private static ModelPart find(ModelPart part) {
			ModelPart head = part.children.get("head");
			if (head != null) return head;
			for (ModelPart child : part.children.values()) {
				head = find(child);
				if (head != null) return head;
			}
			return null;
		}

		private void layout(@Nullable ModelPart head) {
			layers = 0;
			if (head == null) return;
			collect(head, 0f, 0f, 0f);
			float[] l = layer;
			// The skull: the largest front that is about square (not a llama's neck, a chicken's beak, a wolf's ear or a
			// snout that comes first in its model), else the largest.
			int skull = -1, largest = -1;
			float best = 0f, largestArea = 0f;
			for (int i = 0; i < layers; i++) {
				int o = i * 8;
				float fw = l[o + 2] - l[o], fh = l[o + 3] - l[o + 1];
				if (fw <= 0f || fh <= 0f) continue;
				float area = fw * fh;
				if (area > largestArea) {
					largestArea = area;
					largest = i;
				}
				if (Math.min(fw, fh) / Math.max(fw, fh) >= 0.6f && area > best) {
					best = area;
					skull = i;
				}
			}
			boolean face = skull >= 0;
			if (!face) skull = largest;
			if (skull < 0) {
				layers = 0;
				return;
			}
			int so = skull * 8;
			// The face: the skull's front and what stands out in front of it within its width (a villager's nose
			// hanging under its chin, a beak), not a horn or an ear beside it.
			float x0 = l[so], y0 = l[so + 1], x1 = l[so + 2], y1 = l[so + 3];
			for (int i = 0; i < layers; i++) {
				int o = i * 8;
				if (depth[i] >= depth[skull] - EDGE || l[o] < x0 - EDGE || l[o + 2] > x1 + EDGE) continue;
				y0 = Math.min(y0, l[o + 1]);
				y1 = Math.max(y1, l[o + 3]);
			}
			// A face is shown whole in the middle of the box, a long one (a villager's, an illager's, an iron golem's)
			// as much as a wide one (a piglin's); a long front that is no face is cropped to a square in its middle.
			float side = face ? Math.max(x1 - x0, y1 - y0) : Math.min(x1 - x0, y1 - y0);
			float fx = (x0 + x1 - side) * 0.5f;
			float fy = (y0 + y1 - side) * 0.5f;
			// The edges of what is shown, in the box (0 to 1): the corners a layer shares with them are rounded.
			float left = Math.max(0f, (x0 - fx) / side), top = Math.max(0f, (y0 - fy) / side);
			float right = Math.min(1f, (x1 - fx) / side), bottom = Math.min(1f, (y1 - fy) / side);
			int kept = 0;
			for (int i = 0; i < layers; i++) {
				int o = i * 8;
				float lx0 = l[o], ly0 = l[o + 1], lx1 = l[o + 2], ly1 = l[o + 3];
				float cx0 = Math.max(lx0, fx), cy0 = Math.max(ly0, fy);
				float cx1 = Math.min(lx1, fx + side), cy1 = Math.min(ly1, fy + side);
				// Outside the square: horns, ears and the parts of a long front beyond it.
				if (cx1 - cx0 < EDGE || cy1 - cy0 < EDGE) continue;
				float du = (l[o + 6] - l[o + 4]) / (lx1 - lx0);
				float dv = (l[o + 7] - l[o + 5]) / (ly1 - ly0);
				int k = kept * 8;
				float u0 = l[o + 4], v0 = l[o + 5];
				l[k + 4] = u0 + (cx0 - lx0) * du;
				l[k + 5] = v0 + (cy0 - ly0) * dv;
				l[k + 6] = u0 + (cx1 - lx0) * du;
				l[k + 7] = v0 + (cy1 - ly0) * dv;
				l[k] = (cx0 - fx) / side;
				l[k + 1] = (cy0 - fy) / side;
				l[k + 2] = (cx1 - fx) / side;
				l[k + 3] = (cy1 - fy) / side;
				boolean onLeft = l[k] < left + EDGE, onTop = l[k + 1] < top + EDGE;
				boolean onRight = l[k + 2] > right - EDGE, onBottom = l[k + 3] > bottom - EDGE;
				corners[kept] = (onTop && onLeft ? Render2D.CORNER_TL : 0) | (onTop && onRight ? Render2D.CORNER_TR : 0)
					| (onBottom && onRight ? Render2D.CORNER_BR : 0) | (onBottom && onLeft ? Render2D.CORNER_BL : 0);
				depth[kept] = depth[i];
				kept++;
			}
			layers = kept;
			// Back to front; equal depths keep the model's order (a hat layer comes after the skull it covers).
			for (int i = 1; i < layers; i++) {
				for (int j = i; j > 0 && depth[j - 1] < depth[j]; j--) swap(j - 1, j);
			}
		}

		/** Adds the front face of every cuboid of part, and of the children sitting straight on it; (ox, oy, oz) is part's pivot in the head. */
		private void collect(ModelPart part, float ox, float oy, float oz) {
			if (!part.hidden) {
				for (ModelPart.Cuboid cuboid : part.cuboids) {
					for (ModelPart.Quad quad : cuboid.sides) {
						if (quad.direction().z() > -0.5f || layers == MAX_LAYERS) continue;
						int o = layers * 8;
						layer[o] = cuboid.minX + ox;
						layer[o + 1] = cuboid.minY + oy;
						layer[o + 2] = cuboid.maxX + ox;
						layer[o + 3] = cuboid.maxY + oy;
						float u0 = Float.MAX_VALUE, v0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
						for (ModelPart.Vertex vertex : quad.vertices()) {
							u0 = Math.min(u0, vertex.u());
							v0 = Math.min(v0, vertex.v());
							u1 = Math.max(u1, vertex.u());
							v1 = Math.max(v1, vertex.v());
						}
						layer[o + 4] = u0;
						layer[o + 5] = v0;
						layer[o + 6] = u1;
						layer[o + 7] = v1;
						// Where the face is drawn, inflation included: a hat layer lies in front of the skull, a shrunken inner layer behind it.
						depth[layers] = quad.vertices()[0].worldZ() * 16f + oz;
						layers++;
					}
				}
			}
			for (ModelPart child : part.children.values()) {
				// The resting pose: rendering poses the model anew every frame, so this changes nothing on screen.
				child.resetTransform();
				if (child.pitch == 0f && child.yaw == 0f && child.roll == 0f && child.xScale == 1f && child.yScale == 1f && child.zScale == 1f) {
					collect(child, ox + child.originX, oy + child.originY, oz + child.originZ);
				}
			}
		}

		private void swap(int a, int b) {
			for (int i = 0; i < 8; i++) {
				float t = layer[a * 8 + i];
				layer[a * 8 + i] = layer[b * 8 + i];
				layer[b * 8 + i] = t;
			}
			float d = depth[a];
			depth[a] = depth[b];
			depth[b] = d;
			int c = corners[a];
			corners[a] = corners[b];
			corners[b] = c;
		}
	}
}
