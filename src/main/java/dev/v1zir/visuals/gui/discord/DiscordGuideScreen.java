package dev.v1zir.visuals.gui.discord;

import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.discord.DiscordNotes;
import dev.v1zir.visuals.discord.DiscordPresence;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.window.WindowLookup;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Discord Overlay's guide. At the top the status on the Discord profile (Rich Presence): how it is now, and what it
 * needs (the Discord app running; the mod's Discord application's public ID, which the mod's owner puts in
 * discord-presence.properties once). Below, for when no messages come: nothing is set up in the mod (no bot, no login),
 * the messages are the ones the Discord app shows as Windows notifications, so the Discord app has to be running and
 * its notifications on, in Discord and in Windows. Each with a button that opens where it is switched, how the messages
 * come now, and Discord's window. Polish in a Polish game, English otherwise.
 */
public final class DiscordGuideScreen extends Screen {
	private static final String WINDOWS_SETTINGS = "ms-settings:notifications";
	private static final String DEVELOPER_PORTAL = "https://discord.com/developers/applications";
	private static final float W = 430f;
	private static final float RADIUS = 22f;
	private static final float PAD = 16f;
	private static final float BUTTON_H = 20f;

	@Nullable
	private final Screen parent;
	private final Anim open = new Anim(0f, 9f);
	private boolean closing;
	/** The window's height as laid out this frame, and the scale it is drawn at (less than 1 on a small screen). */
	private float winH;
	private float scale = 1f;
	private final Hit startDiscord = new Hit();
	private final Hit presence = new Hit();
	private final Hit windowsSettings = new Hit();
	private final Hit window = new Hit();
	private final Hit turnOn = new Hit();
	private final Hit close = new Hit();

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

