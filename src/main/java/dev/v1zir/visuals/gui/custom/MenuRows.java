package dev.v1zir.visuals.gui.custom;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;

/**
 * What the game draws in a row of its world, server and pack lists, as Custom UI's "Lists" shows it: the picture with
 * rounded corners, a dark veil over it with the interface's icons for play and moving while the row is pointed at, slim
 * bars for the ping.
 */
public final class MenuRows {
	private static final float ROUND = 6f;
	/** The game's colours of the veil over a picture and of an incompatible pack's row. */
	private static final int VEIL = 0xA0909090;
	private static final int INCOMPATIBLE = 0xFF770000;
	private static final int GOOD = 0xFF4ADE80;
	private static final int FAIR = 0xFFFACC15;
	private static final int BAD = 0xFFFF5A6A;

	private MenuRows() {
	}

	/** A fill in a row, in its place; false when it is none of the known ones. */
	public static boolean fill(DrawContext ctx, int x0, int y0, int x1, int y1, int color) {
		if (color == VEIL) {
			Render2D.round(ctx, x0, y0, x1 - x0, y1 - y0, ROUND, 0x96060608);
			return true;
		}
		if (color == INCOMPATIBLE) {
			Render2D.round(ctx, x0, y0, x1 - x0, y1 - y0, 7f, ColorUtil.withAlpha(BAD, 46));
			return true;
		}
		return false;
	}

	/** The row's picture, its corners rounded. */
	public static void picture(DrawContext ctx, Identifier id, int x, int y, int w, int h) {
		AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(id);
		// Smoothed only as it shrinks: a small icon keeps its pixels.
		float scale = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
		FilterMode filter = texture.getGlTextureView().getWidth(0) > w * scale ? FilterMode.LINEAR : FilterMode.NEAREST;
		Render2D.image(ctx, TextureSetup.of(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(filter)), x, y, w, h, ROUND, 0xFFFFFFFF);
	}

	/** One of the game's little pictures in a row, drawn with the interface's icons; false when it is none of them. */
	public static boolean sprite(DrawContext ctx, Identifier id, int x, int y, int w, int h) {
		String path = id.getPath();
		int slash = path.indexOf('/');
		if (slash < 0) return false;
		String list = path.substring(0, slash);
		String name = path.substring(slash + 1);
		boolean lit = name.endsWith("_highlighted");
		if (lit) name = name.substring(0, name.length() - "_highlighted".length());
		switch (list) {
			case "world_list" -> {
				switch (name) {
					case "join" -> play(ctx, x + w / 2f, y + h / 2f, lit, 0xFFFFFFFF);
					case "marked_join" -> play(ctx, x + w / 2f, y + h / 2f, lit, FAIR);
					case "warning" -> sign(ctx, x, y, w, FAIR);
					case "error" -> sign(ctx, x, y, w, BAD);
					default -> {
						return false;
					}
				}
			}
			case "server_list" -> {
				switch (name) {
					case "join" -> play(ctx, x + w * 0.64f, y + h / 2f, lit, 0xFFFFFFFF);
					case "move_up" -> icon(ctx, Icons.CHEVRON_UP, x + w * 0.22f, y + h * 0.27f, 9f, lit);
					case "move_down" -> icon(ctx, Icons.CHEVRON_DOWN, x + w * 0.22f, y + h * 0.73f, 9f, lit);
					case "unreachable" -> Render2D.icon(ctx, Icons.WIFI_OFF, x + w / 2f, y + h / 2f, 9f, BAD);
					case "incompatible" -> Render2D.icon(ctx, Icons.CIRCLE_ALERT, x + w / 2f, y + h / 2f, 9f, BAD);
					default -> {
						int bars = name.charAt(name.length() - 1) - '0';
						if (bars < 1 || bars > 5) return false;
						if (name.startsWith("pinging_")) wave(ctx, x, y, w, h, bars);
						else if (name.startsWith("ping_")) bars(ctx, x, y, w, h, bars);
						else return false;
					}
				}
			}
			case "transferable_list" -> {
				switch (name) {
					case "select" -> icon(ctx, Icons.CHEVRON_RIGHT, x + w / 2f, y + h / 2f, 15f, lit);
					case "unselect" -> icon(ctx, Icons.CHEVRON_LEFT, x + w * 0.3f, y + h / 2f, 15f, lit);
					case "move_up" -> icon(ctx, Icons.CHEVRON_UP, x + w * 0.76f, y + h * 0.27f, 9f, lit);
					case "move_down" -> icon(ctx, Icons.CHEVRON_DOWN, x + w * 0.76f, y + h * 0.73f, 9f, lit);
					default -> {
						return false;
					}
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private static void icon(DrawContext ctx, int icon, float cx, float cy, float size, boolean lit) {
		Render2D.icon(ctx, icon, cx, cy, lit ? size * 1.12f : size, lit ? 0xFFFFFFFF : 0xB4FFFFFF);
	}

	/** The play button: a disc that fills under the pointer. */
	private static void play(DrawContext ctx, float cx, float cy, boolean lit, int color) {
		float r = 8.5f;
		Render2D.circle(ctx, cx, cy, r, lit ? color : ColorUtil.withAlpha(color, 52));
		Render2D.icon(ctx, Icons.PLAY, cx + 0.6f, cy, 8.5f, lit ? 0xFF0C0C0F : color);
	}

	/** A sign in the picture's corner. */
	private static void sign(DrawContext ctx, int x, int y, int w, int color) {
		Render2D.circle(ctx, x + w - 6f, y + 6f, 5f, 0xE0101014);
		Render2D.icon(ctx, Icons.CIRCLE_ALERT, x + w - 6f, y + 6f, 8f, color);
	}

	private static void bars(DrawContext ctx, int x, int y, int w, int h, int lit) {
		int color = lit >= 4 ? GOOD : lit >= 2 ? FAIR : BAD;
		for (int i = 0; i < 5; i++) bar(ctx, x, y, w, h, i, i < lit ? color : 0x38FFFFFF);
	}

	private static void wave(DrawContext ctx, int x, int y, int w, int h, int at) {
		for (int i = 0; i < 5; i++) bar(ctx, x, y, w, h, i, ColorUtil.withAlpha(0xFFFFFF, Math.max(40, 210 - 60 * Math.abs(i + 1 - at))));
	}

	private static void bar(DrawContext ctx, int x, int y, int w, int h, int i, int color) {
		float step = w / 5f;
		float height = h * (0.36f + 0.16f * i);
		Render2D.round(ctx, x + i * step + 0.2f, y + h - height, step - 0.7f, height, (step - 0.7f) / 2f, color);
	}
}
