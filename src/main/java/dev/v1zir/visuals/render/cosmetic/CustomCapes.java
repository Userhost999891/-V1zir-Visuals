package dev.v1zir.visuals.render.cosmetic;

import dev.v1zir.visuals.V1zir;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Capes of your own: pictures and GIFs in config/v1zir/capes, each a cape named after its file. A picture twice as wide
 * as tall is a cape texture in the game's layout (64 by 32, or larger), one of 22 by 17 the cape's part of it; any
 * other is the cape's outside, cut to its shape (10 by 16) from its middle, with an inside and edges in its own colour. A GIF plays at its own pace (up to 240
 * frames). The folder is looked at when the game starts and whenever the cosmetics open; only a change loads again,
 * in the background.
 */
public final class CustomCapes {
	private static final int MAX_FRAMES = 240;
	/** Pixels per cape pixel at most: a 1024 by 512 texture for a picture, 256 by 128 per frame of a GIF. */
	private static final int MAX_SCALE = 16;
	private static final int MAX_GIF_SCALE = 4;
	private static final int MAX_TEXTURE_WIDTH = 1024;

	private static volatile List<TextureCape> loaded = List.of();
	private static volatile int version;
	private static String scanned;
	private static boolean loading;
	private static final List<Identifier> made = new ArrayList<>();

	private CustomCapes() {
	}

