package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.render.font.Icons;

import java.util.HashMap;
import java.util.Map;

/** The icon each module shows on its card in the click GUI; a module not listed here shows its tab's icon. */
final class ModuleIcons {
	private static final Map<String, Integer> ICONS = new HashMap<>();

	static {
		// Visuals
		put("Aspect Ratio", Icons.RATIO);
		put("Block Highlight", Icons.BOX);
		put("Break Effects", Icons.PICKAXE);
		put("Camera Tweaks", Icons.CAMERA);
		put("China Hat", Icons.CONE);
		put("Chunk Animator", Icons.BOXES);
		put("Cobwebs", Icons.BUG);
		put("Free Look", Icons.ROTATE_3D);
		put("Hand Chams", Icons.HAND_METAL);
		put("Item Physics", Icons.PACKAGE);
		put("Jump Circles", Icons.CIRCLE_DASHED);
		put("No Render", Icons.EYE_OFF);
		put("Swing Animations", Icons.SWORD);
		put("TNT Timer", Icons.BOMB);
		put("Trails", Icons.SPLINE);
		put("View Model", Icons.MOVE_3D);
		put("Window Screen", Icons.APP_WINDOW);
		put("Zoom", Icons.ZOOM_IN);
		// Combat
		put("Blood", Icons.DROPLET);
		put("Chams", Icons.GHOST);
		put("Crosshair", Icons.CROSSHAIR);
		put("Crystal Chams", Icons.GEM);
		put("Damage Numbers", Icons.HASH);
		put("Damage Tint", Icons.HEART_CRACK);
		put("ESP", Icons.SCAN);
		put("Entity Glow", Icons.SCAN_EYE);
		put("Health Indicator", Icons.HEART);
		put("Hit Color", Icons.PAINT_BUCKET);
		put("Hit Marker", Icons.LOCATE_FIXED);
		put("Hit Particles", Icons.ZAP);
		put("Hit Sound", Icons.VOLUME_2);
		put("Kill Effects", Icons.SKULL);
		put("Nametags", Icons.TAG);
		put("Pop Chams", Icons.PARTY_POPPER);
		put("Target ESP", Icons.TARGET);
		put("Totem Animation", Icons.HEART_PULSE);
		put("Trajectories", Icons.BOW_ARROW);
		// Shaders
		put("Ambience", Icons.SUN_MOON);
		put("Block Reflection", Icons.FLIP_HORIZONTAL_2);
		put("Bloom", Icons.SUN_DIM);
		put("Cinematic", Icons.CLAPPERBOARD);
		put("Color Grading", Icons.BLEND);
		put("Full Bright", Icons.LIGHTBULB);
		put("Glint Color", Icons.WAND_SPARKLES);
		put("God Rays", Icons.SUN);
		put("Mist", Icons.CLOUD_FOG);
		put("Motion Blur", Icons.WIND);
		put("Rain Effects", Icons.CLOUD_RAIN);
		put("Shader Sky", Icons.SUNSET);
		put("Shooting Stars", Icons.TELESCOPE);
		put("Sky Lanterns", Icons.FLAME);
		put("VIBE", Icons.FLOWER_2);
		put("Wet World", Icons.DROPLETS);
		put("Winter", Icons.SNOWFLAKE);
		put("World Particles", Icons.SPARKLES);
		// HUD
		put("Armor", Icons.SHIELD);
		put("Array List", Icons.LIST);
		put("Browser", Icons.GLOBE);
		put("Discord Overlay", Icons.DISCORD);
		put("Chat", Icons.MESSAGE_SQUARE);
		put("Scoreboard", Icons.CHART_BAR);
		put("Clock", Icons.CLOCK);
		put("Compass", Icons.COMPASS);
		put("Cooldowns", Icons.HOURGLASS);
		put("Coordinates", Icons.MAP_PIN);
		put("Custom Indicators", Icons.CHART_BAR);
		put("Inventory", Icons.BACKPACK);
		put("Item Counter", Icons.ARCHIVE);
		put("Keybinds", Icons.COMMAND);
		put("Keystrokes", Icons.KEYBOARD);
		put("Notifications", Icons.BELL);
		put("Performance", Icons.ACTIVITY);
		put("Player Info", Icons.CIRCLE_USER);
		put("Potions", Icons.FLASK_CONICAL);
		put("Radar", Icons.RADAR);
		put("Server Info", Icons.SERVER);
		put("Speed", Icons.GAUGE);
		put("Spotify", Icons.DISC_3);
		put("Spotify Lyrics", Icons.MIC_VOCAL);
		put("Staff List", Icons.CROWN);
		put("Target Hud", Icons.ID_CARD);
		put("Voice Chat Music", Icons.MUSIC);
		put("Watermark", Icons.STAMP);
		put("Window HUD", Icons.PICTURE_IN_PICTURE_2);
		put("World Info", Icons.EARTH);
		// Settings
		put("Anti Crash", Icons.SHIELD_CHECK);
		put("Click GUI", Icons.LAYOUT_GRID);
		put("Controller", Icons.GAMEPAD_2);
		put("Custom UI", Icons.LAYOUT_TEMPLATE);
		put("Main Menu", Icons.HOUSE);
		put("Messages", Icons.MESSAGE_CIRCLE);
		put("Shared Looks", Icons.USERS);
		put("Theme", Icons.PALETTE);
	}

	private ModuleIcons() {
	}

	private static void put(String name, int icon) {
		ICONS.put(name, icon);
	}

	static int of(Module module) {
		Integer icon = ICONS.get(module.name());
		return icon != null ? icon : module.category().icon();
	}
}
