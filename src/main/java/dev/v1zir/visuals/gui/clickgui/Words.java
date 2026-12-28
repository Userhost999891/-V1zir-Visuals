package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.render.font.SdfFont;

import java.util.ArrayList;
import java.util.List;

/** Text in lines. */
final class Words {
	private Words() {
	}

	/** The text in lines no wider than width, broken between words. */
	static List<String> wrap(SdfFont font, String text, float size, float width) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			if (!line.isEmpty() && font.width(line + " " + word, size) > width) {
				lines.add(line.toString());
				line.setLength(0);
			}
			if (!line.isEmpty()) line.append(' ');
			line.append(word);
		}
		if (!line.isEmpty()) lines.add(line.toString());
		return lines;
	}
}
