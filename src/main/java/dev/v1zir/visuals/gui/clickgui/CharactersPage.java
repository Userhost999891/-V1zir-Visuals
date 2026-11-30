package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.model.BedrockAnimation;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.util.Anim;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Consumer;

/**
 * The Characters tab: the chosen character large (idle, walking or attacking, as its chips say), and a card for every
 * character, each standing there playing its idle animation, turning while hovered. Clicking a card turns you into
 * that character (when the module is on).
 */
final class CharactersPage extends LibraryPage {
	private static final String[] MODES = {"Idle", "Walk", "Attack"};
	private final Anim[] chipHover = {new Anim(0f, 22f), new Anim(0f, 22f), new Anim(0f, 22f)};
	private final float[] hits = new float[MODES.length * 2];
	private int mode;
	private float chipY;

	CharactersPage(Consumer<Module> openSettings) {
		super(openSettings);
	}

	private static CharactersModule characters() {
		return ModuleManager.get(CharactersModule.class);
	}

	@Override
	Module module() {
		return characters();
	}

	@Override
	String subtitle() {
		return Characters.ALL.size() + " characters to turn into";
	}

	@Override
	int count() {
		return Characters.ALL.size();
	}

	@Override
	String title(int index) {
		return Characters.ALL.get(index).name();
	}

	@Override
	int chosen() {
		CharactersModule module = characters();
		return module == null ? -1 : Characters.ALL.indexOf(module.entry());
	}

	@Override
	void choose(int index) {
		CharactersModule module = characters();
		if (module != null) module.character.set(Characters.ALL.get(index).name());
	}

	@Override
	int icon() {
		return Icons.PERSON_STANDING;
	}

	@Override
	boolean drawCard(DrawContext ctx, int index, float x, float y, float w, float h, float hover) {
		ModelAsset asset = Characters.ALL.get(index).asset();
		return asset != null && Previews.player(ctx, x, y, w, h, cardTurn(hover), 4f, 0.86f, asset, null, clock * 20f, 0f, 0f);
	}

	@Override
	boolean drawStage(DrawContext ctx, int index, float x, float y, float w, float h, float yaw, float pitch) {
		ModelAsset asset = Characters.ALL.get(index).asset();
		if (asset == null) return false;
		float swing = 0f;
		if (mode == 2) {
			// The attack again and again, a moment apart.
			BedrockAnimation.Clip attack = asset.clip("attack");
			float cycle = (attack != null ? attack.duration() : 1f) + 0.4f;
			swing = Math.min(0.999f, (clock % cycle) / Math.max(0.1f, cycle - 0.4f));
			if ((clock % cycle) > cycle - 0.4f) swing = 0f;
		}
		return Previews.player(ctx, x, y, w, h, yaw, pitch, 0.8f, asset, null, clock * 20f, mode == 1 ? 1f : 0f, swing);
	}

	@Override
	float controlsHeight() {
		return BUTTON_H;
	}

	@Override
	float renderControls(DrawContext ctx, float x, float y, float w, double mx, double my) {
		chipY = y;
		chips(ctx, MODES, mode, x, y, w, mx, my, hits, chipHover);
		return BUTTON_H;
	}

	@Override
	boolean clickControls(double mx, double my, int button) {
		int chip = chipAt(hits, MODES.length, chipY, mx, my);
		if (chip < 0) return false;
		mode = chip;
		return true;
	}
}
