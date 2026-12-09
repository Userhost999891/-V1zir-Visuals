package dev.v1zir.visuals.gui.discord;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.discord.DiscordConfig;
import dev.v1zir.visuals.discord.DiscordLink;
import dev.v1zir.visuals.discord.DiscordPictures;
import dev.v1zir.visuals.gui.clickgui.Ui;
import dev.v1zir.visuals.gui.messages.Faces;
import dev.v1zir.visuals.gui.messages.MessageBanners;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.client.DiscordModule;
import dev.v1zir.visuals.module.impl.client.ThemeModule;
import dev.v1zir.visuals.render.BackdropBlur;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.window.WindowCapture;
import dev.v1zir.visuals.render.window.WindowFeed;
import dev.v1zir.visuals.render.window.WindowLookup;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The player's Discord in the game: the Discord app's own window on this PC, live in a very round window over the game
 * (WindowFeed), where it works as on the desktop: the mouse where you point, and once you click into it the keys too
 * (Ctrl+V pastes). With the Discord link on, its bar has Discord's own mute, deafen and leave-call buttons and who you
 * are; a Discord banner's click opens it at that conversation. Escape gives the keys back to the game, a second one
 * closes it. Only on Windows is there a picture; elsewhere, or while Discord is closed or minimized, it says what to do
 * (and does it with a click).
 */
public final class DiscordScreen extends Screen {
	private static final float BAR = 34f;
	private static final float PAD = 7f;
	/** Very round: the window's corners, and the picture's inside them. */
	private static final float RADIUS = 24f;
	private static final float INNER = RADIUS - PAD;
	private static final float KNOB = 20f;
	/** Discord's shape until its first picture comes (16:10). */
	private static final float ASPECT = 0.625f;
	private static final String[] APPS = {"Discord.exe", "DiscordPTB.exe", "DiscordCanary.exe"};
	/** Discord's window, kept between openings (captured only while this screen is open). */
	private static final WindowFeed FEED = new WindowFeed("Discord", DiscordScreen::app, DiscordScreen::fps);
	/** A picture shown instead of Discord's (previews and the game tests, on any system). */
	private static boolean previewing;

	private static final int MUTE = 0;
	private static final int DEAFEN = 1;
	private static final int LEAVE = 2;
	private static final int SETTINGS = 3;
	private static final int CLOSE = 4;

	@Nullable
	private final Screen parent;
	private final Anim open = new Anim(0f, 8f);
	private boolean closing;
	private boolean started;
	private final Anim typing = new Anim(0f, 14f);
	private final Anim[] lit = new Anim[5];
	private final float[] knobX = new float[5];
	private final boolean[] knobShown = new boolean[5];
	private float knobY;
	/** The window and its picture as laid out this frame. */
	private float winX;
	private float winY;
	private float winW;
	private float winH;
	private float viewX;
	private float viewY;
	private float viewW;
	private float viewH;
	/** The placeholder's button (its bounds as drawn; 0 wide while there is none) and what it does. */
	private float actionX;
	private float actionY;
	private float actionW;
	private float actionH;
	@Nullable
	private Runnable action;
	private final Anim actionLit = new Anim(0f, 20f);
	/** Discord's pixel the mouse went to last, and the buttons held in Discord since a press on it. */
	private int movedX = -1;
	private int movedY = -1;
	private boolean leftHeld;
	private boolean rightHeld;

	public DiscordScreen(@Nullable Screen parent) {
		super(Text.literal("Discord"));
		this.parent = parent;
		for (int i = 0; i < lit.length; i++) lit[i] = new Anim(0f, 20f);
	}

