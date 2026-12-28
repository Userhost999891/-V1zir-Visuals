package dev.v1zir.visuals.gui.custom;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.render.V1zirPipelines;
import dev.v1zir.visuals.render.font.AtlasTexture;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.font.GlyphMetrics;
import net.minecraft.client.font.GlyphProvider;
import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.BookEditScreen;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.client.gui.screen.ingame.BookSigningScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Custom UI's "Smooth text": what the game itself writes on the screen (titles, lists, tooltips, counts) in the font of
 * this interface. The game's text renderer asks here for its letters (TextRendererMixin), so it measures, wraps and draws
 * with the same ones; they come out of the interface's distance fields and are sharp at every GUI scale and size. A
 * letter the font lacks stays the game's, and so does all text in the world and on signs and books, whose lines the game
 * lays out for its own font.
 */
public final class SmoothText {
	/** Size of the letters, ascender to descender: their capitals come out six pixels high, the game's are seven. */
	private static final float SIZE = 10.2f;
	/** The base line under the top of the game's line (it puts its own seven pixels down). */
	private static final float BASELINE = 6.7f;
	/** The soft shadow the game's hard one becomes: how far down, how far it fades (in distance units), how dense. */
	private static final float SHADOW_DOWN = 0.55f;
	private static final int SHADOW_SOFTNESS = Math.round(0.16f * 256f);
	private static final float SHADOW_ALPHA = 0.55f;
	private static final int WEIGHT = Math.round(0.02f * 256f);
	/** How far past its outline a letter's shadow reaches, in GUI pixels. */
	private static final float SPREAD = 0.8f;
	private static final float COUNT_SIZE = 8.4f;
	private static final Render2D.TextStyle COUNT = new Render2D.TextStyle().weight(0.05f).shadow(0xD0000000);

	private static boolean on;
	private static boolean world;
	/** A menu's own text is being drawn (not the HUD's, the chat's or an inventory's). */
	private static boolean menus;
	private static @Nullable Screen seen;
	private static boolean plain;
	private static @Nullable SdfFont font;
	private static @Nullable SdfFont bold;
	/** The letters over the game's two providers of its font (its plain text renderer's and its validating one's). */
	private static final Letters[] LETTERS = new Letters[2];
	private static int next;

	private SmoothText() {
	}

	/** Once a frame, before anything is drawn: whether the option is on, and in which font. */
	public static void frame() {
		MinecraftClient client = MinecraftClient.getInstance();
		world = false;
		menus = false;
		boolean now = CustomUi.smoothText();
		SdfFont medium = Fonts.medium();
		if (now == on && medium == font) return;
		font = medium;
		bold = Fonts.bold();
		LETTERS[0] = LETTERS[1] = null;
		on = now;
		// The chat keeps its lines as they were wrapped: once more, in the new font.
		if (client.inGameHud != null) client.inGameHud.getChatHud().reset();
	}

	/** The world is being drawn (with its hands and labels), or no longer. */
	public static void world(boolean drawing) {
		world = drawing;
	}

	/** One of the game's menus begins to draw, or the screen has drawn (null). */
	public static void menu(@Nullable Screen screen) {
		menus = screen != null && !(screen instanceof ChatScreen) && !(screen instanceof HandledScreen<?>);
	}

	/** What the game's text renderer takes its letters from: its own, or these in their place. */
	public static GlyphProvider over(StyleSpriteSource source, GlyphProvider game) {
		if (!on || world || font == null || !StyleSpriteSource.DEFAULT.equals(source) || !RenderSystem.isOnRenderThread()) return game;
		Screen screen = MinecraftClient.getInstance().currentScreen;
		if (screen != seen) {
			seen = screen;
			plain = screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen || screen instanceof BookSigningScreen
				|| screen instanceof BookScreen;
		}
		if (plain) return game;
		for (Letters letters : LETTERS) if (letters != null && letters.game == game) return letters;
		next = 1 - next;
		return LETTERS[next] = new Letters(game, font, bold);
	}

