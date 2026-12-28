package dev.v1zir.visuals.render.wallpaper;

import dev.v1zir.visuals.render.sky.SkyPreset;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.Locale;

/**
 * One wallpaper of the title screen: a dedicated wallpaper shader (wallpaper.fsh), a sky preset seen from the menu's
 * drifting camera, or a picture (PNG, JPEG or animated GIF) or a video (MP4, WebM, MKV, MOV) from the wallpapers folder.
 * The id is what the config stores.
 */
public final class Wallpaper {
	public enum Kind {
		SHADER, SKY, IMAGE
	}

	public final Kind kind;
	public final String id;
	private final String name;
	private final String polishName;
	/** SHADER: the index wallpaper.fsh switches on. */
	public final int shader;
	@Nullable
	public final SkyPreset preset;
	@Nullable
	public final Path file;
	private final boolean gif;
	private final boolean video;
	/** The file endings of the videos that can be wallpapers (played by ffmpeg, see FFmpeg). */
	static final String[] VIDEOS = {".mp4", ".webm", ".mkv", ".mov", ".m4v", ".avi"};

	private Wallpaper(Kind kind, String id, String name, String polishName, int shader, @Nullable SkyPreset preset, @Nullable Path file) {
		this.kind = kind;
		this.id = id;
		this.name = name;
		this.polishName = polishName;
		this.shader = shader;
		this.preset = preset;
		this.file = file;
		gif = file != null && file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".gif");
		video = file != null && isVideo(file.getFileName().toString());
	}

	static boolean isVideo(String fileName) {
		String name = fileName.toLowerCase(Locale.ROOT);
		for (String ending : VIDEOS) if (name.endsWith(ending)) return true;
		return false;
	}

	static Wallpaper shader(String key, String name, String polishName, int index) {
		return new Wallpaper(Kind.SHADER, "live:" + key, name, polishName, index, null, null);
	}

	static Wallpaper sky(SkyPreset preset) {
		return new Wallpaper(Kind.SKY, "sky:" + preset.name().toLowerCase(Locale.ROOT), preset.title(), preset.title(), -1, preset, null);
	}

	static Wallpaper image(Path file) {
		String fileName = file.getFileName().toString();
		int dot = fileName.lastIndexOf('.');
		String name = dot > 0 ? fileName.substring(0, dot) : fileName;
		return new Wallpaper(Kind.IMAGE, "image:" + fileName, name, name, -1, null, file);
	}

	public String name(boolean polish) {
		return polish ? polishName : name;
	}

	/** Quick to draw: the flat scenes of wallpaper_scenes.glsl, which are worth the screen's full resolution. */
	boolean quick() {
		return kind == Kind.SHADER && shader >= Wallpapers.FIRST_SCENE;
	}

	/** An animated picture (its frames are small already, and cards share them). */
	public boolean gif() {
		return gif;
	}

	/** A video: it plays in a loop as the wallpaper, and its cards show a frame of it. */
	public boolean video() {
		return video;
	}
}
