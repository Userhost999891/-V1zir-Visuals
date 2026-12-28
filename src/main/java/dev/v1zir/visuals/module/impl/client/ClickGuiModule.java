package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import org.lwjgl.glfw.GLFW;

/** Holds the click GUI keybind (Right Shift by default) and its options, including the close animation. */
public final class ClickGuiModule extends Module {
	/** The way it opens, reversed. */
	public static final String CLOSE_FADE = "Smooth";
	public static final String CLOSE_SHATTER = "Shatter";
	public static final String IN_WORLD = "In the world";
	public static final String ON_SCREEN = "On the screen";

	/** Hung in the world before you (gui/clickgui/WorldGui), where you go on playing around it, or a screen of its own. */
	public final ModeSetting window = add(new ModeSetting("Window", IN_WORLD, IN_WORLD, ON_SCREEN));
	public final BoolSetting animations = add(new BoolSetting("Animations", true));
	/** Saved values that no longer exist (the former "Fade out", "Frost" and "3D window") fall back to the smooth one. */
	public final ModeSetting closeAnimation = add(new ModeSetting("Close animation", CLOSE_FADE, CLOSE_FADE, CLOSE_SHATTER)
		.visibleIf(() -> animations.on() && window.is(ON_SCREEN)));
	public final NumberSetting animationSpeed = add(new NumberSetting("Animation speed", 1.0, 0.5, 2.0, 0.05).suffix("x").visibleIf(animations::on));
	public final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.7, 1.4, 0.05).suffix("x"));
	public final BoolSetting dimBackground = add(new BoolSetting("Dim background", true).visibleIf(() -> window.is(ON_SCREEN)));

	public ClickGuiModule() {
		super("Click GUI", "Opens this menu", Category.SETTINGS);
		setKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
		setEnabled(true, false);
	}

	@Override
	public boolean canToggle() {
		return false;
	}

	@Override
	public boolean showInList() {
		return false;
	}

	/** Animation speed multiplier, 1 when animations are off (callers skip them then anyway). */
	public float speed() {
		return animations.on() ? animationSpeed.f() : 1f;
	}
}
