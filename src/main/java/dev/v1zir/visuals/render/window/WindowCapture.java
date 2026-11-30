package dev.v1zir.visuals.render.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.PointerByReference;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One app window's picture, again and again (Window Screen's capture thread): the window's inside drawn by the app
 * into a bitmap (PrintWindow, with its full content first, which hardware drawn apps need; the title bar and frame
 * of a framed window left out, so the picture and the clicks share one origin), or copied off its window when it cannot,
 * then turned from Windows' BGRA into RGBA for the game. The newest frame waits in one slot for the render thread
 * (take); the buffers go round, so nothing is allocated per frame.
 */
public final class WindowCapture implements AutoCloseable {
	/** Only the window's inside, which is what the bitmap is the size of and what clicks are measured in. */
	private static final int PW_CLIENTONLY = 1;
	private static final int PW_RENDERFULLCONTENT = 2;
	private static final int SRCCOPY = 0xCC0020;

	private WinDef.HDC memoryDc;
	private WinDef.HBITMAP bitmap;
	private WinNT.HANDLE previous;
	private Pointer pixels;
	private int width;
	private int height;
	private int method = -1;
	private final AtomicReference<Frame> ready = new AtomicReference<>();
	private final ConcurrentLinkedQueue<ByteBuffer> free = new ConcurrentLinkedQueue<>();

	/** A picture, RGBA, width x height. */
	public record Frame(ByteBuffer pixels, int width, int height) {
	}

	/** The newest picture, or null if none came since the last one (render thread); give it back with recycle. */
	@Nullable
	public Frame take() {
		return ready.getAndSet(null);
	}

	public void recycle(Frame frame) {
		free.offer(frame.pixels());
	}

	/** Makes the bitmap the size of the window's inside. */
	public boolean prepare(WinDef.HWND target) {
		WinDef.RECT client = new WinDef.RECT();
		if (!User32.INSTANCE.GetClientRect(target, client)) return false;
		int w = client.right - client.left;
		int h = client.bottom - client.top;
		if (w <= 0 || h <= 0) return false;
		if (w == width && h == height && pixels != null) return true;
		close();
		WinDef.HDC screen = User32.INSTANCE.GetDC(null);
		if (screen == null) return false;
		try {
			WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
			info.bmiHeader.biSize = info.bmiHeader.size();
			info.bmiHeader.biWidth = w;
			// Negative: top row first.
			info.bmiHeader.biHeight = -h;
			info.bmiHeader.biPlanes = (short) 1;
			info.bmiHeader.biBitCount = (short) 32;
			info.bmiHeader.biCompression = 0;
			PointerByReference bits = new PointerByReference();
			WinDef.HBITMAP made = GDI32.INSTANCE.CreateDIBSection(screen, info, 0, bits, null, 0);
			if (made == null || bits.getValue() == null) return false;
			WinDef.HDC dc = GDI32.INSTANCE.CreateCompatibleDC(screen);
			if (dc == null) {
				GDI32.INSTANCE.DeleteObject(made);
				return false;
			}
			memoryDc = dc;
			bitmap = made;
			previous = GDI32.INSTANCE.SelectObject(dc, made);
			pixels = bits.getValue();
			width = w;
			height = h;
			return true;
		} finally {
			User32.INSTANCE.ReleaseDC(null, screen);
		}
	}

	/** One picture of the window into the slot; false if no way of drawing it gave anything. */
	public boolean capture(WinDef.HWND target) {
		if (pixels == null) return false;
		if (method >= 0 && attempt(target, method)) {
			publish();
			return true;
		}
		for (int candidate = 0; candidate < 3; candidate++) {
			if (candidate == method || !attempt(target, candidate)) continue;
			method = candidate;
			publish();
			return true;
		}
		return false;
	}

	private boolean attempt(WinDef.HWND target, int candidate) {
		boolean drew = switch (candidate) {
			case 0 -> User32.INSTANCE.PrintWindow(target, memoryDc, PW_CLIENTONLY | PW_RENDERFULLCONTENT);
			case 1 -> User32.INSTANCE.PrintWindow(target, memoryDc, PW_CLIENTONLY);
			default -> blit(target);
		};
		return drew && !blank();
	}

	private boolean blit(WinDef.HWND target) {
		WinDef.HDC windowDc = User32.INSTANCE.GetDC(target);
		if (windowDc == null) return false;
		try {
			return GDI32.INSTANCE.BitBlt(memoryDc, 0, 0, width, height, windowDc, 0, 0, SRCCOPY);
		} finally {
			User32.INSTANCE.ReleaseDC(target, windowDc);
		}
	}

	/** All black on a grid of points: the app drew nothing this way. */
	private boolean blank() {
		IntBuffer source = MemoryUtil.memIntBuffer(Pointer.nativeValue(pixels), width * height);
		int stepX = Math.max(1, width / 10);
		int stepY = Math.max(1, height / 10);
		for (int y = 0; y < height; y += stepY) {
			for (int x = 0; x < width; x += stepX) {
				if ((source.get(y * width + x) & 0xFFFFFF) != 0) return false;
			}
		}
		return true;
	}

	/** The bitmap, BGRA, into a free buffer as opaque RGBA, and into the slot. */
	private void publish() {
		int count = width * height;
		ByteBuffer out = free.poll();
		while (out != null && out.capacity() != count * 4) out = free.poll();
		if (out == null) out = ByteBuffer.allocateDirect(count * 4).order(java.nio.ByteOrder.nativeOrder());
		// A buffer back from the render thread may have been read through: its int view starts at its position.
		out.clear();
		IntBuffer source = MemoryUtil.memIntBuffer(Pointer.nativeValue(pixels), count);
		IntBuffer target = out.asIntBuffer();
		for (int i = 0; i < count; i++) {
			int p = source.get(i);
			// Little-endian BGRA reads as ARGB; the game wants RGBA bytes, which read as ABGR.
			target.put(i, 0xFF000000 | (p & 0xFF00) | (p >> 16 & 0xFF) | (p & 0xFF) << 16);
		}
		out.position(0).limit(count * 4);
		Frame old = ready.getAndSet(new Frame(out, width, height));
		if (old != null) free.offer(old.pixels());
	}

	@Override
	public void close() {
		if (memoryDc != null) {
			if (previous != null) GDI32.INSTANCE.SelectObject(memoryDc, previous);
			GDI32.INSTANCE.DeleteDC(memoryDc);
			memoryDc = null;
		}
		if (bitmap != null) {
			GDI32.INSTANCE.DeleteObject(bitmap);
			bitmap = null;
		}
		previous = null;
		pixels = null;
		width = 0;
		height = 0;
		method = -1;
	}
}