	/**
	 * A stack's count over its item at (x, y), in the slot's corner: smaller than the game's other words, so that it stays
	 * inside the slot and leaves the item to be seen. A count can come in a colour of its own (while items are dealt out).
	 */
	public static boolean count(DrawContext ctx, String count, int x, int y) {
		if (!on || world || count.isEmpty()) return false;
		int color = 0xFFFFFF;
		if (count.charAt(0) == Formatting.FORMATTING_CODE_PREFIX && count.length() > 2) {
			Formatting format = Formatting.byCode(count.charAt(1));
			if (format != null && format.getColorValue() != null) color = format.getColorValue();
			count = count.substring(2);
		}
		SdfFont font = Fonts.semibold();
		for (int i = 0; i < count.length(); i++) if (!font.covers(count.charAt(i))) return false;
		COUNT.color = 0xFF000000 | color;
		float size = count.length() > 3 ? COUNT_SIZE * 3f / count.length() : COUNT_SIZE;
		Render2D.text(ctx, font, count, x + 16.6f - font.width(count, size), Render2D.middle(font, y + 16f - font.capHeight(size) / 2f, size), size, COUNT);
		return true;
	}

	private static int faded(int color, float alpha) {
		return alpha >= 1f ? color : ColorUtil.withAlpha(color, Math.round((color >>> 24) * alpha));
	}

	/** The game's greys and its red, green and purple for the menus, made for grey stone: a step lighter and softer here. */
	private static int calm(int color) {
		int rgb = switch (color & 0xFFFFFF) {
			case 0x555555 -> 0x9FA0AD;
			case 0x808080 -> 0xB9BAC6;
			case 0xA0A0A0, 0xAAAAAA -> 0xC8C9D4;
			case 0xFF0000, 0xFF5555 -> 0xFF6B78;
			case 0x00FF00, 0x55FF55 -> 0x9BE8B0;
			case 0xAA00AA -> 0xD2A8F5;
			default -> color & 0xFFFFFF;
		};
		return color & 0xFF000000 | rgb;
	}

	private static final class Letters implements GlyphProvider {
		private final GlyphProvider game;
		private final SdfFont font;
		private final SdfFont bold;
		private final Int2ObjectOpenHashMap<Letter> made = new Int2ObjectOpenHashMap<>();

		private Letters(GlyphProvider game, SdfFont font, SdfFont bold) {
			this.game = game;
			this.font = font;
			this.bold = bold;
		}

		@Override
		public BakedGlyph get(int codePoint) {
			Letter letter = made.get(codePoint);
			if (letter != null) return letter;
			if (!font.covers(codePoint)) return game.get(codePoint);
			letter = new Letter(game, codePoint, font.glyph(codePoint), bold.glyph(codePoint));
			made.put(codePoint, letter);
			return letter;
		}

		/** Any letter in place of one that wide, taking up that width whatever its own is: the text must not shake. */
		@Override
		public BakedGlyph getObfuscated(Random random, int width) {
			BakedGlyph any = get('!' + random.nextInt('~' - '!' + 1));
			GlyphMetrics metrics = GlyphMetrics.empty(width - 0.5f);
			return new BakedGlyph() {
				@Override
				public GlyphMetrics getMetrics() {
					return metrics;
				}

				@Override
				public TextDrawable.@Nullable DrawnGlyphRect create(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
					return any.create(x, y, color, shadowColor, style, boldOffset, shadowOffset);
				}
			};
		}
	}

	/** A letter of the interface's font in the game's text, as wide as it is in that font. */
	private static final class Letter implements BakedGlyph, GlyphMetrics {
		private final GlyphProvider game;
		private final int codePoint;
		private final SdfFont.Glyph regular;
		private final SdfFont.Glyph bold;
		private final float advance;
		private final float boldAdvance;

		private Letter(GlyphProvider game, int codePoint, SdfFont.Glyph regular, SdfFont.Glyph bold) {
			this.game = game;
			this.codePoint = codePoint;
			this.regular = regular;
			this.bold = bold;
			this.advance = regular.advance() * regular.font().k(SIZE);
			this.boldAdvance = bold.advance() * bold.font().k(SIZE);
		}

		@Override
		public GlyphMetrics getMetrics() {
			return this;
		}

		@Override
		public float getAdvance() {
			return advance;
		}

		@Override
		public float getAdvance(boolean bold) {
			return bold ? boldAdvance : advance;
		}

		@Override
		public float getBoldOffset() {
			return boldAdvance - advance;
		}

		@Override
		public float getShadowOffset() {
			return SHADOW_DOWN;
		}

		@Override
		public TextDrawable.@Nullable DrawnGlyphRect create(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
			SdfFont.Glyph glyph = style.isBold() ? bold : regular;
			if (!glyph.visible()) return null;
			// The words fade with the menu they are on.
			float alpha = Render2D.alpha();
			return new Drawn(this, glyph, x, y, faded(menus ? calm(color) : color, alpha), faded(shadowColor, alpha), style);
		}
	}