	/** Where the pictures go. */
	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve(V1zir.MOD_ID).resolve("capes");
	}

	/** The capes loaded from the folder (the first call looks at it). */
	public static List<TextureCape> loaded() {
		if (scanned == null) refresh();
		return loaded;
	}

	/** Goes up by one each time the loaded capes change. */
	public static int version() {
		return version;
	}

	/** Looks at the folder again (render thread): what changed is loaded in the background, then shown. */
	public static synchronized void refresh() {
		List<Path> files = files();
		StringBuilder stamp = new StringBuilder();
		for (Path file : files) {
			try {
				stamp.append(file.getFileName()).append(':').append(Files.size(file)).append(':').append(Files.getLastModifiedTime(file).toMillis()).append(';');
			} catch (IOException e) {
				stamp.append(file.getFileName()).append(";");
			}
		}
		String now = stamp.toString();
		if (now.equals(scanned) || loading) return;
		scanned = now;
		loading = true;
		CompletableFuture.supplyAsync(() -> decodeAll(files), Util.getIoWorkerExecutor())
			.whenComplete((capes, error) -> MinecraftClient.getInstance().execute(() -> {
				synchronized (CustomCapes.class) {
					loading = false;
				}
				if (error != null) V1zir.LOGGER.warn("Could not load the capes of {}", folder(), error);
				else show(capes);
			}));
	}

	private static List<Path> files() {
		Path dir = folder();
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			return List.of();
		}
		try (Stream<Path> list = Files.list(dir)) {
			return list.filter(Files::isRegularFile).filter(p -> extension(p) != null).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	private static String extension(Path file) {
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		for (String ext : new String[]{".png", ".jpg", ".jpeg", ".gif"}) {
			if (name.endsWith(ext)) return ext;
		}
		return null;
	}

	/** A file's cape: its frames in the cape layout and how long each shows (ms). */
	private record Decoded(String title, List<BufferedImage> frames, List<Integer> delays) {
	}

	private static List<Decoded> decodeAll(List<Path> files) {
		List<Decoded> out = new ArrayList<>();
		for (Path file : files) {
			String name = file.getFileName().toString();
			String title = name.substring(0, name.lastIndexOf('.')).trim();
			if (title.isEmpty()) continue;
			try {
				Decoded decoded = ".gif".equals(extension(file)) ? gif(file, title) : picture(file, title);
				if (decoded != null && !decoded.frames.isEmpty()) out.add(decoded);
			} catch (IOException | RuntimeException e) {
				V1zir.LOGGER.warn("Could not read the cape {}", file, e);
			}
		}
		return out;
	}

	private static Decoded picture(Path file, String title) throws IOException {
		BufferedImage image = ImageIO.read(file.toFile());
		if (image == null) return null;
		return new Decoded(title, List.of(layout(image, MAX_SCALE)), List.of(0));
	}

	/** A GIF's frames as they show, each drawn over the ones before as its disposal says. */
	private static Decoded gif(Path file, String title) throws IOException {
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
		if (!readers.hasNext()) return null;
		ImageReader reader = readers.next();
		try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
			reader.setInput(in, false);
			int count = reader.getNumImages(true);
			if (count <= 0) return null;
			int width = 0, height = 0;
			IIOMetadata stream = reader.getStreamMetadata();
			if (stream != null) {
				Node screen = child(stream.getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
				if (screen != null) {
					width = number(screen, "logicalScreenWidth", 0);
					height = number(screen, "logicalScreenHeight", 0);
				}
			}
			int step = Math.max(1, (count + MAX_FRAMES - 1) / MAX_FRAMES);
			List<BufferedImage> frames = new ArrayList<>();
			List<Integer> delays = new ArrayList<>();
			BufferedImage canvas = null;
			for (int i = 0; i < count; i++) {
				BufferedImage frame = reader.read(i);
				Node meta = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
				Node descriptor = child(meta, "ImageDescriptor");
				int x = descriptor != null ? number(descriptor, "imageLeftPosition", 0) : 0;
				int y = descriptor != null ? number(descriptor, "imageTopPosition", 0) : 0;
				Node control = child(meta, "GraphicControlExtension");
				// As browsers do: a delay under 20 ms plays at 100 ms.
				int delay = control != null ? number(control, "delayTime", 10) * 10 : 100;
				if (delay < 20) delay = 100;
				String disposal = control != null ? text(control, "disposalMethod") : "none";
				if (canvas == null) {
					canvas = new BufferedImage(Math.max(1, Math.max(width, x + frame.getWidth())), Math.max(1, Math.max(height, y + frame.getHeight())),
						BufferedImage.TYPE_INT_ARGB);
				}
				BufferedImage before = "restoreToPrevious".equals(disposal) ? copy(canvas) : null;
				Graphics2D g = canvas.createGraphics();
				g.drawImage(frame, x, y, null);
				g.dispose();
				if (i % step == 0) {
					frames.add(layout(canvas, MAX_GIF_SCALE));
					delays.add(delay);
				} else {
					delays.set(delays.size() - 1, delays.get(delays.size() - 1) + delay);
				}
				if ("restoreToBackgroundColor".equals(disposal)) {
					Graphics2D clear = canvas.createGraphics();
					clear.setComposite(java.awt.AlphaComposite.Clear);
					clear.fillRect(x, y, frame.getWidth(), frame.getHeight());
					clear.dispose();
				} else if (before != null) {
					canvas = before;
				}
			}
			return new Decoded(title, frames, delays);
		} finally {
			reader.dispose();
		}
	}

	/**
	 * A picture in the cape layout: as it is when it is one already (twice as wide as tall), else its middle cut to the
	 * cape's outside, with the inside a darker and the edges a slightly darker shade of its colour.
	 */
	static BufferedImage layout(BufferedImage source, int maxScale) {
		int w = source.getWidth(), h = source.getHeight();
		if (Math.abs(w - 2 * h) <= Math.max(1, h / 50)) {
			int width = Math.max(64, Math.min(MAX_TEXTURE_WIDTH, Math.min(w, 64 * maxScale)));
			return scaled(source, 0, 0, w, h, width, width / 2);
		}
		if (Math.abs(w * 17 - h * 22) <= Math.max(17, h / 2)) {
			// The cape's part of the layout alone (22 by 17, as cape makers save it): put back in its place.
			int scale = Math.max(1, Math.min(maxScale, Math.round(w / 22f)));
			BufferedImage out = new BufferedImage(64 * scale, 32 * scale, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = out.createGraphics();
			g.drawImage(scaled(source, 0, 0, w, h, 22 * scale, 17 * scale), 0, 0, null);
			g.dispose();
			return out;
		}
		int scale = Math.max(1, Math.min(maxScale, Math.round(h / 16f)));
		int fw = 10 * scale, fh = 16 * scale;
		// The middle of the picture with the cape's shape (cover, not stretch).
		float aspect = 10f / 16f;
		int cw = w, ch = h;
		if (w / (float) h > aspect) cw = Math.round(h * aspect);
		else ch = Math.round(w / aspect);
		BufferedImage front = scaled(source, (w - cw) / 2, (h - ch) / 2, cw, ch, fw, fh);
		int average = average(front);
		BufferedImage out = new BufferedImage(64 * scale, 32 * scale, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setColor(new java.awt.Color(shade(average, 0.8f), true));
		g.fillRect(0, 0, 23 * scale, 17 * scale);
		g.setColor(new java.awt.Color(shade(average, 0.55f), true));
		g.fillRect(12 * scale, scale, 10 * scale, 16 * scale);
		g.drawImage(front, scale, scale, null);
		g.dispose();
		return out;
	}

	private static BufferedImage scaled(BufferedImage source, int sx, int sy, int sw, int sh, int width, int height) {
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		boolean smaller = width < sw;
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, smaller ? RenderingHints.VALUE_INTERPOLATION_BICUBIC : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(source, 0, 0, width, height, sx, sy, sx + sw, sy + sh, null);
		g.dispose();
		return out;
	}

	private static int average(BufferedImage image) {
		long r = 0, g = 0, b = 0, n = 0;
		for (int y = 0; y < image.getHeight(); y += 2) {
			for (int x = 0; x < image.getWidth(); x += 2) {
				int p = image.getRGB(x, y);
				if ((p >>> 24) < 32) continue;
				r += p >> 16 & 0xFF;
				g += p >> 8 & 0xFF;
				b += p & 0xFF;
				n++;
			}
		}
		if (n == 0) return 0xFF303036;
		return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
	}

	private static int shade(int argb, float f) {
		int r = Math.round((argb >> 16 & 0xFF) * f), g = Math.round((argb >> 8 & 0xFF) * f), b = Math.round((argb & 0xFF) * f);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static BufferedImage copy(BufferedImage image) {
		BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.drawImage(image, 0, 0, null);
		g.dispose();
		return out;
	}

	private static Node child(Node node, String name) {
		if (node == null) return null;
		for (Node c = node.getFirstChild(); c != null; c = c.getNextSibling()) {
			if (name.equals(c.getNodeName())) return c;
		}
		return null;
	}

	private static String text(Node node, String attribute) {
		NamedNodeMap attributes = node.getAttributes();
		Node value = attributes != null ? attributes.getNamedItem(attribute) : null;
		return value != null ? value.getNodeValue() : "";
	}

	private static int number(Node node, String attribute, int fallback) {
		try {
			return Integer.parseInt(text(node, attribute));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/** The decoded capes as textures (render thread), in place of the ones before. */
	private static void show(List<Decoded> capes) {
		TextureManager textures = MinecraftClient.getInstance().getTextureManager();
		for (Identifier id : made) textures.destroyTexture(id);
		made.clear();
		List<TextureCape> out = new ArrayList<>();
		for (int c = 0; c < capes.size(); c++) {
			Decoded cape = capes.get(c);
			String slug = cape.title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
			Identifier[] frames = new Identifier[cape.frames.size()];
			int[] delays = new int[frames.length];
			for (int i = 0; i < frames.length; i++) {
				BufferedImage image = cape.frames.get(i);
				NativeImage pixels = new NativeImage(image.getWidth(), image.getHeight(), false);
				for (int y = 0; y < image.getHeight(); y++) {
					for (int x = 0; x < image.getWidth(); x++) pixels.setColorArgb(x, y, image.getRGB(x, y));
				}
				Identifier id = V1zir.id("capes/custom/" + c + "_" + slug + "/" + i);
				textures.registerTexture(id, new NativeImageBackedTexture(() -> "V1zir cape " + cape.title, pixels));
				made.add(id);
				frames[i] = id;
				delays[i] = cape.delays.get(i);
			}
			out.add(TextureCape.custom("custom_" + slug, cape.title, frames, delays));
		}
		loaded = List.copyOf(out);
		version++;
		V1zir.LOGGER.info("Capes of your own: {} from {}", out.size(), folder());
	}
}
