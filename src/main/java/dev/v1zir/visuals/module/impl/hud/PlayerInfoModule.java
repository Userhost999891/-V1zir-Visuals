package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.render.font.Icons;

import java.util.Locale;

/** Your frame rate and speed in one pill (bkclient's inline style, see BkInlineModule). */
public final class PlayerInfoModule extends BkInlineModule {
	private final Value fps = value("FPS", 0, "FPS");
	private final Value speed = value("Speed", Icons.GAUGE, "BPS");
	/** Speed counts falling and rising too, not only across the ground. */
	public final BoolSetting vertical = add(new BoolSetting("Vertical speed", true));
	private long updated;
	private float shownFps = -1f;

	public PlayerInfoModule() {
		super("Player Info", "Frame rate and speed in one pill", 0.008f, 0.07f, Icons.ACTIVITY);
	}

	@Override
	protected void refresh() {
		long now = System.nanoTime();
		if (now - updated < 100_000_000L && shownFps >= 0f) return;
		updated = now;
		int current = mc.getCurrentFps();
		shownFps = shownFps < 0f ? current : shownFps + (current - shownFps) * 0.5f;
		fps.set(String.valueOf(Math.round(shownFps)));
		if (mc.player == null) {
			speed.set("0.00");
			return;
		}
		double dx = mc.player.getX() - mc.player.lastX;
		double dz = mc.player.getZ() - mc.player.lastZ;
		double dy = vertical.on() ? mc.player.getY() - mc.player.lastY : 0.0;
		double motion = Math.sqrt(dx * dx + dy * dy + dz * dz);
		speed.set(String.format(Locale.ROOT, "%.2f", motion * 20.0));
	}
}
