package dev.v1zir.visuals.render.wallpaper;

import dev.v1zir.visuals.V1zir;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The video decoder of the video wallpapers: an ffmpeg that comes with the mod on Windows (a small LGPL build that
 * only reads video files: see v1zir/ffmpeg/README.txt in the jar), unpacked once into the game folder; elsewhere the
 * ffmpeg on the PATH, if there is one. Nothing to install.
 */
public final class FFmpeg {
	private static final String BUNDLED = "/v1zir/ffmpeg/windows-x86_64/ffmpeg.exe";
	/** ", 1920x1080" in the video stream's line of ffmpeg's report. */
	private static final Pattern SIZE = Pattern.compile("Video: .*?, (\\d{2,5})x(\\d{2,5})");
	/** A phone's video is stored on its side with a rotation; ffmpeg turns it upright. */
	private static final Pattern ROTATION = Pattern.compile("rotation of (-?\\d+(?:\\.\\d+)?) degrees");

	private static boolean looked;
	@Nullable
	private static Path binary;

	private FFmpeg() {
	}

	/** The ffmpeg to run, or null if this system has none (then videos are not wallpapers). Any thread. */
	@Nullable
	public static synchronized Path binary() {
		if (looked) return binary;
		looked = true;
		try {
			binary = bundled();
			if (binary == null && works(Path.of("ffmpeg"))) binary = Path.of("ffmpeg");
		} catch (IOException | RuntimeException e) {
			V1zir.LOGGER.warn("Could not unpack ffmpeg for video wallpapers", e);
		}
		if (binary == null) V1zir.LOGGER.info("No ffmpeg for video wallpapers on this system");
		return binary;
	}

	public static boolean available() {
		return binary() != null;
	}

	/** The ffmpeg in the jar on 64-bit Windows, unpacked into the game folder (again only when it changed). */
	@Nullable
	private static Path bundled() throws IOException {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
		if (!os.startsWith("windows") || !(arch.contains("64") && !arch.contains("aarch"))) return null;
		try (InputStream in = FFmpeg.class.getResourceAsStream(BUNDLED)) {
			if (in == null) return null;
			byte[] bytes = in.readAllBytes();
			Path dir = FabricLoader.getInstance().getGameDir().resolve("v1zir").resolve("ffmpeg");
			Path exe = dir.resolve("ffmpeg-" + Integer.toHexString(java.util.Arrays.hashCode(bytes)) + ".exe");
			if (!Files.isRegularFile(exe) || Files.size(exe) != bytes.length) {
				Files.createDirectories(dir);
				Path part = dir.resolve(exe.getFileName() + ".part");
				Files.write(part, bytes);
				Files.move(part, exe, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
			return exe;
		}
	}

	private static boolean works(Path candidate) {
		try {
			Process process = new ProcessBuilder(candidate.toString(), "-hide_banner", "-version").redirectErrorStream(true).start();
			process.getInputStream().readAllBytes();
			return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
		} catch (IOException e) {
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/** A video's width and height as it plays (turned upright), or null if ffmpeg finds no video in the file. */
	@Nullable
	public static int[] size(Path file) throws IOException, InterruptedException {
		Path ffmpeg = binary();
		if (ffmpeg == null) return null;
		Process process = new ProcessBuilder(ffmpeg.toString(), "-hide_banner", "-nostdin", "-i", file.toString()).redirectErrorStream(true).start();
		String report = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		process.waitFor(10, TimeUnit.SECONDS);
		Matcher size = SIZE.matcher(report);
		if (!size.find()) return null;
		int w = Integer.parseInt(size.group(1));
		int h = Integer.parseInt(size.group(2));
		Matcher rotation = ROTATION.matcher(report);
		if (rotation.find() && Math.abs(Math.round(Float.parseFloat(rotation.group(1)))) % 180 == 90) return new int[]{h, w};
		return new int[]{w, h};
	}

	/** The command that decodes a video to raw RGBA frames of width x height on its output. */
	static List<String> decode(Path file, int width, int height, boolean loop, boolean realTime, double startSeconds, int frames) {
		List<String> command = new ArrayList<>();
		command.add(String.valueOf(binary()));
		command.add("-nostdin");
		command.add("-hide_banner");
		command.add("-loglevel");
		command.add("error");
		if (startSeconds > 0) {
			command.add("-ss");
			command.add(String.format(Locale.ROOT, "%.3f", startSeconds));
		}
		if (loop) {
			command.add("-stream_loop");
			command.add("-1");
		}
		if (realTime) command.add("-re");
		command.add("-i");
		command.add(file.toString());
		command.add("-an");
		command.add("-sn");
		command.add("-dn");
		command.add("-vf");
		command.add("scale=" + width + ":" + height + ":flags=bilinear");
		if (frames > 0) {
			command.add("-frames:v");
			command.add(String.valueOf(frames));
		}
		command.add("-pix_fmt");
		command.add("rgba");
		command.add("-f");
		command.add("rawvideo");
		command.add("pipe:1");
		return command;
	}

	/** One frame of a video (the one start seconds in, or the first) as RGBA bytes, or null. */
	@Nullable
	static byte[] frame(Path file, int width, int height, double startSeconds) throws IOException, InterruptedException {
		Process process = new ProcessBuilder(decode(file, width, height, false, false, startSeconds, 1)).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		ByteArrayOutputStream out = new ByteArrayOutputStream(width * height * 4);
		process.getInputStream().transferTo(out);
		process.waitFor(10, TimeUnit.SECONDS);
		byte[] bytes = out.toByteArray();
		return bytes.length >= width * height * 4 ? bytes : null;
	}
}
