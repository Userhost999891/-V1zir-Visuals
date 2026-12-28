package dev.v1zir.visuals.render.finisher;

import dev.v1zir.visuals.V1zir;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The pixels of the texture a body's layer is drawn with, for bits and dust in its own colours. Render thread only. */
final class Texels {
	private static final Texels NONE = new Texels(new int[0], 0, 0);
	/** Those read last, most recently used last. */
	private static final Map<Identifier, Texels> KNOWN = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Identifier, Texels> eldest) {
			return size() > 32;
		}
	};

	private final int[] argb;
	private final int width;
	private final int height;

	private Texels(int[] argb, int width, int height) {
		this.argb = argb;
		this.width = width;
		this.height = height;
	}

	/** The colour at a texture coordinate, as ARGB. */
	int at(float u, float v) {
		return argb[Math.clamp((int) (v * height), 0, height - 1) * width + Math.clamp((int) (u * width), 0, width - 1)];
	}

	@Nullable
	private static Identifier texture(RenderLayer layer) {
		RenderSetup.TextureSpec spec = layer.renderSetup.textures.get("Sampler0");
		return spec == null ? null : spec.location();
	}

	/**
	 * The same surface on a layer that can flash white and red: the game's armour and items cannot, and would stay as
	 * they are on a body that does.
	 */
	static RenderLayer flashing(RenderLayer layer) {
		boolean armor = layer.getRenderPipeline() == RenderPipelines.ARMOR_CUTOUT_NO_CULL;
		if (!armor && layer.getRenderPipeline() != RenderPipelines.RENDERTYPE_ITEM_ENTITY_TRANSLUCENT_CULL) return layer;
		Identifier id = texture(layer);
		return id == null ? layer : armor ? RenderLayers.entityCutoutNoCullZOffset(id) : RenderLayers.entityTranslucent(id);
	}

	/** The pixels of a layer's texture: from the image a downloaded skin keeps, else from the resource packs; null when neither has them. */
	@Nullable
	static Texels of(RenderLayer layer) {
		Identifier id = layer.getRenderPipeline() == RenderPipelines.GLINT ? null : texture(layer);
		if (id == null) return null;
		Texels known = KNOWN.get(id);
		if (known == null) KNOWN.put(id, known = read(id));
		return known == NONE ? null : known;
	}

	private static Texels read(Identifier id) {
		MinecraftClient mc = V1zir.mc();
		try {
			AbstractTexture texture = mc.getTextureManager().getTexture(id);
			if (texture instanceof NativeImageBackedTexture backed && backed.getImage() != null) return of(backed.getImage());
			Optional<Resource> resource = mc.getResourceManager().getResource(id);
			if (resource.isEmpty()) return NONE;
			try (InputStream in = resource.get().getInputStream(); NativeImage image = NativeImage.read(in)) {
				return of(image);
			}
		} catch (IOException | RuntimeException e) {
			V1zir.LOGGER.debug("Could not read the pixels of {}", id, e);
			return NONE;
		}
	}

	private static Texels of(NativeImage image) {
		return image.getWidth() < 1 || image.getHeight() < 1 ? NONE : new Texels(image.copyPixelsArgb(), image.getWidth(), image.getHeight());
	}
}
