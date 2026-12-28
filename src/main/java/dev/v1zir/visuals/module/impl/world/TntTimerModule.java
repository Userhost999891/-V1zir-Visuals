package dev.v1zir.visuals.module.impl.world;

import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import dev.v1zir.visuals.render.font.Fonts;
import dev.v1zir.visuals.render.font.SdfFont;
import dev.v1zir.visuals.render.ui.Render2D;
import dev.v1zir.visuals.render.world.WorldEffectRenderer;
import dev.v1zir.visuals.util.Anim;
import dev.v1zir.visuals.util.ColorUtil;
import dev.v1zir.visuals.util.Theme;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The time left on every lit TNT (and TNT minecart) nearby, in a small panel over it: the TNT, the seconds left and a
 * bar that empties with the fuse, going from white through amber to red, with a red glow that beats in the last
 * second. Bigger up close (1.6 times within two blocks), smaller further away, never under about half size. Drawn with
 * the screen overlays under the HUD (HudRenderer).
 * <p>
 * Adapted from bkclient's TNT Timer (Copyright (c) 2026 bkclient, used under its licence, see THIRD_PARTY_NOTICES.md):
 * the label projected over the TNT, its size by distance and the TNT beside the time; rewritten for this mod, with the
 * theme's panel, the fuse bar, the colours and the glow added.
 */
public final class TntTimerModule extends Module {
	/** Labels drawn at most (the nearest), for a TNT cannon's worth of TNT in the air. */
	private static final int MAX_SHOWN = 40;
	private static final ItemStack TNT = new ItemStack(Items.TNT);
	/** A plain TNT's fuse, in ticks: the colours run from white at this much left to red at none. */
	private static final float FUSE = 80f;
	private static final int AMBER = 0xFFFFB648;
	private static final int RED = 0xFFFF4D5E;
	private static final float TEXT = 8f;
	private static final float HEIGHT = 15f;
	/** The label's size: biggest within NEAR blocks, smallest from FAR on. */
	private static final float NEAR = 2f;
	private static final float FAR = 18f;
	private static final float BIGGEST = 1.6f;
	private static final float SMALLEST = 0.55f;

