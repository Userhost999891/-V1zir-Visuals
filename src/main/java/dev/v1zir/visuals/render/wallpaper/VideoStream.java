package dev.v1zir.visuals.render.wallpaper;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.v1zir.visuals.V1zir;
import net.minecraft.client.texture.NativeImage;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A video wallpaper playing: ffmpeg decodes the file in a loop, at its own pace, into raw RGBA frames of the size the
 * wallpaper needs; a thread reads them into a couple of buffers that go round, and the render thread puts the newest
 * into one texture when the wallpaper is drawn. Stopped (ffmpeg with it) when the wallpaper is no longer shown.
 */
final class VideoStream implements AutoCloseable {
	private final Process process;
	private final Thread reader;
	final int width;
	final int height;
	private final int frameBytes;
	private final AtomicReference<ByteBuffer> ready = new AtomicReference<>();
	private final ConcurrentLinkedQueue<ByteBuffer> free = new ConcurrentLinkedQueue<>();
	private GpuTexture texture;
	private GpuTextureView view;
	private volatile boolean closed;

	private VideoStream(Path file, int width, int height) throws IOException {
		this.width = width;
		this.height = height;
		frameBytes = width * height * 4;
		process = new ProcessBuilder(FFmpeg.decode(file, width, height, true, true, 0, 0)).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		reader = new Thread(this::read, "V1zir video wallpaper");
		reader.setDaemon(true);
		reader.setPriority(Thread.NORM_PRIORITY - 1);
		reader.start();
	}

	/** Starts playing a video at most maxSide pixels on its longer side; null if it cannot be played. Not the render thread. */
	@Nullable
	static VideoStream open(Path file, int maxSide) {
		try {
			int[] size = FFmpeg.size(file);
			if (size == null) return null;
			float scale = Math.min(1f, maxSide / (float) Math.max(size[0], size[1]));
			int w = Math.max(2, Math.round(size[0] * scale / 2f) * 2);
			int h = Math.max(2, Math.round(size[1] * scale / 2f) * 2);
			return new VideoStream(file, w, h);
		} catch (IOException e) {
			V1zir.LOGGER.warn("Could not play the video wallpaper {}", file, e);
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}

	private void read() {
		try (InputStream in = process.getInputStream(); ReadableByteChannel channel = Channels.newChannel(in)) {
			while (!closed) {
				ByteBuffer buffer = free.poll();
				if (buffer == null) buffer = ByteBuffer.allocateDirect(frameBytes);
				buffer.clear();
				while (buffer.hasRemaining()) {
					if (channel.read(buffer) < 0) return;
				}
				buffer.flip();
				ByteBuffer old = ready.getAndSet(buffer);
				if (old != null) free.offer(old);
			}
		} catch (IOException e) {
			if (!closed) V1zir.LOGGER.warn("A video wallpaper stopped", e);
		}
	}

	/** Whether a frame came at all (the wallpaper can show). */
	boolean started() {
		return view != null || ready.get() != null;
	}

	float aspect() {
		return width / (float) height;
	}

	/** The newest frame (render thread): put into the texture if one came since. */
	@Nullable
	GpuTextureView view() {
		ByteBuffer frame = ready.getAndSet(null);
		if (frame != null) {
			if (texture == null) {
				texture = RenderSystem.getDevice().createTexture("V1zir video wallpaper", 15, TextureFormat.RGBA8, width, height, 1, 1);
				view = RenderSystem.getDevice().createTextureView(texture);
			}
			frame.position(0).limit(frameBytes);
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, frame, NativeImage.Format.RGBA, 0, 0, 0, 0, width, height);
			free.offer(frame);
		}
		return view;
	}

	/** Stops ffmpeg and frees the texture (render thread). */
	@Override
	public void close() {
		closed = true;
		process.destroy();
		reader.interrupt();
		if (view != null) view.close();
		if (texture != null) texture.close();
		view = null;
		texture = null;
	}
}
