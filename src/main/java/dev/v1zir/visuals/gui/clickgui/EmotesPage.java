package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.EmotesModule;
import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.KeyNames;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Consumer;

/**
 * The Emotes tab: the emote picked large, your player doing it again and again, with Play under it (it plays on your
 * player as the wheel does) and the wheel's key; a card for every emote, your player doing it. The emotes themselves
 * are the wheel's.
 */
final class EmotesPage extends LibraryPage {
	/** The emote shown large, kept while the GUI is closed and opened again. */
	private static int picked;
	private final EmotePose stage = new EmotePose();
	private EmotePose[] cards = new EmotePose[0];
	private final Anim playHover = new Anim(0f, 22f);
	private final Label playWidth = new Label();
	private final Label keyWidth = new Label();
	private float playX;
	private float playY;
	private float playW;

	EmotesPage(Consumer<Module> openSettings) {
		super(openSettings);
	}

	private static EmotesModule emotes() {
		return ModuleManager.get(EmotesModule.class);
	}

	@Override
	Module module() {
		return emotes();
	}

	@Override
	String subtitle() {
		return Emote.ALL.size() + " emotes on the wheel";
	}

	@Override
	int count() {
		return Emote.ALL.size();
	}

	@Override
	String title(int index) {
		return Emote.ALL.get(index).title;
	}

	@Override
	int chosen() {
		return Emote.ALL.isEmpty() ? -1 : Math.min(picked, Emote.ALL.size() - 1);
	}

	@Override
	void choose(int index) {
		picked = index;
	}

	@Override
	int icon() {
		return Icons.SMILE;
	}

	/** The emote t seconds in: looping ones go round, the others play out and start again after a pause. */
	private static float time(Emote emote, float t) {
		return emote.loop ? emote.wrap(t) : Math.min(t % (emote.length + 0.6f), emote.length);
	}

	@Override
	boolean drawCard(DrawContext ctx, int index, float x, float y, float w, float h, float hover) {
		if (cards.length != Emote.ALL.size()) {
			cards = new EmotePose[Emote.ALL.size()];
			for (int i = 0; i < cards.length; i++) cards[i] = new EmotePose();
		}
		Emote emote = Emote.ALL.get(index);
		cards[index].show(emote, time(emote, clock + index * 0.37f));
		return Previews.player(ctx, x, y, w, h, cardTurn(hover) + 20f, 4f, 0.86f, null, cards[index], clock * 20f, 0f, 0f);
	}

	@Override
	boolean drawStage(DrawContext ctx, int index, float x, float y, float w, float h, float yaw, float pitch) {
		Emote emote = Emote.ALL.get(index);
		stage.show(emote, time(emote, clock));
		return Previews.player(ctx, x, y, w, h, yaw + 18f, pitch, 0.8f, null, stage, clock * 20f, 0f, 0f);
	}

	@Override
	float controlsHeight() {
		return BUTTON_H;
	}

	@Override
	float renderControls(DrawContext ctx, float x, float y, float w, double mx, double my) {
		String label = "Play";
		playW = playWidth.width(Fonts.semibold(), label, Ui.SMALL) + 30f;
		playX = x;
		playY = y;
		float hv = playHover.target(Ui.inside(mx, my, playX, playY, playW, BUTTON_H) ? 1f : 0f).get();
		Render2D.matte(ctx, playX, playY, playW, BUTTON_H, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(0xFFFFFF, Math.round(12 + 10 * hv)), Ui.LIT);
		Render2D.rim(ctx, playX, playY, playW, BUTTON_H, Ui.CELL_RADIUS + 2f, ColorUtil.withAlpha(Theme.accent(), Math.round(110 + 80 * hv)), Ui.LIT);
		Render2D.icon(ctx, Icons.PLAY, playX + 11f, playY + BUTTON_H / 2f, 6.5f, Theme.accent());
		Render2D.textMiddle(ctx, Fonts.semibold(), label, playX + 20f, playY + BUTTON_H / 2f, Ui.SMALL, Theme.text());
		EmotesModule module = emotes();
		if (module != null && module.wheelKey.isSet()) {
			Ui.keyChip(ctx, keyWidth, KeyNames.name(module.wheelKey.key()), playX + playW + 6f, playY + BUTTON_H / 2f, Theme.textDim());
		}
		return BUTTON_H;
	}

	@Override
	boolean clickControls(double mx, double my, int button) {
		if (!Ui.inside(mx, my, playX, playY, playW, BUTTON_H)) return false;
		int index = chosen();
		EmotesModule module = emotes();
		if (index < 0 || module == null) return true;
		// Played in the world, as from the wheel: the GUI steps aside.
		if (!module.isEnabled()) module.toggle();
		MinecraftClient.getInstance().setScreen(null);
		EmotePlayer.play(Emote.ALL.get(index));
		return true;
	}
}
