package dev.v1zir.visuals.module.impl.client;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.BoolSetting;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.module.setting.NumberSetting;
import org.lwjgl.glfw.GLFW;

/** Holds the click GUI keybind (Right Shift by default) and its options, including the open and close animations (the 3D window). */
public final class ClickGuiModule extends Module {
	public static final String OPEN_NORMAL = "Normal";
	/** The window as a pane of glass floating in the world: it flies in, hovers, and flies off again (CLOSE_WINDOW). */
	public static final String OPEN_WINDOW = "3D window";
	public static final String CLOSE_FADE = "Fade out";
	public static final String CLOSE_SHATTER = "Shatter";
	public static final String CLOSE_WINDOW = "3D window";

	public final BoolSetting animations = add(new BoolSetting("Animations", true));
	/** Saved values that no longer exist (the former "3D" open, "Frost" and "3D Frost" closes) fall back to the 3D window. */
	public final ModeSetting openAnimation = add(new ModeSetting("Open animation", OPEN_WINDOW, OPEN_NORMAL, OPEN_WINDOW).visibleIf(animations::on));
	public final ModeSetting closeAnimation = add(new ModeSetting("Close animation", CLOSE_WINDOW, CLOSE_FADE, CLOSE_SHATTER, CLOSE_WINDOW)
		.visibleIf(animations::on));
	/** The 3D window hovers in the world (bobbing, leaning to the pointer, keeping its place as you move); off, it stands still. */
	public final BoolSetting floating = add(new BoolSetting("Float", true).visibleIf(() -> animations.on() && openAnimation.is(OPEN_WINDOW)));
	public final NumberSetting animationSpeed = add(new NumberSetting("Animation speed", 1.0, 0.5, 2.0, 0.05).suffix("x").visibleIf(animations::on));
	public final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.7, 1.4, 0.05).suffix("x"));
	public final BoolSetting dimBackground = add(new BoolSetting("Dim background", true));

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