	public DiscordGuideScreen(@Nullable Screen parent) {
		super(Text.literal("Discord"));
		this.parent = parent;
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
		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.regular();
		SdfFont medium = Fonts.medium();
		String[][] steps = steps(pl);
		// The steps' words as they wrap beside their buttons, and the note at the foot.
		float stepW = W - PAD * 2f - 22f - 96f;
		List<List<String>> stepLines = new ArrayList<>();
		for (String[] step : steps) stepLines.add(DiscordWords.wrap(font, step[1], 6.3f, stepW));
		List<String> note = DiscordWords.wrap(font, pl
				? "Bez bota i bez logowania. Mod sam niczego nie wysyła do internetu: status przekazuje aplikacji Discord na tym komputerze, a wiadomości tylko czyta z powiadomień Windowsa."
				: "No bot and no login. The mod itself sends nothing to the internet: it hands the status to the Discord app on this PC, and only reads the messages from Windows' notifications.",
			5.8f, W - PAD * 2f - 14f);
		// What the profile status needs, when it cannot show yet.
		DiscordPresence.State presenceState = DiscordPresence.state();
		String presenceHelp = presenceHelp(pl, presenceState);
		List<String> presenceLines = presenceHelp.isEmpty() ? List.of() : DiscordWords.wrap(font, presenceHelp, 6.3f, W - PAD * 2f - 22f - 96f);
		float presenceH = 30f + (presenceLines.isEmpty() ? 0f : presenceLines.size() * 8.4f + 2f) + 14f;
		// The height the window needs: the header, the profile status, the steps, their status, the buttons and the note.
		float contentH = 68f + presenceH + 14f;
		for (List<String> lines : stepLines) contentH += 22f + lines.size() * 8.4f;
		contentH += 18f + BUTTON_H + 12f + note.size() * 7.6f + PAD - 4f;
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
		Render2D.icon(ctx, Icons.DISCORD, PAD + 14f, y + 14f, 15f, 0xFFFFFFFF);
		Render2D.textMiddle(ctx, bold, "Discord Overlay", PAD + 36f, y + 8f, 10f, Theme.text());
		Render2D.textMiddle(ctx, medium, medium.trim(pl ? "Status na profilu Discord, wiadomości w grze i okno Discorda."
			: "Your Discord profile status, messages in the game and Discord's window.", 6.3f, W - PAD * 2f - 60f), PAD + 36f, y + 21f, 6.3f, Theme.textDim());
		close.place(W - PAD - 18f, y + 5f, 18f, 18f);
		float cl = close.lit.target(close.over(mx, my) ? 1f : 0f).get();
		Render2D.circle(ctx, close.x + 9f, close.y + 9f, 9f, ColorUtil.withAlpha(0xFFFFFF, Math.round(16f + 30f * cl)));
		Render2D.icon(ctx, Icons.X, close.x + 9f, close.y + 9f, 9f, ColorUtil.lerp(Theme.textDim(), 0xFFFFFFFF, cl));
		y += 40f;
		Render2D.rect(ctx, PAD, y, W - PAD * 2f, 1f, ColorUtil.withAlpha(0xFFFFFF, 18));
		y += 12f;

		// The status on the Discord profile (Rich Presence): how it is, what it needs, and a button for it.
		presence.shown = false;
		Render2D.icon(ctx, Icons.USER, PAD + 8f, y + 6f, 10f, DiscordWords.BLURPLE);
		Render2D.textMiddle(ctx, bold, pl ? "Status na profilu (Rich Presence)" : "Profile status (Rich Presence)", PAD + 22f, y + 6f, 7.6f, Theme.text());
		String presenceChip = presenceChip(pl, presenceState);
		if (!presenceChip.isEmpty()) {
			int chipIcon = presenceState == DiscordPresence.State.SHOWING ? Icons.CHECK
				: presenceState == DiscordPresence.State.OFF ? Icons.POWER : Icons.EXTERNAL_LINK;
			chip(ctx, presence, presenceChip, chipIcon, W - PAD, y, mx, my);
		}
		presenceStatus(ctx, PAD + 18f, y + 20f);
		y += 30f;
		for (String line : presenceLines) {
			Render2D.textMiddle(ctx, font, line, PAD + 22f, y, 6.3f, Theme.textDim());
			y += 8.4f;
		}
		if (!presenceLines.isEmpty()) y += 2f;
		y += 4f;
		Render2D.rect(ctx, PAD, y, W - PAD * 2f, 1f, ColorUtil.withAlpha(0xFFFFFF, 12));
		y += 10f;
		Render2D.textMiddle(ctx, bold, pl ? "Wiadomości w grze (Windows)" : "Messages in the game (Windows)", PAD, y + 4f, 7f, Theme.textDim());
		y += 14f;

		// The steps, each with its number, title, words, and its button where it has one.
		startDiscord.shown = false;
		windowsSettings.shown = false;
		for (int i = 0; i < steps.length; i++) {
			String[] step = steps[i];
			Render2D.circle(ctx, PAD + 8f, y + 6f, 8f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 60));
			Render2D.ring(ctx, PAD + 8f, y + 6f, 7.6f, 1f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 200));
			Render2D.textCentered(ctx, bold, String.valueOf(i + 1), PAD + 8f, Render2D.middle(bold, y + 6f, 7f), 7f, 0xFFFFFFFF);
			float tx = PAD + 22f;
			Render2D.textMiddle(ctx, bold, step[0], tx, y + 6f, 7.6f, Theme.text());
			float ly = y + 16f;
			for (String line : stepLines.get(i)) {
				Render2D.textMiddle(ctx, font, line, tx, ly, 6.3f, Theme.textDim());
				ly += 8.4f;
			}
			if (i == 0) {
				String words = DiscordNotes.appRunning() ? (pl ? "Działa" : "Running") : (pl ? "Otwórz Discorda" : "Open Discord");
				chip(ctx, startDiscord, words, DiscordNotes.appRunning() ? Icons.CHECK : Icons.EXTERNAL_LINK, W - PAD, y, mx, my);
			}
			if (i == 2) chip(ctx, windowsSettings, pl ? "Ustawienia Windows" : "Windows settings", Icons.SETTINGS, W - PAD, y, mx, my);
			y = ly + 6f;
		}

		// How the messages come now.
		status(ctx, PAD, y + 6f);
		y += 18f;

		// Discord's window, or the module turned on when it is off.
		window.shown = false;
		turnOn.shown = false;
		boolean on = DiscordModule.on();
		String words = on ? (pl ? "Otwórz okno Discorda" : "Open Discord's window") : (pl ? "Włącz Discord Overlay" : "Turn Discord Overlay on");
		float w = bold.width(words, 7f) + 30f;
		button(ctx, on ? window : turnOn, words, on ? Icons.APP_WINDOW : Icons.POWER, W - PAD - w, y, w, mx, my);
		y += BUTTON_H + 12f;

		// Safe: what it reads, and that nothing leaves.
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
				{"Włącz aplikację Discord", "Discord musi działać na tym komputerze, wystarczy jego ikonka w zasobniku. Discord w przeglądarce się tu nie liczy."},
				{"Powiadomienia w Discordzie", "W Discordzie: Ustawienia użytkownika → Powiadomienia → włącz „Włącz powiadomienia na pulpicie”."},
				{"Powiadomienia w Windowsie", "System → Powiadomienia: powiadomienia i Discord na liście aplikacji muszą być włączone. Tryb „Nie przeszkadzać” może zostać: wiadomości i tak przyjdą do gry."},
				{"Gotowe", "Gdy ktoś do Ciebie napisze, w grze pojawi się powiadomienie z ikonką Discorda. Kliknij je albo ikonę Discorda, a otworzy się okno Discorda w grze."}};
		}
		return new String[][]{
			{"Start the Discord app", "Discord has to be running on this PC; its tray icon is enough. Discord in a browser does not count here."},
			{"Notifications in Discord", "In Discord: User Settings → Notifications → turn on Enable Desktop Notifications."},
			{"Notifications in Windows", "System → Notifications: notifications, and Discord in the list of apps, have to be on. Do not disturb can stay on: the messages still come into the game."},
			{"Done", "When someone writes to you, a notification with Discord's badge shows in the game. Click it, or Discord's icon, and Discord's window opens in the game."}};
	}

	/**
	 * What is wrong with Discord Overlay, in words, for a one-time hint in the game ("" when nothing is). Only while the
	 * Discord app runs (a player without Discord is not told), and only what a setting fixes: the messages first (Discord
	 * or Windows has notifications off), then the profile status (no application ID, or one Discord refused).
	 */
	public static String hint() {
		boolean running = DiscordNotes.appRunning();
		DiscordNotes.State notes = DiscordNotes.state();
		if (running && (notes == DiscordNotes.State.NO_LIST || notes == DiscordNotes.State.WAITING
			|| notes == DiscordNotes.State.BLOCKED || notes == DiscordNotes.State.FAILED)) {
			return DiscordWords.notesHint();
		}
		DiscordPresence.State presence = DiscordPresence.state();
		if (presence == DiscordPresence.State.REFUSED || presence == DiscordPresence.State.FAILED
			|| presence == DiscordPresence.State.NO_APP && running) {
			return DiscordWords.presenceHint();
		}
		return "";
	}

	/** What the profile status needs, when it cannot show yet ("" when it shows or only waits). */
	private static String presenceHelp(boolean pl, DiscordPresence.State state) {
		return switch (state) {
			case NO_APP -> pl
				? "Raz, dla właściciela moda: Developer Portal → New Application, nazwa „Aesthetic Visuals”, skopiuj Application ID do discord-presence.properties (główny katalog projektu) i zbuduj moda. To ID nie jest sekretem."
				: "Once, for the mod's owner: Developer Portal → New Application named Aesthetic Visuals, copy its Application ID into discord-presence.properties (the project's folder) and build the mod. That ID is not a secret.";
			case REFUSED -> pl
				? "Discord nie zna tego ID: skopiuj je jeszcze raz z Developer Portalu (General Information → Application ID)."
				: "Discord does not know that ID: copy it again from the Developer Portal (General Information → Application ID).";
			case NO_DISCORD -> pl
				? "Status idzie przez aplikację Discord na tym komputerze (zwykłą, PTB albo Canary), nie przez przeglądarkę."
				: "The status goes through the Discord app on this computer (stable, PTB or Canary), not a browser.";
			default -> "";
		};
	}

	/** The profile status's button ("" for none). */
	private static String presenceChip(boolean pl, DiscordPresence.State state) {
		return switch (state) {
			case OFF -> pl ? "Włącz" : "Turn on";
			case NO_APP, REFUSED -> "Developer Portal";
			case NO_DISCORD -> pl ? "Otwórz Discorda" : "Open Discord";
			case SHOWING -> pl ? "Działa" : "Works";
			default -> "";
		};
	}

	/** How the profile status is now, in a coloured line. */
	private void presenceStatus(DrawContext ctx, float x, float y) {
		SdfFont font = Fonts.medium();
		int color = DiscordWords.presenceDot();
		DiscordPresence.State state = DiscordPresence.state();
		int icon = color == DiscordWords.GREEN ? Icons.CIRCLE_CHECK
			: state == DiscordPresence.State.CONNECTING ? Icons.HOURGLASS
			: color == DiscordWords.RED ? Icons.CIRCLE_ALERT : Icons.INFO;
		if (color == 0xFF80848E) color = Theme.textDim();
		Render2D.icon(ctx, icon, x + 4f, y, 8f, color);
		Render2D.textMiddle(ctx, font, font.trim(DiscordWords.presence(), 6.6f, W - PAD * 2f - 18f), x + 14f, y, 6.6f, color);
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

	/** How Discord's messages come now, in a coloured line. */
	private void status(DrawContext ctx, float x, float y) {
		SdfFont font = Fonts.medium();
		int color = DiscordWords.dot();
		DiscordNotes.State state = DiscordNotes.state();
		int icon = color == DiscordWords.GREEN ? Icons.CIRCLE_CHECK
			: state == DiscordNotes.State.STARTING ? Icons.HOURGLASS
			: color == DiscordWords.RED ? Icons.CIRCLE_ALERT : Icons.INFO;
		if (color == 0xFF80848E) color = Theme.textDim();
		Render2D.icon(ctx, icon, x + 4f, y, 8f, color);
		Render2D.textMiddle(ctx, font, font.trim(DiscordWords.state(), 6.6f, W - PAD * 2f - 14f), x + 14f, y, 6.6f, color);
	}

	/** A round-ended button filled in Discord's colour. */
	private void button(DrawContext ctx, Hit hit, String words, int icon, float x, float y, float w, double mx, double my) {
		hit.place(x, y, w, BUTTON_H);
		float h = hit.lit.target(hit.over(mx, my) ? 1f : 0f).get();
		Render2D.round(ctx, x, y, w, BUTTON_H, BUTTON_H / 2f, ColorUtil.lerp(DiscordWords.BLURPLE, 0xFF7983F5, h));
		SdfFont bold = Fonts.semibold();
		Render2D.icon(ctx, icon, x + 12f, y + BUTTON_H / 2f, 8f, 0xFFFFFFFF);
		Render2D.textMiddle(ctx, bold, words, x + 21f, y + BUTTON_H / 2f, 7f, 0xFFFFFFFF);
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
		if (startDiscord.over(mx, my)) {
			if (!DiscordNotes.appRunning()) openLink("discord://-/channels/@me");
			return true;
		}
		if (presence.over(mx, my)) {
			switch (DiscordPresence.state()) {
				case OFF -> {
					DiscordModule module = ModuleManager.get(DiscordModule.class);
					if (module != null) {
						if (!module.isEnabled()) module.setEnabled(true);
						module.presence.set(true);
					}
				}
				case NO_APP, REFUSED -> openLink(DEVELOPER_PORTAL);
				case NO_DISCORD -> openLink("discord://-/channels/@me");
				default -> {
					// It shows: nothing to do.
				}
			}
			return true;
		}
		if (windowsSettings.over(mx, my)) {
			openLink(WINDOWS_SETTINGS);
			return true;
		}
		if (turnOn.over(mx, my)) {
			DiscordModule module = ModuleManager.get(DiscordModule.class);
			if (module != null && !module.isEnabled()) module.setEnabled(true);
			return true;
		}
		if (window.over(mx, my)) {
			// Back to the window it was opened from, or a new one.
			client.setScreen(parent instanceof DiscordScreen ? parent : DiscordScreen.entry(parent));
			return true;
		}
		// A click beside the window closes it.
		if (mx < 0 || mx > W || my < 0 || my > winH) close();
		return true;
	}

	/** Discord or Windows' settings opened (behind the game, which keeps the front for a moment). */
	private static void openLink(String link) {
		WindowLookup.holdFrontNow();
		try {
			Util.getOperatingSystem().open(link);
		} catch (RuntimeException e) {
			V1zir.LOGGER.warn("{} could not be opened ({})", link, e.getClass().getSimpleName());
		}
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public void close() {
		closing = true;
	}
}
