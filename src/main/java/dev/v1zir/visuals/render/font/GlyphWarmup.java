package dev.v1zir.visuals.render.font;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Makes the interface's glyphs ahead on a quiet thread of its own: every icon, and the letters, digits and signs of the
 * interface font's four weights. stb_truetype takes about a millisecond for a letter's distance field and several for
 * an icon's, so made as they were first drawn, the click GUI's first open (or a tab's first showing) made dozens at
 * once and the game stopped for a moment. Started once the game has finished loading; what it made is placed in the
 * fonts' atlases a few at a time on the client's ticks. Glyphs it did not make are still made when first drawn.
 */
public final class GlyphWarmup {
	/** Letters, digits and the signs the interface writes, Polish letters included. */
	private static final String TEXT;
	/** Lucide's icons sit in the private use area; the bundled font is subset to the icons used here. */
	private static final int ICONS_FROM = 0xE000;
	private static final int ICONS_TO = 0xF8FF;
	/** Glyphs placed in the atlases per client tick: copying each takes microseconds. */
	private static final int ADOPT_PER_TICK = 64;

	static {
		StringBuilder text = new StringBuilder();
		for (char c = '!'; c <= '~'; c++) text.append(c);
		TEXT = text.append("…·°–—ąćęłńóśźżĄĆĘŁŃÓŚŹŻ").toString();
	}

	private static boolean started;
	private static volatile boolean finished;
	/** The fonts whose made glyphs still wait to be placed (render thread). */
	private static final List<SdfFont> PENDING = new ArrayList<>();

	private GlyphWarmup() {
	}

	/** On the client's tick (render thread): starts once the game has loaded, then places what the thread made. */
	public static void tick(MinecraftClient client) {
		if (!started) {
			if (client.getOverlay() != null) return;
			started = true;
			try {
				start();
			} catch (RuntimeException e) {
				// The glyphs are made when first drawn instead.
				PENDING.clear();
				V1zir.LOGGER.warn("Glyph warm-up did not start", e);
			}
			return;
		}
		if (!finished || PENDING.isEmpty()) return;
		int budget = ADOPT_PER_TICK;
		while (budget > 0 && !PENDING.isEmpty()) {
			SdfFont font = PENDING.get(0);
			budget -= font.adopt(budget);
			if (!font.hasPrepared()) PENDING.remove(0);
			else if (budget > 0) break;
		}
	}

	private static void start() {
		// The fonts are looked up here, on the render thread (Fonts is not for other threads), in the family the theme
		// has picked.
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		Set<SdfFont> text = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Fonts.Weight weight : Fonts.Weight.values()) text.add(Fonts.ui(weight));
		SdfFont icons = Fonts.icons();
		List<SdfFont> fonts = new ArrayList<>(text);
		PENDING.addAll(fonts);
		PENDING.add(icons);
		Thread thread = new Thread(() -> run(fonts, icons), "V1zir glyph warm-up");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
	}

	private static void run(List<SdfFont> fonts, SdfFont icons) {
		long start = System.nanoTime();
		try {
			for (SdfFont font : fonts) {
				for (int i = 0; i < TEXT.length(); i++) font.prepare(TEXT.charAt(i));
			}
			long textDone = System.nanoTime();
			for (int codepoint = ICONS_FROM; codepoint <= ICONS_TO; codepoint++) {
				if (icons.has(codepoint)) icons.prepare(codepoint);
			}
			V1zir.LOGGER.info("Made the interface's glyphs ahead: {} fonts' letters in {} ms, the icons in {} ms", fonts.size(),
				(textDone - start) / 1_000_000L, (System.nanoTime() - textDone) / 1_000_000L);
		} catch (RuntimeException e) {
			// The rest are made when first drawn.
			V1zir.LOGGER.warn("Glyph warm-up stopped", e);
		} finally {
			finished = true;
		}
	}
}
