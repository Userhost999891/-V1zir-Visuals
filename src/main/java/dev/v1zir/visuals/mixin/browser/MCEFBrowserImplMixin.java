package dev.v1zir.visuals.mixin.browser;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.browser.Browser;
import net.dimaskama.mcef.impl.MCEFBrowserImpl;
import net.minecraft.client.texture.GlTexture;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.Rectangle;
import java.nio.ByteBuffer;

/**
 * A browser page into the game, cheaper than MCEF's own copy. Each time Chromium paints (up to 60 times a second),
 * MCEF sends the whole page to the graphics card on the game's thread; here only the part that changed goes (a
 * blinking cursor is a few pixels, a video its own rectangle), and nothing at all for a page that is never drawn
 * (Discord's app in the background, Browser.shown). The texture is made as MCEF makes it.
 */
@Mixin(value = MCEFBrowserImpl.class, remap = false)
public abstract class MCEFBrowserImplMixin {
	@Unique
	private static boolean v1zir$told;

	@Shadow
	@Nullable
	private GpuTexture gpuTexture;
	@Shadow
	@Nullable
	private GpuTextureView gpuTextureView;

	@Inject(method = "onPaintInternal", at = @At("HEAD"), cancellable = true, require = 0)
	private void v1zir$paintChangedPart(boolean popup, Rectangle[] dirtyRects, ByteBuffer buffer, int width, int height, CallbackInfo ci) {
		ci.cancel();
		try {
			if (popup || dirtyRects.length == 0 || !Browser.shown(this)) return;
			boolean fresh = false;
			if (gpuTexture == null || gpuTexture.getWidth(0) != width || gpuTexture.getHeight(0) != height) {
				if (gpuTextureView != null) gpuTextureView.close();
				if (gpuTexture != null) gpuTexture.close();
				gpuTexture = RenderSystem.getDevice().createTexture("MCEFBrowser",
					GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
					TextureFormat.RGBA8, width, height, 1, 1);
				gpuTextureView = RenderSystem.getDevice().createTextureView(gpuTexture);
				fresh = true;
			}
			// The rectangle round every part that changed; all of a texture just made.
			int x0 = 0, y0 = 0, x1 = width, y1 = height;
			if (!fresh) {
				x0 = width;
				y0 = height;
				x1 = 0;
				y1 = 0;
				for (Rectangle r : dirtyRects) {
					x0 = Math.min(x0, Math.max(0, r.x));
					y0 = Math.min(y0, Math.max(0, r.y));
					x1 = Math.max(x1, Math.min(width, r.x + r.width));
					y1 = Math.max(y1, Math.min(height, r.y + r.height));
				}
			}
			if (x1 <= x0 || y1 <= y0) return;
			if (!v1zir$told) {
				v1zir$told = true;
				V1zir.LOGGER.info("Browser: copying only what changed on the page into the game (first: {}x{} of {}x{})", x1 - x0, y1 - y0, width, height);
			}
			GlStateManager._bindTexture(((GlTexture) gpuTexture).getGlId());
			GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, width);
			GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, x0);
			GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, y0);
			GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
			GlStateManager._texSubImage2D(GL11.GL_TEXTURE_2D, 0, x0, y0, x1 - x0, y1 - y0, GL12.GL_BGRA, GL11.GL_UNSIGNED_BYTE, buffer);
			// Back to plain rows for whatever the game uploads next.
			GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
			GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
			GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
		} finally {
			MemoryUtil.memFree(buffer);
		}
	}
}