	/** One letter where it is drawn. */
	public record Drawn(Letter letter, SdfFont.Glyph glyph, float x, float y, int color, int shadow, Style style) implements TextDrawable.DrawnGlyphRect {
		/** The atlas page of the letter as the interface's own text samples it (GlyphGuiElementRenderStateMixin). */
		public TextureSetup setup() {
			return AtlasTexture.prepare(glyph.page());
		}

		@Override
		public void render(Matrix4f matrix, VertexConsumer vertices, int light, boolean flat) {
			if (!flat) {
				// Not on the screen's own layer (another mod's text in the world): the game's letter, in the game's layer.
				TextDrawable game = game();
				if (game != null) game.render(matrix, vertices, light, false);
				return;
			}
			if (shadow >>> 24 != 0) {
				int soft = Math.round((shadow >>> 24) * SHADOW_ALPHA) << 24 | shadow & 0xFFFFFF;
				quad(matrix, vertices, y + BASELINE + SHADOW_DOWN, soft, SHADOW_SOFTNESS);
			}
			quad(matrix, vertices, y + BASELINE, color, 0);
		}

		private void quad(Matrix4f matrix, VertexConsumer vertices, float base, int color, int softness) {
			float k = glyph.font().k(SIZE);
			float left = x + glyph.x0() * k;
			float right = x + glyph.x1() * k;
			float top = base + glyph.y0() * k;
			float bottom = base + glyph.y1() * k;
			// Slanted about the base line, as the game slants its own.
			float slant = style.isItalic() ? 0.2f : 0f;
			float upper = (base - top) * slant;
			float lower = (base - bottom) * slant;
			vertices.vertex(matrix, left + upper, top, 0f).texture(glyph.u0(), glyph.v0()).color(color).light(WEIGHT, softness);
			vertices.vertex(matrix, left + lower, bottom, 0f).texture(glyph.u0(), glyph.v1()).color(color).light(WEIGHT, softness);
			vertices.vertex(matrix, right + lower, bottom, 0f).texture(glyph.u1(), glyph.v1()).color(color).light(WEIGHT, softness);
			vertices.vertex(matrix, right + upper, top, 0f).texture(glyph.u1(), glyph.v0()).color(color).light(WEIGHT, softness);
		}

		private TextDrawable.@Nullable DrawnGlyphRect game() {
			BakedGlyph game = letter.game.get(letter.codePoint);
			return game.create(x, y, color, shadow, style, game.getMetrics().getBoldOffset(), game.getMetrics().getShadowOffset());
		}

		@Override
		public RenderLayer getRenderLayer(TextRenderer.TextLayerType type) {
			TextDrawable game = game();
			return game != null ? game.getRenderLayer(type) : letter.game.get('.').create(0f, 0f, 0, 0, Style.EMPTY, 0f, 0f).getRenderLayer(type);
		}

		@Override
		public GpuTextureView textureView() {
			return AtlasTexture.view(glyph.page());
		}

		@Override
		public RenderPipeline getPipeline() {
			return V1zirPipelines.TEXT;
		}

		// The outline's box without the field's padding around it: what the game stacks its layers by.
		@Override
		public float getEffectiveMinX() {
			return x + (glyph.x0() + SdfFont.PADDING) * glyph.font().k(SIZE);
		}

		@Override
		public float getEffectiveMinY() {
			return y + BASELINE + (glyph.y0() + SdfFont.PADDING) * glyph.font().k(SIZE);
		}

		@Override
		public float getEffectiveMaxX() {
			return x + (glyph.x1() - SdfFont.PADDING) * glyph.font().k(SIZE);
		}

		@Override
		public float getEffectiveMaxY() {
			return y + BASELINE + (glyph.y1() - SdfFont.PADDING) * glyph.font().k(SIZE) + (shadow >>> 24 != 0 ? SPREAD : 0f);
		}

		// What the pointer finds: the letter's whole place in its line.
		@Override
		public float getLeft() {
			return x;
		}

		@Override
		public float getTop() {
			return y - 1f;
		}

		@Override
		public float getRight() {
			return x + letter.getAdvance(style.isBold());
		}

		@Override
		public float getBottom() {
			return y + 9f;
		}
	}
}
