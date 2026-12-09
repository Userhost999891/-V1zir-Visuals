package dev.v1zir.visuals.gui.discord;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.discord.DiscordConfig;
import dev.v1zir.visuals.discord.DiscordLink;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The Discord link's guide: what the player does once in Discord's Developer Portal (an app of their own, its
 * Redirect, its Client ID and Secret), the two fields for those, and Connect, after which Discord itself asks them to
 * allow it (its Authorize window). With a shared app (a friend's, DiscordConfig.shared) only Connect is left. The mod
 * only ever talks to the Discord app on this PC through that app: no password, no account token. Polish in a Polish
 * game, English otherwise.
 */
public final class DiscordSetupScreen extends Screen {
	private static final String PORTAL = "https://discord.com/developers/applications";
	private static final float W = 430f;
	private static final float RADIUS = 22f;
	private static final float PAD = 16f;
	private static final float FIELD_H = 20f;
	private static final float BUTTON_H = 20f;

	@Nullable
	private final Screen parent;
	private final Anim open = new Anim(0f, 9f);
	private boolean closing;
	private final Field id = new Field(false, 20);
	private final Field secret = new Field(true, 64);
	@Nullable
	private Field focused;
	/** The window's height as laid out this frame, and the scale it is drawn at (less than 1 on a small screen). */
	private float winH;
	private float scale = 1f;
	private final Hit portal = new Hit();
	private final Hit copy = new Hit();
	private final Hit connect = new Hit();
	private final Hit disconnect = new Hit();
	private final Hit window = new Hit();
	private final Hit close = new Hit();
	private long copiedAt;
	private long caretAt = System.currentTimeMillis();

	/** A field's text: digits for the ID; the secret drawn as dots. Typing goes at its end. */
	private static final class Field {
		final boolean secret;
		final int max;
		String text = "";
		float x;
		float y;
		float w;
		final Anim lit = new Anim(0f, 18f);

		Field(boolean secret, int max) {
			this.secret = secret;
			this.max = max;
		}

		void type(String typed) {
			StringBuilder out = new StringBuilder(text);
			for (int i = 0; i < typed.length() && out.length() < max; i++) {
				char c = typed.charAt(i);
				boolean fits = secret ? c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '_'
					: c >= '0' && c <= '9';
				if (fits) out.append(c);
			}
			text = out.toString();
		}

		boolean valid() {
			return secret ? DiscordConfig.validSecret(text) : DiscordConfig.validId(text);
		}
	}

	/** Where a button was drawn, and its light. */
	private static final class Hit {
		float x;
		float y;
		float w;
		float h;
		boolean shown;
		final Anim lit = new Anim(0f, 20f);

		boolean over(double mx, double my) {
			return shown && mx >= x && mx < x + w && my >= y && my < y + h;
		}

		void place(float x, float y, float w, float h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			shown = true;
		}
	}

	public DiscordSetupScreen(@Nullable Screen parent) {
		super(Text.literal("Discord"));
		this.parent = parent;
		// The shared app's details are not shown (nor typed over): the fields are the player's own app.
		if (!DiscordConfig.shared()) {
			id.text = DiscordConfig.clientId();
			secret.text = DiscordConfig.clientSecret();
			focused = id.text.isEmpty() ? id : !secret.valid() ? secret : null;
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		// Drawn in render().
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ThemeModule theme = ModuleManager.get(ThemeModule.class);
		if (theme != null) theme.apply();
		float t = Anim.easeOutCubic(open.target(closing ? 0f : 1f).get());
		if (closing && t < 0.01f) {
			client.setScreen(parent);
			return;
		}
		boolean inWorld = client.world != null;
		Render2D.setAlpha(t);
		if (!inWorld) renderPanoramaBackground(ctx, delta);
		if (inWorld && BackdropBlur.available()) Render2D.glass(ctx, 0, 0, width, height, 0, 0x40000000);
		else Render2D.rect(ctx, 0, 0, width, height, inWorld ? 0x8C000000 : 0x99000000);

		boolean pl = DiscordWords.polish();
		// A friend's app is set up already: only Discord running and Connect are left, without the fields.
		boolean shared = DiscordConfig.shared();
		if (shared) focused = null;
		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.regular();
		SdfFont medium = Fonts.medium();
		String[][] steps = shared ? sharedSteps(pl) : steps(pl);
		// The steps' words as they wrap beside their buttons, and the note at the foot.
		float stepW = W - PAD * 2f - 22f - 92f;
		List<List<String>> stepLines = new java.util.ArrayList<>();
		for (String[] step : steps) stepLines.add(DiscordWords.wrap(font, step[1], 6.3f, stepW));
		List<String> note = DiscordWords.wrap(font, shared
			? pl ? "Bezpiecznie: mod łączy się tylko z aplikacją Discord na tym komputerze, a Ty zatwierdzasz to w okienku Discorda (jak w grach i Spotify). Nie podajesz hasła ani tokenu konta."
				: "Safe: the mod only talks to the Discord app on this PC, and you approve it in Discord's own window (as games and Spotify do). No password or account token is asked for."
			: pl ? "Bezpiecznie: mod łączy się tylko z aplikacją Discord na tym komputerze, przez Twoją własną aplikację z portalu (jak gry i Spotify). Nie podajesz hasła ani tokenu konta, a dane zostają u Ciebie w config/v1zir/discord.json."
				: "Safe: the mod only talks to the Discord app on this PC, through your own app from the portal (as games and Spotify do). No password or account token is asked for, and the details stay with you in config/v1zir/discord.json.",
			5.8f, W - PAD * 2f - 14f);
		// The height the window needs: the header, the steps, the fields, the status, the buttons and the note.
		float contentH = 68f;
		for (List<String> lines : stepLines) contentH += 22f + lines.size() * 8.4f;
		if (!shared) contentH += 4f + (FIELD_H + 16f) * 2f;
		contentH += 14f + BUTTON_H + 12f + note.size() * 7.6f + PAD - 4f;
		winH = contentH;
		scale = Math.min(1f, Math.min((width - 16f) / W, (height - 16f) / winH));
		float s = scale * (0.92f + 0.08f * t);
		double mx = (mouseX - width / 2.0) / scale + W / 2.0;
		double my = (mouseY - height / 2.0) / scale + winH / 2.0;
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(width / 2f, height / 2f + (1f - t) * 12f);
		ctx.getMatrices().scale(s, s);
		ctx.getMatrices().translate(-W / 2f, -winH / 2f);

		Render2D.shadow(ctx, 0f, 8f, W, winH, RADIUS, 34f, 0x99000000);
		Render2D.glow(ctx, 0f, 0f, W, winH, RADIUS, 26f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 50), ColorUtil.withAlpha(Theme.accent(), 26));
		Render2D.panel(ctx, 0f, 0f, W, winH, RADIUS, 0, Ui.LIT);

		// The header: Discord's colour, what this is, and the close button.
		float y = PAD;
		Render2D.circle(ctx, PAD + 14f, y + 14f, 14f, DiscordWords.BLURPLE);
		Render2D.icon(ctx, Icons.GAMEPAD_2, PAD + 14f, y + 14f, 15f, 0xFFFFFFFF);
		Render2D.textMiddle(ctx, bold, pl ? "Discord w grze" : "Discord in the game", PAD + 36f, y + 8f, 10f, Theme.text());
		Render2D.textMiddle(ctx, medium, medium.trim(pl ? "Wiadomości prywatne jako powiadomienia i okno Discorda, którym sterujesz w grze."
			: "Private messages as notifications, and Discord's window to use in the game.", 6.3f, W - PAD * 2f - 60f), PAD + 36f, y + 21f, 6.3f, Theme.textDim());
		close.place(W - PAD - 18f, y + 5f, 18f, 18f);
		float cl = close.lit.target(close.over(mx, my) ? 1f : 0f).get();
		Render2D.circle(ctx, close.x + 9f, close.y + 9f, 9f, ColorUtil.withAlpha(0xFFFFFF, Math.round(16f + 30f * cl)));
		Render2D.icon(ctx, Icons.X, close.x + 9f, close.y + 9f, 9f, ColorUtil.lerp(Theme.textDim(), 0xFFFFFFFF, cl));
		y += 40f;
		Render2D.rect(ctx, PAD, y, W - PAD * 2f, 1f, ColorUtil.withAlpha(0xFFFFFF, 18));
		y += 12f;

		// The steps, each with its number, title, words, and its button where it has one.
		portal.shown = false;
		copy.shown = false;
		for (int i = 0; i < steps.length; i++) {
			String[] step = steps[i];
			Render2D.circle(ctx, PAD + 8f, y + 6f, 8f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 60));
			Render2D.ring(ctx, PAD + 8f, y + 6f, 7.6f, 1f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 200));
			Render2D.textCentered(ctx, bold, String.valueOf(i + 1), PAD + 8f, Render2D.middle(bold, y + 6f, 7f), 7f, 0xFFFFFFFF);
			float tx = PAD + 22f;
			Render2D.textMiddle(ctx, bold, step[0], tx, y + 6f, 7.6f, Theme.text());
			List<String> lines = stepLines.get(i);
			float ly = y + 16f;
			for (String line : lines) {
				Render2D.textMiddle(ctx, font, line, tx, ly, 6.3f, Theme.textDim());
				ly += 8.4f;
			}
			if (i == 0 && !shared) chip(ctx, portal, pl ? "Otwórz portal" : "Open portal", Icons.EXTERNAL_LINK, W - PAD, y, mx, my);
			if (i == 1 && !shared) {
				boolean copied = System.currentTimeMillis() - copiedAt < 1500L;
				chip(ctx, copy, copied ? (pl ? "Skopiowano" : "Copied") : (pl ? "Kopiuj adres" : "Copy address"),
					copied ? Icons.CHECK : Icons.COPY, W - PAD, y, mx, my);
			}
			y = ly + 6f;
		}

		// The fields (the player's own app).
		if (!shared) {
			y += 4f;
			field(ctx, id, "Client ID", pl ? "np. 1234567890123456789" : "e.g. 1234567890123456789", PAD, y, mx, my);
			y += FIELD_H + 16f;
			field(ctx, secret, "Client Secret", pl ? "Wklej Client Secret (Ctrl+V)" : "Paste the Client Secret (Ctrl+V)", PAD, y, mx, my);
			y += FIELD_H + 16f;
		}

		// Where the link is.
		status(ctx, PAD, y + 4f, pl, shared);
		y += 14f;

		// Connect (or, linked, open the window), and Disconnect.
		boolean linked = DiscordLink.connected();
		boolean allowed = DiscordConfig.authorized() || linked;
		connect.shown = false;
		disconnect.shown = false;
		window.shown = false;
		float bx = W - PAD;
		if (allowed) {
			String words = pl ? "Rozłącz" : "Disconnect";
			float w = bold.width(words, 7f) + 30f;
			bx -= w;
			button(ctx, disconnect, words, Icons.UNPLUG, bx, y, w, false, true, mx, my);
			bx -= 6f;
		}
		if (linked) {
			String words = pl ? "Otwórz okno Discorda" : "Open Discord's window";
			float w = bold.width(words, 7f) + 30f;
			bx -= w;
			button(ctx, window, words, Icons.APP_WINDOW, bx, y, w, true, true, mx, my);
		} else {
			boolean ready = shared || id.valid() && secret.valid();
			String words = DiscordLink.state() == DiscordLink.State.AUTHORIZING ? (pl ? "Czekam na Discorda…" : "Waiting for Discord…")
				: pl ? "Połącz" : "Connect";
			float w = bold.width(words, 7f) + 30f;
			bx -= w;
			button(ctx, connect, words, Icons.CIRCLE_CHECK, bx, y, w, true, ready, mx, my);
		}
		y += BUTTON_H + 12f;

		// Safe: what it is and where the details stay.
		Render2D.icon(ctx, Icons.SHIELD_CHECK, PAD + 4f, y + 4f, 8f, DiscordWords.GREEN);
		for (String line : note) {
			Render2D.textMiddle(ctx, font, line, PAD + 14f, y + 4f, 5.8f, Theme.textFaint());
			y += 7.6f;
		}
		ctx.getMatrices().popMatrix();
		Render2D.setAlpha(1f);
	}

	/** The guide's steps: a title and what to do. */
	private static String[][] steps(boolean pl) {
		if (pl) {
			return new String[][]{
				{"Utwórz aplikację", "Otwórz Discord Developer Portal, kliknij New Application i nadaj jej dowolną nazwę (np. Moje MC)."},
				{"Dodaj przekierowanie", "W zakładce OAuth2, w Redirects, kliknij Add Redirect, wpisz http://localhost i kliknij Save Changes."},
				{"Skopiuj dane", "Tam też skopiuj Client ID, a Client Secret utwórz przyciskiem Reset Secret. Wklej oba poniżej."},
				{"Połącz", "Discord musi być włączony na tym komputerze. Kliknij Połącz i zatwierdź okno Autoryzuj, które pokaże Discord."}};
		}
		return new String[][]{
			{"Make an app", "Open Discord's Developer Portal, click New Application and give it any name (e.g. My MC)."},
			{"Add a redirect", "On the OAuth2 page, under Redirects, click Add Redirect, type http://localhost and click Save Changes."},
			{"Copy its details", "There, copy the Client ID, and make the Client Secret with Reset Secret. Paste both below."},
			{"Connect", "Discord has to be running on this PC. Click Connect and approve the Authorize window Discord shows."}};
	}

	/** The guide with a friend's app already in the mod: Discord running, then Connect. */
	private static String[][] sharedSteps(boolean pl) {
		if (pl) {
			return new String[][]{
				{"Włącz Discorda", "Aplikacja Discord musi być włączona na tym komputerze (Discord w przeglądarce nie wystarczy)."},
				{"Połącz", "Kliknij Połącz i zatwierdź okno Autoryzuj, które pokaże Discord. Gdy Discord odmówi, poproś osobę, od której masz moda, o dodanie Twojego nicku w App Testers i przyjmij zaproszenie z maila."}};
		}
		return new String[][]{
			{"Start Discord", "The Discord app has to be running on this PC (Discord in a browser is not enough)."},
			{"Connect", "Click Connect and approve the Authorize window Discord shows. If Discord refuses, ask whoever gave you the mod to add your name under App Testers, and accept the invitation in your email."}};
	}

	/** A small button on a step's right, at its first line. */
	private void chip(DrawContext ctx, Hit hit, String words, int icon, float right, float y, double mx, double my) {
		SdfFont font = Fonts.medium();
		float w = font.width(words, 6.2f) + 22f;
		hit.place(right - w, y - 1f, w, 14f);
		float h = hit.lit.target(hit.over(mx, my) ? 1f : 0f).get();
		Render2D.round(ctx, hit.x, hit.y, w, 14f, 7f, ColorUtil.withAlpha(DiscordWords.BLURPLE, Math.round(70f + 90f * h)));
		Render2D.icon(ctx, icon, hit.x + 9f, hit.y + 7f, 7f, 0xFFFFFFFF);
		Render2D.textMiddle(ctx, font, words, hit.x + 16f, hit.y + 7f, 6.2f, 0xFFFFFFFF);
	}

	/** A field: its label over it, its box (lit while it has the keys), its text or what goes in it, and whether it is right. */
	private void field(DrawContext ctx, Field field, String label, String hint, float x, float y, double mx, double my) {
		SdfFont font = Fonts.medium();
		SdfFont bold = Fonts.semibold();
		Render2D.textMiddle(ctx, bold, label, x + 2f, y + 2f, 6.4f, Theme.textDim());
		y += 8f;
		float w = W - PAD * 2f;
		field.x = x;
		field.y = y;
		field.w = w;
		boolean has = focused == field;
		float h = field.lit.target(has ? 1f : Ui.inside(mx, my, x, y, w, FIELD_H) ? 0.4f : 0f).get();
		Render2D.round(ctx, x, y, w, FIELD_H, FIELD_H / 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(14f + 12f * h)));
		Render2D.outline(ctx, x, y, w, FIELD_H, FIELD_H / 2f, 1f,
			has ? ColorUtil.withAlpha(DiscordWords.BLURPLE, 230) : ColorUtil.withAlpha(0xFFFFFF, Math.round(26f + 30f * h)));
		Render2D.icon(ctx, field.secret ? Icons.KEY_ROUND : Icons.HASH, x + 11f, y + FIELD_H / 2f, 8f, Theme.textDim());
		float tx = x + 21f;
		float room = w - 21f - 24f;
		String shown;
		int color;
		if (field.text.isEmpty()) {
			shown = hint;
			color = Theme.textFaint();
		} else {
			shown = field.secret ? "•".repeat(Math.min(field.text.length(), 48)) : field.text;
			color = Theme.text();
		}
		shown = font.trim(shown, 7f, room);
		Render2D.textMiddle(ctx, font, shown, tx, y + FIELD_H / 2f, 7f, color);
		if (has && (System.currentTimeMillis() - caretAt) % 1000L < 550L) {
			float cx = tx + (field.text.isEmpty() ? 0f : font.width(shown, 7f)) + 1f;
			Render2D.rect(ctx, cx, y + 5f, 0.8f, FIELD_H - 10f, DiscordWords.BLURPLE);
		}
		if (!field.text.isEmpty()) {
			boolean ok = field.valid();
			Render2D.icon(ctx, ok ? Icons.CIRCLE_CHECK : Icons.CIRCLE_ALERT, x + w - 12f, y + FIELD_H / 2f, 8.5f,
				ok ? DiscordWords.GREEN : DiscordWords.AMBER);
		}
	}

	/** Where the link is, in a coloured line. */
	private void status(DrawContext ctx, float x, float y, boolean pl, boolean shared) {
		SdfFont font = Fonts.medium();
		DiscordLink.State state = DiscordLink.state();
		String words;
		int color;
		int icon;
		if (state == DiscordLink.State.CONNECTED) {
			words = (pl ? "Połączono jako " : "Linked as ") + DiscordLink.userName();
			color = DiscordWords.GREEN;
			icon = Icons.CIRCLE_CHECK;
		} else if (state == DiscordLink.State.FAILED) {
			words = DiscordWords.problem();
			color = DiscordWords.RED;
			icon = Icons.CIRCLE_ALERT;
		} else if (!shared && (!id.valid() || !secret.valid())) {
			words = id.text.isEmpty() || secret.text.isEmpty() ? (pl ? "Wpisz Client ID i Client Secret z kroku 3" : "Fill in the Client ID and Client Secret from step 3")
				: (pl ? "Sprawdź pola: Client ID to same cyfry, Client Secret to około 32 znaki" : "Check the fields: the Client ID is all digits, the Client Secret about 32 characters");
			color = Theme.textDim();
			icon = Icons.INFO;
		} else if (state == DiscordLink.State.SEARCHING) {
			words = pl ? "Czekam na aplikację Discord na tym komputerze… włącz ją" : "Waiting for the Discord app on this PC… start it";
			color = DiscordWords.AMBER;
			icon = Icons.HOURGLASS;
		} else if (state == DiscordLink.State.AUTHORIZING) {
			words = pl ? "Discord pokazał okno Autoryzuj: zatwierdź je w Discordzie" : "Discord shows its Authorize window: approve it in Discord";
			color = DiscordWords.BLURPLE;
			icon = Icons.BELL;
		} else if (state == DiscordLink.State.CONNECTING) {
			words = pl ? "Łączę…" : "Connecting…";
			color = Theme.textDim();
			icon = Icons.HOURGLASS;
		} else {
			words = pl ? "Gotowe: kliknij Połącz" : "Ready: click Connect";
			color = Theme.textDim();
			icon = Icons.INFO;
		}
		Render2D.icon(ctx, icon, x + 4f, y, 8f, color);
		Render2D.textMiddle(ctx, font, font.trim(words, 6.6f, W - PAD * 2f - 14f), x + 14f, y, 6.6f, color);
	}

	/** A round-ended button: filled in Discord's colour (main) or a quiet one; dim while it cannot be used. */
	private void button(DrawContext ctx, Hit hit, String words, int icon, float x, float y, float w, boolean main, boolean usable,
						double mx, double my) {
		hit.place(x, y, w, BUTTON_H);
		hit.shown = usable;
		float h = hit.lit.target(usable && hit.over(mx, my) ? 1f : 0f).get();
		int fill = main ? ColorUtil.lerp(DiscordWords.BLURPLE, 0xFF7983F5, h) : ColorUtil.withAlpha(0xFFFFFF, Math.round(18f + 26f * h));
		if (!usable) fill = ColorUtil.withAlpha(main ? DiscordWords.BLURPLE : 0xFFFFFF, main ? 70 : 12);
		Render2D.round(ctx, x, y, w, BUTTON_H, BUTTON_H / 2f, fill);
		if (!main) Render2D.outline(ctx, x, y, w, BUTTON_H, BUTTON_H / 2f, 1f, ColorUtil.withAlpha(DiscordWords.RED, Math.round(90f + 100f * h)));
		SdfFont bold = Fonts.semibold();
		int color = usable ? 0xFFFFFFFF : 0x80FFFFFF;
		Render2D.icon(ctx, icon, x + 12f, y + BUTTON_H / 2f, 8f, main ? color : ColorUtil.lerp(0xFFFF9A9C, 0xFFFFFFFF, h));
		Render2D.textMiddle(ctx, bold, words, x + 21f, y + BUTTON_H / 2f, 7f, color);
	}

	// ------------------------------------------------------------------ input

	private double localX(double mx) {
		return (mx - width / 2.0) / scale + W / 2.0;
	}

	private double localY(double my) {
		return (my - height / 2.0) / scale + winH / 2.0;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (closing || click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
		double mx = localX(click.x());
		double my = localY(click.y());
		if (close.over(mx, my)) {
			close();
			return true;
		}
		if (portal.over(mx, my)) {
			try {
				Util.getOperatingSystem().open(PORTAL);
			} catch (RuntimeException e) {
				V1zir.LOGGER.warn("The Developer Portal could not be opened ({})", e.getClass().getSimpleName());
			}
			return true;
		}
		if (copy.over(mx, my)) {
			client.keyboard.setClipboard(DiscordLink.REDIRECT_URI);
			copiedAt = System.currentTimeMillis();
			return true;
		}
		if (connect.over(mx, my)) {
			connect();
			return true;
		}
		if (disconnect.over(mx, my)) {
			DiscordLink.disconnect();
			return true;
		}
		if (window.over(mx, my)) {
			// Back to the window it was opened from, or a new one.
			client.setScreen(parent instanceof DiscordScreen ? parent : new DiscordScreen(parent));
			return true;
		}
		for (Field field : DiscordConfig.shared() ? new Field[0] : new Field[]{id, secret}) {
			if (Ui.inside(mx, my, field.x, field.y, field.w, FIELD_H)) {
				focus(field);
				return true;
			}
		}
		focus(null);
		// A click beside the window closes it.
		if (mx < 0 || mx > W || my < 0 || my > winH) close();
		return true;
	}

	private void focus(@Nullable Field field) {
		focused = field;
		caretAt = System.currentTimeMillis();
	}

	/** Saves the details (new ones replace the old, and Discord asks again), turns the link on, and asks Discord. */
	private void connect() {
		// A friend's app: its details are in the mod already.
		if (!DiscordConfig.shared()) {
			if (!id.valid() || !secret.valid()) return;
			if (!id.text.equals(DiscordConfig.clientId()) || !secret.text.equals(DiscordConfig.clientSecret())) {
				DiscordConfig.setApp(id.text, secret.text);
			}
		}
		DiscordModule module = ModuleManager.get(DiscordModule.class);
		if (module != null && !module.isEnabled()) module.setEnabled(true, false);
		DiscordLink.connect();
		focus(null);
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		int key = input.key();
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (focused != null) focus(null);
			else close();
			return true;
		}
		if (key == GLFW.GLFW_KEY_TAB) {
			if (!DiscordConfig.shared()) focus(focused == id ? secret : id);
			return true;
		}
		if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
			if (focused == id && !secret.valid()) focus(secret);
			else connect();
			return true;
		}
		if (focused == null) return super.keyPressed(input);
		boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
		caretAt = System.currentTimeMillis();
		if (ctrl && key == GLFW.GLFW_KEY_V) {
			focused.type(client.keyboard.getClipboard().strip());
			return true;
		}
		if (key == GLFW.GLFW_KEY_BACKSPACE) {
			// Ctrl+Backspace (or the whole secret, which shows only dots) clears it.
			if (ctrl || focused.secret) focused.text = "";
			else if (!focused.text.isEmpty()) focused.text = focused.text.substring(0, focused.text.length() - 1);
			return true;
		}
		if (key == GLFW.GLFW_KEY_DELETE) {
			focused.text = "";
			return true;
		}
		return true;
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (focused != null && input.isValidChar()) {
			focused.type(input.asString());
			caretAt = System.currentTimeMillis();
		}
		return true;
	}

	@Override
	public void close() {
		closing = true;
	}
}
