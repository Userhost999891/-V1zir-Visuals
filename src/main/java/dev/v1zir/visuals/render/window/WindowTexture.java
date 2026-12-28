package dev.v1zir.visuals.render.window;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.texture.NativeImage;
import org.jetbrains.annotations.Nullable;

/** The texture an app window's pictures go into (render thread), made again when the window's size changes. */
public final class WindowTexture implements AutoCloseable {
	private GpuTexture texture;
	private GpuTextureView view;
	private int width;
	private int height;

	@Nullable
	public GpuTextureView view() {
		return view;
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	public void upload(WindowCapture.Frame frame) {
		if (texture == null || frame.width() != width || frame.height() != height) {
			close();
			texture = RenderSystem.getDevice().createTexture("V1zir window screen", 15, TextureFormat.RGBA8, frame.width(), frame.height(), 1, 1);
			view = RenderSystem.getDevice().createTextureView(texture);
			width = frame.width();
			height = frame.height();
		}
		frame.pixels().position(0).limit(frame.width() * frame.height() * 4);
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, frame.pixels(), NativeImage.Format.RGBA, 0, 0, 0, 0, width, height);
	}

	@Override
	public void close() {
		if (view != null) view.close();
		if (texture != null) texture.close();
		view = null;
		texture = null;
		width = 0;
		height = 0;
	}
}
