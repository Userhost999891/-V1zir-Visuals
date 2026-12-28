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

	/** "Decoder (codec av1) not found": a video in a format this ffmpeg cannot read. */
	private static final Pattern NO_DECODER = Pattern.compile("Decoder \\(codec (\\w+)\\) not found");
	/** The video stream's codec, first word after "Video: ". */
	private static final Pattern CODEC = Pattern.compile("Video: (\\w+)");
	/** Windows' error number in a failed start ("CreateProcess error=225"). */
	private static final Pattern WINDOWS_ERROR = Pattern.compile("error=(\\d+)");

	private static boolean looked;
	@Nullable
	private static Path binary;
	/** Why there is no ffmpeg to play videos with (see problem()), or null. */
	@Nullable
	private static String problem;

	private FFmpeg() {
	}

	/** The ffmpeg to run, or null if this system has none (then videos are not wallpapers). Any thread. */
	@Nullable
	public static synchronized Path binary() {
		if (looked) return binary;
		looked = true;
		try {
			Path bundled = bundled();
			if (bundled != null) {
				// Unpacked is not enough: an antivirus can block it or take it away, which shows only once it runs.
				String failed = start(bundled);
				if (failed == null) binary = bundled;
				else {
					problem = failed;
					V1zir.LOGGER.warn("The ffmpeg of the video wallpapers ({}) does not start: {}", bundled, failed);
				}
			}
			if (binary == null && start(Path.of("ffmpeg")) == null) {
				binary = Path.of("ffmpeg");
				problem = null;
			}
		} catch (IOException | RuntimeException e) {
			V1zir.LOGGER.warn("Could not unpack ffmpeg for video wallpapers", e);
			problem = "unpack: " + e.getMessage();
		}
		if (binary == null) {
			if (problem == null) problem = "missing";
			V1zir.LOGGER.info("No ffmpeg for video wallpapers on this system ({})", problem);
		} else {
			V1zir.LOGGER.info("Video wallpapers play with {}", binary);
		}
		return binary;
	}

	/**
	 * Why videos cannot play, when they cannot: "blocked" (Windows or an antivirus stopped ffmpeg, or took it away),
	 * "missing" (no ffmpeg on this system), else what went wrong in ffmpeg's or Windows' words. Null while they can.
	 */
	@Nullable
	public static synchronized String problem() {
		binary();
		return problem;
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

	/** Runs ffmpeg -version: null when it works, else why not ("blocked", or what went wrong). */
	@Nullable
	private static String start(Path candidate) {
		try {
			Process process = new ProcessBuilder(candidate.toString(), "-hide_banner", "-version").redirectErrorStream(true).start();
			process.getInputStream().readAllBytes();
			if (!process.waitFor(10, TimeUnit.SECONDS)) {
				process.destroyForcibly();
				return "it did not answer";
			}
			return process.exitValue() == 0 ? null : "exit code " + Integer.toHexString(process.exitValue());
		} catch (IOException e) {
			String message = String.valueOf(e.getMessage());
			Matcher error = WINDOWS_ERROR.matcher(message);
			// 225: a virus found in it; 1260: a policy forbids it; 2: gone (taken away); 5: access denied.
			if (error.find() && List.of("225", "1260", "2", "5", "4551").contains(error.group(1))) return "blocked";
			return message;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return "interrupted";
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

	/** One frame of a video, or why there is none ("codec:av1" for a format this ffmpeg cannot read, else ffmpeg's words). */
	record Frame(@Nullable byte[] rgba, @Nullable String error) {
	}

	/** One frame of a video (the one start seconds in, or the first) as RGBA bytes, or why not. */
	static Frame frame(Path file, int width, int height, double startSeconds) throws IOException, InterruptedException {
		Process process = new ProcessBuilder(decode(file, width, height, false, false, startSeconds, 1)).start();
		// Its errors read on the side (a broken file can write many, and a full pipe would stop ffmpeg), the first few kept.
		StringBuilder kept = new StringBuilder();
		Thread drain = new Thread(() -> {
			try (InputStream err = process.getErrorStream()) {
				byte[] chunk = new byte[4096];
				for (int n; (n = err.read(chunk)) >= 0; ) {
					synchronized (kept) {
						if (kept.length() < 8192) kept.append(new String(chunk, 0, n, java.nio.charset.StandardCharsets.UTF_8));
					}
				}
			} catch (IOException ignored) {
				// ffmpeg ended.
			}
		}, "V1zir ffmpeg errors");
		drain.setDaemon(true);
		drain.start();
		ByteArrayOutputStream out = new ByteArrayOutputStream(width * height * 4);
		process.getInputStream().transferTo(out);
		process.waitFor(10, TimeUnit.SECONDS);
		drain.join(1000L);
		String errors;
		synchronized (kept) {
			errors = kept.toString();
		}
		byte[] bytes = out.toByteArray();
		if (bytes.length >= width * height * 4) return new Frame(bytes, null);
		Matcher codec = NO_DECODER.matcher(errors);
		if (codec.find()) return new Frame(null, "codec:" + codec.group(1));
		String first = errors.lines().map(String::strip).filter(line -> !line.isEmpty()).findFirst().orElse("no picture");
		return new Frame(null, first);
	}

	/** The codec of a file's video ("h264", "av1"...), or null if ffmpeg finds none. */
	@Nullable
	static String codec(Path file) throws IOException, InterruptedException {
		Path ffmpeg = binary();
		if (ffmpeg == null) return null;
		Process process = new ProcessBuilder(ffmpeg.toString(), "-hide_banner", "-nostdin", "-i", file.toString()).redirectErrorStream(true).start();
		String report = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		process.waitFor(10, TimeUnit.SECONDS);
		Matcher codec = CODEC.matcher(report);
		return codec.find() ? codec.group(1) : null;
	}
}
