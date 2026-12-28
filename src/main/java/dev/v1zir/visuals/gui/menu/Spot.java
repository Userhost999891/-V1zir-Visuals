package dev.v1zir.visuals.gui.menu;

/**
 * Something on the home screen that can be clicked (a tile of the dock, a symbol of the bar at the top): what it is, what
 * it does and where it was drawn last, which is where the pane of the place behind it opens out of ({@link MenuPane}).
 */
class Spot {
	final int icon;
	final String name;
	final Runnable action;
	float x;
	float y;
	float w;
	float h;
	float radius;

	Spot(int icon, String name, Runnable action) {
		this.icon = icon;
		this.name = name;
		this.action = action;
	}

	void place(float x, float y, float w, float h, float radius) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.radius = radius;
	}
}