	/** Opens it over the screen open now; with a conversation's channel, Discord goes to that conversation first. */
	public static void open(@Nullable Screen parent, @Nullable String channelId) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (channelId != null && !channelId.isEmpty()) DiscordLink.openChannel(channelId);
		MessageBanners.clearDiscord();
		if (client.currentScreen instanceof DiscordScreen) return;
		client.setScreen(new DiscordScreen(parent instanceof DiscordScreen screen ? screen.parent : parent));
	}

	/** The Discord icon's click (the main menu, the module's key): the window once linked, else the setup guide. */
	public static void openOrSetUp(@Nullable Screen parent) {
		MessageBanners.clearDiscord();
		MinecraftClient.getInstance().setScreen(entry(parent));
	}

	/** What the Discord icon opens: Discord's window once linked, else the guide that links it. */
	public static Screen entry(@Nullable Screen parent) {
		return DiscordConfig.authorized() || DiscordLink.connected() ? new DiscordScreen(parent) : new DiscordSetupScreen(parent);
	}

	/** Shows this picture as Discord's window from now on, without looking for Discord (previews, the game tests). */
	public static void preview(WindowCapture.Frame picture) {
		previewing = true;
		MinecraftClient.getInstance().execute(() -> FEED.show(picture));
	}

	/** Back to Discord's own window. */
	public static void stopPreview() {
		previewing = false;
	}

	/** The Discord app with a window open (the stable one, else a test build), by its file name. */
	private static String app() {
		List<String> open = WindowLookup.appsLater(4_000L);
		for (String name : APPS) {
			for (String running : open) if (running.equalsIgnoreCase(name)) return running;
		}
		return APPS[0];
	}

	private static double fps() {
		DiscordModule module = ModuleManager.get(DiscordModule.class);
		return module != null ? module.fps.get() : 30.0;
	}

	/** Discord's window captured from the first frame on (again after the screen came back from the guide). */
	private void start() {
		if (started) return;
		started = true;
		if (!previewing && WindowLookup.supported()) FEED.start();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void tick() {
		FEED.tick();
		// The game left (Alt+Tab): Discord stops taking its keys, as it would.
		if (FEED.focused() && !client.isWindowFocused()) FEED.focus(false);
	}

	// ------------------------------------------------------------------ drawing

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
		start();
		DiscordModule.seen();
		FEED.upload();
		FEED.shown();
		boolean inWorld = client.world != null;
		Render2D.setAlpha(t);
		if (!inWorld) renderPanoramaBackground(ctx, delta);
		if (inWorld && BackdropBlur.available()) Render2D.glass(ctx, 0, 0, width, height, 0, 0x40000000);
		else Render2D.rect(ctx, 0, 0, width, height, inWorld ? 0x8C000000 : 0x99000000);

		layout();
		float s = 0.9f + 0.1f * t;
		ctx.getMatrices().pushMatrix();
		ctx.getMatrices().translate(width / 2f, height / 2f + (1f - t) * 14f);
		ctx.getMatrices().scale(s, s);
		ctx.getMatrices().translate(-width / 2f, -height / 2f);

		Render2D.shadow(ctx, winX, winY + 8f, winW, winH, RADIUS, 34f, 0x99000000);
		Render2D.glow(ctx, winX, winY, winW, winH, RADIUS, 26f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 46), ColorUtil.withAlpha(Theme.accent(), 26));
		Render2D.panel(ctx, winX, winY, winW, winH, RADIUS, 0, Ui.LIT);
		// A thin line of Discord's colour along the top, fading out at its ends.
		float lineW = winW * 0.5f;
		Render2D.gradientH(ctx, winX + (winW - lineW) / 2f, winY, lineW / 2f, 1f, 0f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 0),
			ColorUtil.withAlpha(DiscordWords.BLURPLE, 200));
		Render2D.gradientH(ctx, winX + winW / 2f, winY, lineW / 2f, 1f, 0f, ColorUtil.withAlpha(DiscordWords.BLURPLE, 200),
			ColorUtil.withAlpha(DiscordWords.BLURPLE, 0));

		bar(ctx, mouseX, mouseY);
		picture(ctx, mouseX, mouseY);
		tooltip(ctx, mouseX, mouseY);
		ctx.getMatrices().popMatrix();
		Render2D.setAlpha(1f);
	}

	/** The window's size: Discord's own shape, as large as the screen allows; its picture on whole screen pixels. */
	private void layout() {
		float aspect = aspect();
		float roomW = width * 0.94f - PAD * 2f;
		float roomH = height * 0.94f - BAR - PAD;
		float picW = Math.max(120f, roomW);
		float picH = picW * aspect;
		if (picH > roomH) {
			picH = Math.max(80f, roomH);
			picW = picH / aspect;
		}
		winW = picW + PAD * 2f;
		winH = picH + BAR + PAD;
		winX = Math.round((width - winW) / 2f);
		winY = Math.round((height - winH) / 2f);
		double scale = client.getWindow().getScaleFactor();
		int pixelX = (int) Math.round((winX + PAD) * scale);
		int pixelY = (int) Math.round((winY + BAR) * scale);
		viewX = (float) (pixelX / scale);
		viewY = (float) (pixelY / scale);
		viewW = (float) ((int) Math.round(picW * scale) / scale);
		viewH = (float) ((int) Math.round(picH * scale) / scale);
	}

	private float aspect() {
		int pw = FEED.width(), ph = FEED.height();
		return pw > 0 && ph > 0 ? Math.max(0.35f, Math.min(1.2f, (float) ph / pw)) : ASPECT;
	}

	/** Who is linked (their picture, name and call), and Discord's buttons on the right. */
	private void bar(DrawContext ctx, int mouseX, int mouseY) {
		float cy = winY + BAR / 2f + 1f;
		float avatar = 22f;
		float ax = winX + PAD + 4f;
		float ay = cy - avatar / 2f;
		boolean linked = DiscordLink.connected();
		byte[] png = linked ? DiscordPictures.get(DiscordLink.avatarUrl()) : null;
		TextureSetup face = png != null ? Faces.picture(png) : null;
		if (face != null) {
			Render2D.image(ctx, face, ax, ay, avatar, avatar, avatar / 2f, 0xFFFFFFFF);
		} else {
			Render2D.circle(ctx, ax + avatar / 2f, cy, avatar / 2f, DiscordWords.BLURPLE);
			Render2D.icon(ctx, Icons.GAMEPAD_2, ax + avatar / 2f, cy, 12f, 0xFFFFFFFF);
		}
		// Linked (green), on its way (amber), or not (grey), on the picture's corner.
		int dot = switch (DiscordLink.state()) {
			case CONNECTED -> DiscordWords.GREEN;
			case SEARCHING, CONNECTING, AUTHORIZING -> DiscordWords.AMBER;
			case FAILED -> DiscordWords.RED;
			default -> 0xFF80848E;
		};
		Render2D.circle(ctx, ax + avatar - 2f, ay + avatar - 2f, 4.6f, 0xFF15171C);
		Render2D.circle(ctx, ax + avatar - 2f, ay + avatar - 2f, 3.2f, dot);

		// The buttons, right to left: close, settings, then (linked) leave the call, deafen, mute.
		knobY = cy - KNOB / 2f;
		float x = winX + winW - PAD - 3f - KNOB;
		knobShown[CLOSE] = true;
		knobShown[SETTINGS] = true;
		knobShown[LEAVE] = linked && DiscordLink.inVoice();
		knobShown[DEAFEN] = true;
		knobShown[MUTE] = true;
		int[] order = {CLOSE, SETTINGS, LEAVE, DEAFEN, MUTE};
		for (int i = 0; i < order.length; i++) {
			int knob = order[i];
			if (!knobShown[knob]) continue;
			knobX[knob] = x;
			knob(ctx, knob, x, knobY, mouseX, mouseY, linked);
			x -= KNOB + 5f;
			// A gap between the window's buttons and Discord's.
			if (knob == SETTINGS) x -= 6f;
		}
		float textEnd = x + KNOB - 6f;

		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();
		float tx = ax + avatar + 8f;
		String title = linked && !DiscordLink.userName().isEmpty() ? DiscordLink.userName() : "Discord";
		Render2D.textMiddle(ctx, bold, bold.trim(title, 8f, textEnd - tx), tx, cy - 4.6f, 8f, Theme.text());
		String sub;
		int subColor = Theme.textDim();
		if (linked && DiscordLink.inVoice()) {
			sub = DiscordWords.t("Na kanale głosowym", "In a voice channel") + (DiscordLink.voiceChannel().isEmpty() ? "" : ": " + DiscordLink.voiceChannel());
			subColor = DiscordWords.GREEN;
		} else if (linked) {
			sub = FEED.title().isBlank() ? DiscordWords.t("Połączono z Discordem", "Linked to Discord") : FEED.title();
		} else if (DiscordLink.state() == DiscordLink.State.FAILED) {
			sub = DiscordWords.problem();
			subColor = DiscordWords.RED;
		} else {
			sub = DiscordWords.state() + " · " + DiscordWords.t("połącz w ustawieniach obok", "link it in the settings beside");
		}
		float subSize = 6f;
		Render2D.textMiddle(ctx, font, font.trim(sub, subSize, textEnd - tx), tx, cy + 5f, subSize, subColor);
	}

	/** One round button of the bar: its icon, lit under the mouse, red while it is on (muted, deafened) or ends a call. */
	private void knob(DrawContext ctx, int knob, float x, float y, int mouseX, int mouseY, boolean linked) {
		boolean usable = knob == CLOSE || knob == SETTINGS || linked;
		boolean over = usable && Ui.inside(mouseX, mouseY, x, y, KNOB, KNOB);
		float h = lit[knob].target(over ? 1f : 0f).get();
		boolean on = knob == MUTE && DiscordLink.muted() || knob == DEAFEN && DiscordLink.deafened();
		int fill;
		if (knob == LEAVE) fill = ColorUtil.withAlpha(DiscordWords.RED, Math.round(190f + 50f * h));
		else if (on) fill = ColorUtil.withAlpha(DiscordWords.RED, Math.round(70f + 60f * h));
		else fill = ColorUtil.withAlpha(0xFFFFFF, Math.round(18f + 30f * h));
		float r = KNOB / 2f;
		Render2D.circle(ctx, x + r, y + r, r, fill);
		if (h > 0.01f) Render2D.ring(ctx, x + r, y + r, r - 0.5f, 1f, ColorUtil.withAlpha(0xFFFFFF, Math.round(70f * h)));
		int icon = switch (knob) {
			case MUTE -> DiscordLink.muted() ? Icons.MIC_OFF : Icons.MIC;
			case DEAFEN -> DiscordLink.deafened() ? Icons.HEADPHONE_OFF : Icons.HEADPHONES;
			case LEAVE -> Icons.PHONE_OFF;
			case SETTINGS -> Icons.SETTINGS;
			default -> Icons.X;
		};
		int color = !usable ? Theme.textFaint() : on ? 0xFFFFB3B5 : knob == LEAVE ? 0xFFFFFFFF : ColorUtil.lerp(Theme.textDim(), 0xFFFFFFFF, h);
		Render2D.icon(ctx, icon, x + r, y + r, 10f, color);
	}

	/** What a button under the mouse does, in a small label under it. */
	private void tooltip(DrawContext ctx, int mouseX, int mouseY) {
		boolean linked = DiscordLink.connected();
		for (int knob = 0; knob < knobX.length; knob++) {
			if (!knobShown[knob] || !Ui.inside(mouseX, mouseY, knobX[knob], knobY, KNOB, KNOB)) continue;
			String words = switch (knob) {
				case MUTE -> !linked ? DiscordWords.t("Połącz Discorda w ustawieniach, aby sterować mikrofonem", "Link Discord in the settings to control the mic")
					: DiscordLink.muted() ? DiscordWords.t("Włącz mikrofon", "Unmute") : DiscordWords.t("Wycisz mikrofon", "Mute");
				case DEAFEN -> !linked ? DiscordWords.t("Połącz Discorda w ustawieniach, aby sterować dźwiękiem", "Link Discord in the settings to control the sound")
					: DiscordLink.deafened() ? DiscordWords.t("Włącz dźwięk", "Undeafen") : DiscordWords.t("Wycisz dźwięk", "Deafen");
				case LEAVE -> DiscordWords.t("Rozłącz z kanałem głosowym", "Leave the voice channel");
				case SETTINGS -> DiscordWords.t("Połączenie i poradnik", "Link and guide");
				default -> DiscordWords.t("Zamknij (Esc)", "Close (Esc)");
			};
			SdfFont font = Fonts.medium();
			float size = 6f;
			float w = font.width(words, size) + 12f;
			float x = Math.min(knobX[knob] + KNOB / 2f - w / 2f, winX + winW - PAD - w);
			float y = knobY + KNOB + 6f;
			Render2D.round(ctx, x, y, w, 13f, 6.5f, 0xE6101114);
			Render2D.textMiddle(ctx, font, words, x + 6f, y + 6.5f, size, 0xF2FFFFFF);
			return;
		}
	}

	/** Discord's window (or why it is not there), and the keys' state on it. */
	private void picture(DrawContext ctx, int mouseX, int mouseY) {
		GpuTextureView view = FEED.view();
		boolean live = view != null && (previewing || FEED.found() && !FEED.minimized());
		actionW = 0f;
		if (!live) {
			placeholder(ctx, mouseX, mouseY);
			return;
		}
		Render2D.image(ctx, TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)), viewX, viewY, viewW, viewH, INNER, 0xFFFFFFFF);
		boolean over = Ui.inside(mouseX, mouseY, viewX, viewY, viewW, viewH);
		if ((over || leftHeld || rightHeld) && !closing) {
			int[] at = pixel(mouseX, mouseY);
			if (at != null && (at[0] != movedX || at[1] != movedY)) {
				movedX = at[0];
				movedY = at[1];
				FEED.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
			}
		}
		// Taking the keys: Discord's colour round the picture, and a pill saying how to give them back.
		float k = typing.target(FEED.focused() ? 1f : 0f).get();
		if (k > 0.01f) {
			Render2D.outline(ctx, viewX, viewY, viewW, viewH, INNER, 1.5f, ColorUtil.withAlpha(DiscordWords.BLURPLE, Math.round(230f * k)));
			SdfFont font = Fonts.medium();
			float size = 6.2f;
			String words = DiscordWords.t("Piszesz w Discordzie · Esc oddaje klawiaturę grze", "Typing in Discord · Esc gives the keys back");
			float w = font.width(words, size) + 26f;
			float h = 16f;
			float x = viewX + (viewW - w) / 2f;
			float y = viewY + viewH - h - 8f + (1f - k) * 6f;
			Render2D.round(ctx, x, y, w, h, h / 2f, ColorUtil.withAlpha(0xFF101114, Math.round(225f * k)));
			Render2D.outline(ctx, x, y, w, h, h / 2f, 1f, ColorUtil.withAlpha(DiscordWords.BLURPLE, Math.round(160f * k)));
			Render2D.icon(ctx, Icons.KEYBOARD, x + 10f, y + h / 2f, 8f, ColorUtil.withAlpha(0xFFFFFFFF, Math.round(255f * k)));
			Render2D.textMiddle(ctx, font, words, x + 19f, y + h / 2f, size, ColorUtil.withAlpha(0xFFFFFFFF, Math.round(240f * k)));
		}
	}

	/** Discord's place while there is no picture: why, on Discord's dark, with the button that helps when one does. */
	private void placeholder(DrawContext ctx, int mouseX, int mouseY) {
		Render2D.round(ctx, viewX, viewY, viewW, viewH, INNER, 0xFF1E1F22);
		String headline;
		String line;
		Runnable does = null;
		String button = "";
		if (!WindowLookup.supported() && !previewing) {
			headline = DiscordWords.t("Okno Discorda działa na Windowsie", "Discord's window works on Windows");
			line = DiscordLink.connected()
				? DiscordWords.t("Powiadomienia i przyciski głosu u góry działają też tutaj.", "Notifications and the voice buttons above work here too.")
				: DiscordWords.t("Powiadomienia z Discorda działają też tutaj, gdy go połączysz w ustawieniach.",
					"Discord's notifications work here too once you link it in the settings.");
		} else if (!FEED.found()) {
			headline = DiscordWords.t("Nie widzę okna Discorda", "Discord's window is not open");
			line = DiscordWords.t("Otwórz aplikację Discord na tym komputerze (nie tylko ikonę w zasobniku).",
				"Open the Discord app on this PC (not just its tray icon).");
			button = DiscordWords.t("Otwórz Discorda", "Open Discord");
			does = DiscordScreen::launch;
		} else if (FEED.minimized()) {
			headline = DiscordWords.t("Discord jest zminimalizowany", "Discord is minimized");
			line = DiscordWords.t("Pokażę jego okno za grą: gra zostaje na wierzchu, a obraz wróci tutaj.",
				"Its window comes back behind the game: the game stays in front, and its picture shows here.");
			button = DiscordWords.t("Pokaż okno", "Show the window");
			does = FEED::restore;
		} else {
			headline = DiscordWords.t("Łączę obraz Discorda…", "Getting Discord's picture…");
			line = "";
		}
		float cx = viewX + viewW / 2f;
		float cy = viewY + viewH / 2f - (does != null ? 14f : 6f);
		Render2D.circle(ctx, cx, cy - 18f, 17f, DiscordWords.BLURPLE);
		Render2D.icon(ctx, Icons.GAMEPAD_2, cx, cy - 18f, 18f, 0xFFFFFFFF);
		SdfFont bold = Fonts.semibold();
		SdfFont font = Fonts.medium();
		Render2D.textCentered(ctx, bold, bold.trim(headline, 9f, viewW - 24f), cx, Render2D.middle(bold, cy + 9f, 9f), 9f, Theme.text());
		float y = cy + 21f;
		for (String part : DiscordWords.wrap(font, line, 6.5f, Math.min(viewW - 40f, 300f))) {
			Render2D.textCentered(ctx, font, part, cx, Render2D.middle(font, y, 6.5f), 6.5f, Theme.textDim());
			y += 9f;
		}
		action = does;
		if (does == null) return;
		actionW = bold.width(button, 7f) + 26f;
		actionH = 18f;
		actionX = cx - actionW / 2f;
		actionY = y + 5f;
		boolean over = Ui.inside(mouseX, mouseY, actionX, actionY, actionW, actionH);
		float h = actionLit.target(over ? 1f : 0f).get();
		Render2D.round(ctx, actionX, actionY, actionW, actionH, actionH / 2f, ColorUtil.lerp(DiscordWords.BLURPLE, 0xFF7983F5, h));
		Render2D.textCentered(ctx, bold, button, cx, Render2D.middle(bold, actionY + actionH / 2f, 7f), 7f, 0xFFFFFFFF);
	}

	/** Discord opened from its link (it comes up behind the game, which keeps the front for a moment). */
	private static void launch() {
		WindowLookup.holdFrontNow();
		try {
			Util.getOperatingSystem().open("discord://-/channels/@me");
		} catch (RuntimeException e) {
			V1zir.LOGGER.warn("Discord could not be opened ({})", e.getClass().getSimpleName());
		}
	}

	// ------------------------------------------------------------------ input

	/** Discord's pixel at a point of the screen, the nearest on the picture's edge for a point off it. */
	@Nullable
	private int[] pixel(double mx, double my) {
		int pw = FEED.width(), ph = FEED.height();
		if (pw <= 0 || ph <= 0 || viewW <= 0f || viewH <= 0f) return null;
		double u = Math.clamp((mx - viewX) / viewW, 0.0, 1.0);
		double v = Math.clamp((my - viewY) / viewH, 0.0, 1.0);
		return new int[]{Math.min(pw - 1, (int) (u * pw)), Math.min(ph - 1, (int) (v * ph))};
	}

	private int buttons() {
		return (leftHeld ? WindowFeed.MK_LBUTTON : 0) | (rightHeld ? WindowFeed.MK_RBUTTON : 0);
	}

	private boolean live() {
		return FEED.view() != null && (previewing || FEED.found() && !FEED.minimized());
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (closing) return true;
		double mx = click.x();
		double my = click.y();
		int button = click.button();
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			for (int knob = 0; knob < knobX.length; knob++) {
				if (knobShown[knob] && Ui.inside(mx, my, knobX[knob], knobY, KNOB, KNOB)) {
					press(knob);
					return true;
				}
			}
			if (action != null && actionW > 0f && Ui.inside(mx, my, actionX, actionY, actionW, actionH)) {
				action.run();
				return true;
			}
		}
		if (live() && Ui.inside(mx, my, viewX, viewY, viewW, viewH) && button <= GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			int[] at = pixel(mx, my);
			if (at == null) return true;
			// Clicked into Discord: it takes the keys from now on (it still stays behind the game).
			FEED.focus(true);
			boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
			movedX = at[0];
			movedY = at[1];
			FEED.post(WindowFeed.WM_MOUSEMOVE, buttons(), at[0], at[1]);
			if (left) leftHeld = true;
			else rightHeld = true;
			FEED.post(left ? WindowFeed.WM_LBUTTONDOWN : WindowFeed.WM_RBUTTONDOWN, buttons(), at[0], at[1]);
			return true;
		}
		// A click beside the window closes it.
		if (!Ui.inside(mx, my, winX, winY, winW, winH)) close();
		return true;
	}

	private void press(int knob) {
		switch (knob) {
			case MUTE -> {
				if (DiscordLink.connected()) DiscordLink.setMuted(!DiscordLink.muted());
			}
			case DEAFEN -> {
				if (DiscordLink.connected()) DiscordLink.setDeafened(!DiscordLink.deafened());
			}
			case LEAVE -> DiscordLink.leaveVoice();
			case SETTINGS -> client.setScreen(new DiscordSetupScreen(this));
			default -> close();
		}
	}

	@Override
	public boolean mouseReleased(Click click) {
		int button = click.button();
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? leftHeld : button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && rightHeld) {
			release(button == GLFW.GLFW_MOUSE_BUTTON_LEFT, click.x(), click.y());
		}
		return true;
	}

	/** A button held in Discord let go where the mouse is now (on the picture's edge if it left it). */
	private void release(boolean left, double mx, double my) {
		int[] at = pixel(mx, my);
		if (at != null) {
			movedX = at[0];
			movedY = at[1];
		}
		if (left) leftHeld = false;
		else rightHeld = false;
		if (movedX >= 0 && movedY >= 0) {
			FEED.post(WindowFeed.WM_MOUSEMOVE, buttons(), movedX, movedY);
			FEED.post(left ? WindowFeed.WM_LBUTTONUP : WindowFeed.WM_RBUTTONUP, buttons(), movedX, movedY);
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
		if (live() && Ui.inside(mx, my, viewX, viewY, viewW, viewH)) {
			int[] at = pixel(mx, my);
			if (at != null) FEED.wheel(vertical, at[0], at[1]);
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
			// First the keys go back to the game, then the window closes.
			if (FEED.focused()) FEED.focus(false);
			else close();
			return true;
		}
		if (FEED.focused() && FEED.keyEvent(input.key(), input.scancode(), input.modifiers(), GLFW.GLFW_PRESS)) return true;
		return super.keyPressed(input);
	}

	@Override
	public boolean keyReleased(KeyInput input) {
		if (FEED.focused()) FEED.keyEvent(input.key(), input.scancode(), input.modifiers(), GLFW.GLFW_RELEASE);
		return true;
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (FEED.focused() && input.isValidChar()) FEED.type(input.asString());
		return true;
	}

	/** Shrinks away (the screen under it comes back when it is gone). */
	@Override
	public void close() {
		if (closing) return;
		closing = true;
		FEED.focus(false);
	}

	@Override
	public void removed() {
		if (leftHeld) release(true, -1, -1);
		if (rightHeld) release(false, -1, -1);
		FEED.focus(false);
		// Captured only while it shows: when it shows again, Discord's window is found again.
		FEED.close();
		started = false;
	}
}
