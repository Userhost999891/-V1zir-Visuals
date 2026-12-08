package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

/**
 * The Pills nametags: three small dark pills side by side over each player, how far they are, their name and their
 * health, each with its own rounded plate and a little air between them. The name takes the colour of the player's
 * team (red when the server gives none), the health turns from white through amber to red as it runs low and is gold
 * while absorption hearts are on. Placed, faded and sized by distance as BkNametags does with its plates.
 */
final class PillNametags {
	/** Sizes in BkNametags' units (it scales them): the text, the pills' height, the room either side of the text, the air between pills and their corners. */
	static final float TEXT = 10f;
	static final float HEIGHT = 15f;
	private static final float PAD = 8.5f;
	private static final float GAP = 4.5f;
	private static final float RADIUS = 5.5f;
	/** The plates: a dark grey, 60% there at full plate opacity. */
	private static final int FILL = 0x141414;
	private static final float FILL_ALPHA = 0.6f;
	private static final int DISTANCE = 0xFFB4B4B4;
	private static final int RED = 0xFFE5534B;
	private static final int WHITE = 0xFFFAFAFA;
	private static final int AMBER = 0xFFFFC94D;
	private static final int LOW = 0xFFFF5A5A;
	private static final int GOLD = 0xFFFFD45A;
	private static final int HEART = 0xFFFF5A64;
	/** Distances and health in tenths ("7.8m", "20.0") made once each, not every frame. */
	private static final String[] METERS = new String[5121];
	private static final String[] TENTHS = new String[4097];

	private final NametagsModule settings;
	private final Render2D.TextStyle plain = new Render2D.TextStyle();
	private final Render2D.TextStyle shadowed = new Render2D.TextStyle().shadow(0xA0000000);

	PillNametags(NametagsModule settings) {
		this.settings = settings;
	}

	/** One player's pills, centred on (sx, sy). */
	void draw(DrawContext ctx, AbstractClientPlayerEntity player, float distance, float sx, float sy, float scale) {
		SdfFont font = Fonts.medium();
		SdfFont bold = Fonts.semibold();
		boolean hearts = settings.hearts.is("Hearts");
		String meters = settings.distance.on() ? meters(distance) : null;
		String name = player.getName().getString();
		float absorption = player.getAbsorptionAmount();
		float hp = player.getHealth() + absorption;
		String health = tenths(hearts ? hp / 2f : hp);

		float metersW = meters == null ? 0f : font.width(meters, TEXT) + PAD * 2f;
		float nameW = bold.width(name, TEXT) + PAD * 2f;
		float heartW = hearts ? TEXT * 0.9f : 0f;
		float healthW = font.width(health, TEXT) + heartW + PAD * 2f;
		float width = metersW + (meters == null ? 0f : GAP) + nameW + GAP + healthW;

		boolean plates = settings.pillBackground.on();
		int fill = ColorUtil.withAlpha(FILL, Math.round(255f * FILL_ALPHA * settings.pillOpacity.f() / 100f));
		// Over no plate the words need their shadow to stand out from the world.
		Render2D.TextStyle style = plates ? plain : shadowed;

		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(sx, sy);
		m.scale(scale, scale);
		float x = -width / 2f;
		float top = -HEIGHT / 2f;
		if (meters != null) {
			if (plates) Render2D.round(ctx, x, top, metersW, HEIGHT, RADIUS, fill);
			style.color = DISTANCE;
			Render2D.textMiddle(ctx, font, meters, x + PAD, 0f, TEXT, style);
			x += metersW + GAP;
		}
		if (plates) Render2D.round(ctx, x, top, nameW, HEIGHT, RADIUS, fill);
		style.color = nameColor(player);
		Render2D.textMiddle(ctx, bold, name, x + PAD, 0f, TEXT, style);
		x += nameW + GAP;
		if (plates) Render2D.round(ctx, x, top, healthW, HEIGHT, RADIUS, fill);
		style.color = absorption > 0f ? GOLD : healthColor(player.getHealth() / Math.max(1f, player.getMaxHealth()));
		float textEnd = x + PAD + Render2D.textMiddle(ctx, font, health, x + PAD, 0f, TEXT, style);
		if (hearts) Render2D.icon(ctx, Icons.HEART, textEnd + heartW * 0.6f, 0f, TEXT * 0.72f, HEART);
		m.popMatrix();
	}

	/** The name's colour: the team's (red without one) or the one chosen. */
	private int nameColor(AbstractClientPlayerEntity player) {
		switch (settings.nameColor.get()) {
			case "White":
				return WHITE;
			case "Theme":
				return Theme.accent();
			case "Red":
				return RED;
			default:
				Team team = player.getScoreboardTeam();
				Formatting color = team == null ? null : team.getColor();
				Integer rgb = color == null ? null : color.getColorValue();
				return rgb == null ? RED : 0xFF000000 | rgb;
		}
	}

	/** White while there is plenty, amber at half, red near none; plain white with Colored HP off. */
	private int healthColor(float fraction) {
		if (!settings.coloredHp.on()) return WHITE;
		float f = MathHelper.clamp(fraction, 0f, 1f);
		if (f >= 0.75f) return WHITE;
		return f >= 0.4f ? ColorUtil.lerp(AMBER, WHITE, (f - 0.4f) / 0.35f) : ColorUtil.lerp(LOW, AMBER, f / 0.4f);
	}

	private static String meters(float distance) {
		int tenths = Math.max(0, Math.round(distance * 10f));
		if (tenths >= METERS.length) return tenths / 10 + "m";
		String made = METERS[tenths];
		if (made == null) METERS[tenths] = made = tenths / 10 + "." + tenths % 10 + "m";
		return made;
	}

	private static String tenths(float value) {
		int tenths = Math.max(0, Math.round(value * 10f));
		if (tenths >= TENTHS.length) return tenths / 10 + "." + tenths % 10;
		String made = TENTHS[tenths];
		if (made == null) TENTHS[tenths] = made = tenths / 10 + "." + tenths % 10;
		return made;
	}
}
