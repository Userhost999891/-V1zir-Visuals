package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.hud.bk.BkHud;
import dev.v1zir.visuals.gui.hud.bk.BkMotion;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Heads;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;

/**
 * The players around you on a small radar that turns with you (bkclient's design): a square with a cross, two rings
 * and an arrow ahead, each player as their face with a red rim, a health bar under it and, if chosen, their name with
 * how far they are and an arrow when they are well above or below; you in the middle with a rim of the accent colour.
 * <p>
 * Ported from bkclient's RadarHud (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * the design, the sizes and the projection. Changes: this mod's renderer, faces and settings; no friends list.
 */
public final class RadarModule extends HudModule {
	private static final float HEADER = 18f;
	private static final float HEAD = 9f;
	private static final int MAX_PLAYERS = 24;
	private static final int ENEMY = 0xFFFF5252;

	public final NumberSetting size = add(new NumberSetting("Size", 104, 84, 140, 2));
	public final NumberSetting range = add(new NumberSetting("Range", 64, 16, 128, 8).suffix(" m"));
	public final BoolSetting names = add(new BoolSetting("Names", true));
	public final BoolSetting distance = add(new BoolSetting("Distance", true).visibleIf(names::on));

	private final BkMotion motion = new BkMotion();

	public RadarModule() {
		super("Radar", "Players around you on a radar", 0.85f, 0.3f);
		setSubCategory("Widgets");
	}

	@Override
	public boolean showInList() {
		return false;
	}

	@Override
	public boolean hasContent() {
		motion.update(mc.player != null && mc.world != null);
		return motion.visible();
	}

	@Override
	protected void render(DrawContext ctx, float tickDelta, float x, float y) {
		float w = motion.width(size.f());
		float h = motion.height(size.f() + HEADER);
		width = w;
		height = h;
		motion.update(mc.player != null && mc.world != null);
		if (mc.player == null || mc.world == null || !motion.push(ctx, x, y, w, h, 1f)) return;
		BkHud.panel(ctx, x, y, w, h);
		float bodyX = x + 5f;
		float bodyY = y + HEADER;
		float body = w - 10f;
		float cx = bodyX + body / 2f;
		float cy = bodyY + body / 2f;
		float radius = body / 2f - HEAD / 2f - 2f;
		Render2D.round(ctx, bodyX, bodyY, body, body, 7f, ColorUtil.withAlpha(0x0C0C0C, 72));
		grid(ctx, bodyX, bodyY, body, cx, cy, radius);
		ctx.enableScissor((int) Math.floor(bodyX), (int) Math.floor(bodyY), (int) Math.ceil(bodyX + body), (int) Math.ceil(bodyY + body));
		int tracked = players(ctx, tickDelta, cx, cy, radius);
		ctx.disableScissor();
		SdfFont font = Fonts.medium();
		Render2D.textMiddle(ctx, font, "Radar", x + 8f, y + HEADER / 2f, 7f, BkHud.white(230f / 255f));
		String summary = tracked + "  /  " + range.i() + "m";
		Render2D.textMiddle(ctx, font, summary, x + w - 8f - font.width(summary, 5.5f), y + HEADER / 2f, 5.5f, BkHud.white(145f / 255f));
		motion.pop(ctx);
	}

	private static void grid(DrawContext ctx, float bodyX, float bodyY, float body, float cx, float cy, float radius) {
		int line = BkHud.white(25f / 255f);
		Render2D.rect(ctx, bodyX + 4f, cy - 0.25f, body - 8f, 0.5f, line);
		Render2D.rect(ctx, cx - 0.25f, bodyY + 4f, 0.5f, body - 8f, line);
		Render2D.ring(ctx, cx, cy, radius * 0.5f, 0.5f, line);
		Render2D.ring(ctx, cx, cy, radius, 0.5f, BkHud.white(35f / 255f));
		// The arrow ahead.
		int ahead = ColorUtil.withAlpha(Theme.accent(), 190);
		Render2D.rect(ctx, cx - 0.4f, cy - 15f, 0.8f, 8f, ahead);
		Matrix3x2fStack m = ctx.getMatrices();
		for (int side = -1; side <= 1; side += 2) {
			m.pushMatrix();
			m.translate(cx, cy - 15f);
			m.rotate((float) Math.toRadians(side * 35f));
			Render2D.rect(ctx, -0.4f, 0f, 0.8f, 4.3f, ahead);
			m.popMatrix();
		}
	}

	private int players(DrawContext ctx, float tickDelta, float cx, float cy, float radius) {
		Vec3d own = mc.player.getLerpedPos(tickDelta);
		float yaw = MathHelper.lerp(tickDelta, mc.player.lastYaw, mc.player.getYaw());
		double sin = Math.sin(Math.toRadians(yaw));
		double cos = Math.cos(Math.toRadians(yaw));
		float max = range.f();
		float perBlock = radius / max;
		int tracked = 0;
		SdfFont font = Fonts.medium();
		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			if (player == mc.player || !player.isAlive() || tracked >= MAX_PLAYERS) continue;
			Vec3d pos = player.getLerpedPos(tickDelta);
			double dx = pos.x - own.x;
			double dz = pos.z - own.z;
			double flat = Math.sqrt(dx * dx + dz * dz);
			if (flat > max) continue;
			double side = dx * cos + dz * sin;
			double forward = dz * cos - dx * sin;
			float mx = cx - (float) side * perBlock;
			float my = cy - (float) forward * perBlock;
			float left = mx - HEAD / 2f;
			float top = my - HEAD / 2f;
			int color = ColorUtil.withAlpha(ENEMY, 230);
			Render2D.shadow(ctx, left, top, HEAD, HEAD, 2.5f, 2f, ColorUtil.withAlpha(ENEMY, 80));
			face(ctx, player, left, top);
			Render2D.outline(ctx, left, top, HEAD, HEAD, 2.5f, 0.75f, color);
			float health = MathHelper.clamp(player.getHealth() / Math.max(1f, player.getMaxHealth()), 0f, 1f);
			Render2D.round(ctx, left, top + HEAD + 1f, HEAD, 1.25f, 0.6f, ColorUtil.withAlpha(0x000000, 20));
			Render2D.round(ctx, left, top + HEAD + 1f, HEAD * health, 1.25f, 0.6f, color);
			if (names.on()) {
				String label = player.getName().getString();
				if (distance.on()) label += " " + Math.round(flat) + "m";
				double up = pos.y - own.y;
				if (up > 3.0) label += " ↑";
				else if (up < -3.0) label += " ↓";
				BkHud.centred(ctx, font, label, mx, top + HEAD + 3f + 2.5f, 4.75f, BkHud.white(210f / 255f));
			}
			tracked++;
		}
		face(ctx, mc.player, cx - HEAD / 2f, cy - HEAD / 2f);
		Render2D.outline(ctx, cx - HEAD / 2f, cy - HEAD / 2f, HEAD, HEAD, 2.5f, 0.75f, ColorUtil.withAlpha(Theme.accent(), 245));
		return tracked;
	}

	private static void face(DrawContext ctx, AbstractClientPlayerEntity player, float x, float y) {
		SkinTextures skin = Heads.skinOf(player);
		if (skin != null) Heads.skin(ctx, skin, x, y, HEAD, 2.5f, 0xFFFFFFFF);
		else Render2D.round(ctx, x, y, HEAD, HEAD, 2.5f, 0xFF3A3A3A);
	}
}
