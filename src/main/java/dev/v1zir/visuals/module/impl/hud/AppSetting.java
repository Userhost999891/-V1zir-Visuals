package dev.v1zir.visuals.module.impl.hud;

import dev.v1zir.visuals.gui.clickgui.ClickGuiScreen;
import dev.v1zir.visuals.gui.clickgui.WorldGui;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.render.window.WindowFeed;
import dev.v1zir.visuals.render.window.WindowLookup;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

/**
 * The app a window module shows (Window Screen, Window HUD), by its file name. The choices are the apps with a window
 * open now, as Alt+Tab lists them (apps only running in the background are not), listed again in the background when
 * the click GUI opens and every three seconds while it shows. The one chosen stays a choice while it is closed, and one read
 * from the settings is kept as it is.
 */
public final class AppSetting extends ModeSetting {
	/** Whether the click GUI showed last tick, and the list of apps the choices were last made from. */
	private boolean showing;
	private List<String> applied;

	public AppSetting() {
		super("App", "Spotify.exe", "Spotify.exe");
	}

	@Override
	public void set(String value) {
		if (value != null && !value.isBlank() && !modes().contains(value)) {
			List<String> more = new ArrayList<>(modes());
			more.add(value);
			setModes(more);
		}
		super.set(value);
	}

	/**
	 * Each client tick: the open apps become the choices while the click GUI shows. They are looked for in the
	 * background (WindowLookup.appsLater), as the GUI opens and every three seconds after, and come in a tick or two
	 * later; both window modules share each look.
	 */
	public void tick(MinecraftClient client) {
		if (!(client.currentScreen instanceof ClickGuiScreen) && !WorldGui.isOpen() || !WindowLookup.supported()) {
			showing = false;
			return;
		}
		List<String> apps = WindowLookup.appsLater(showing ? 3000L : 0L);
		showing = true;
		if (apps == applied) return;
		applied = apps;
		List<String> choices = WindowFeed.choices(get(), apps);
		if (!choices.equals(modes())) setModes(choices);
	}
}