	public final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.5, 2.0, 0.05).suffix("x"));
	public final NumberSetting range = add(new NumberSetting("Range", 48, 8, 128, 4).suffix(" m"));
	public final BoolSetting fuseBar = add(new BoolSetting("Fuse bar", true));
	public final BoolSetting icon = add(new BoolSetting("Icon", true));
	public final BoolSetting minecarts = add(new BoolSetting("Minecarts", true));

	/** Lit TNT in range, nearest last (drawn over the ones behind); found once a tick. */
	private final List<Entity> lit = new ArrayList<>();
	/** The longest fuse seen on each TNT, by entity id: its bar is full at that. */
	private final Int2IntOpenHashMap fuses = new Int2IntOpenHashMap();
	private final Int2IntOpenHashMap seen = new Int2IntOpenHashMap();
	private final Matrix4f viewProjection = new Matrix4f();
	private final Vector4f point = new Vector4f();
	/** Labels by tenths of a second, made once. */
	private final String[] texts = new String[600];
	private ClientWorld world;

	public TntTimerModule() {
		super("TNT Timer", "Time left on lit TNT", Category.VISUALS);
		setSubCategory("World");
	}

	@Override
	protected void onDisable() {
		lit.clear();
		fuses.clear();
	}

	@Override
	public void onTick() {
		lit.clear();
		if (mc.world == null || mc.player == null) return;
		if (mc.world != world) {
			world = mc.world;
			fuses.clear();
		}
		double max = range.f() * (double) range.f();
		seen.clear();
		for (Entity e : mc.world.getEntities()) {
			int fuse = fuse(e);
			if (fuse <= 0 || e.squaredDistanceTo(mc.player) > max) continue;
			int longest = Math.max(fuse, fuses.getOrDefault(e.getId(), 0));
			seen.put(e.getId(), longest);
			lit.add(e);
		}
		// Only the TNT still lit keeps its fuse.
		fuses.clear();
		fuses.putAll(seen);
		lit.sort((a, b) -> Double.compare(b.squaredDistanceTo(mc.player), a.squaredDistanceTo(mc.player)));
		if (lit.size() > MAX_SHOWN) lit.subList(0, lit.size() - MAX_SHOWN).clear();
	}

	/** Ticks left on a lit TNT or TNT minecart, else -1. */
	private int fuse(Entity e) {
		if (e instanceof TntEntity tnt) return tnt.getFuse();
		if (e instanceof TntMinecartEntity cart && minecarts.on() && cart.isPrimed()) return cart.getFuseTicks();
		return -1;
	}

	public void render2D(DrawContext ctx, float tickDelta) {
		if (lit.isEmpty()) return;
		viewProjection.set(WorldEffectRenderer.projection()).mul(WorldEffectRenderer.view());
		float sw = ctx.getScaledWindowWidth();
		float sh = ctx.getScaledWindowHeight();
		for (int i = 0; i < lit.size(); i++) {
			Entity e = lit.get(i);
			if (e.isRemoved()) continue;
			int fuse = fuse(e);
			if (fuse <= 0) continue;
			// Over the block, where bkclient puts it too.
			double x = MathHelper.lerp(tickDelta, e.lastRenderX, e.getX()) - WorldEffectRenderer.camX;
			double y = MathHelper.lerp(tickDelta, e.lastRenderY, e.getY()) + e.getHeight() + 0.3 - WorldEffectRenderer.camY;
			double z = MathHelper.lerp(tickDelta, e.lastRenderZ, e.getZ()) - WorldEffectRenderer.camZ;
			point.set((float) x, (float) y, (float) z, 1f);
			viewProjection.transform(point);
			if (point.w < 0.05f) continue;
			float sx = (point.x / point.w * 0.5f + 0.5f) * sw;
			float sy = (0.5f - point.y / point.w * 0.5f) * sh;
			if (sx < -100f || sy < -60f || sx > sw + 100f || sy > sh + 60f) continue;
			float distance = (float) Math.sqrt(x * x + y * y + z * z);
			float size = size(distance) * scale.f();
			// The fuse counts down in whole ticks; between them the time runs on smoothly.
			float ticks = Math.max(0f, fuse - tickDelta);
			float full = Math.max(fuse, fuses.getOrDefault(e.getId(), fuse));
			// Behind the click GUI in the world it is behind it.
			float shown = 1f - WorldGui.hides(sx - 22f * size, sy - HEIGHT * size, 44f * size, HEIGHT * size, distance);
			if (shown < 0.01f) continue;
			float alpha = Render2D.alpha();
			Render2D.setAlpha(alpha * shown);
			label(ctx, sx, sy, size, ticks, ticks / full);
			Render2D.setAlpha(alpha);
		}
	}

	/**
	 * The label's size at a distance: 1.6 times within two blocks, where the TNT fills much of the view, falling off
	 * quickly to 0.55 times at 18 blocks and beyond (1.3 at six blocks, 0.8 at ten).
	 */
	private static float size(float distance) {
		float t = MathHelper.clamp((distance - NEAR) / (FAR - NEAR), 0f, 1f);
		float closeness = 1f - t * t * (3f - 2f * t);
		return SMALLEST + (BIGGEST - SMALLEST) * closeness * closeness;
	}

	private void label(DrawContext ctx, float cx, float cy, float size, float ticks, float fraction) {
		SdfFont font = Fonts.semibold();
		String text = text(ticks / 20f);
		float tw = font.width(text, TEXT);
		float iconW = icon.on() ? 12f : 0f;
		float w = 6f + iconW + tw + 6f;
		float h = HEIGHT;
		float r = 5f;
		// White with a full fuse's time left, amber at half of it, red at the end.
		float left = Anim.clamp01(ticks / FUSE);
		int tone = left > 0.5f ? ColorUtil.lerp(AMBER, Theme.text(), (left - 0.5f) * 2f) : ColorUtil.lerp(RED, AMBER, left * 2f);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, cy);
		m.scale(size, size);
		float x = -w / 2f;
		float y = -h;
		if (ticks < 20f) {
			// The last second: a red glow that beats faster as it runs out.
			float beat = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / (60.0 + ticks * 2.0));
			Render2D.shadow(ctx, x, y, w, h, r, 9f, ColorUtil.withAlpha(RED, Math.round(70f + 110f * beat)));
		} else {
			Render2D.shadow(ctx, x, y + 1f, w, h, r, 7f, 0x55000000);
		}
		Render2D.panel(ctx, x, y, w, h, r);
		float textY = fuseBar.on() ? y + h / 2f - 1f : y + h / 2f;
		if (icon.on() && Render2D.opacity() >= 0.5f) {
			m.pushMatrix();
			m.translate(x + 5f + 5f, textY);
			m.scale(0.62f, 0.62f);
			ctx.drawItem(TNT, -8, -8);
			m.popMatrix();
		}
		Render2D.textMiddle(ctx, font, text, x + 6f + iconW, textY, TEXT, tone);
		if (fuseBar.on()) {
			float bx = x + 6f;
			float bw = w - 12f;
			float by = y + h - 3.5f;
			Render2D.round(ctx, bx, by, bw, 1.5f, 0.75f, ColorUtil.withAlpha(0xFFFFFF, 40));
			Render2D.round(ctx, bx, by, bw * Anim.clamp01(fraction), 1.5f, 0.75f, tone);
		}
		m.popMatrix();
	}

	/** "3.4s": the seconds left, to a tenth, rounded up (it reads 0.1s until the very end). */
	private String text(float seconds) {
		int tenths = Math.max(0, (int) Math.ceil(seconds * 10f - 1e-3f));
		if (tenths >= texts.length) return String.format(Locale.ROOT, "%.1fs", tenths / 10f);
		String text = texts[tenths];
		if (text == null) {
			text = String.format(Locale.ROOT, "%.1fs", tenths / 10f);
			texts[tenths] = text;
		}
		return text;
	}
}
