"""Adds icons to the bundled Lucide subset (src/main/resources/assets/v1zir/fonts/lucide.ttf).

The subset keeps only the icons the interface uses, plus a few parts of icons cut out for their animations (0xF101 and
0xF200 onwards), so new icons are copied into it one by one from the full font of the npm package lucide-static (ISC).

	python3 tools/icons/add_icons.py <lucide-static>/font trophy log-out ...

prints the lines for Icons.java. Needs fonttools.
"""
import copy
import json
import sys
from pathlib import Path

from fontTools.ttLib import TTFont

BUNDLED = Path(__file__).resolve().parents[2] / "src/main/resources/assets/v1zir/fonts/lucide.ttf"


def main():
	source = Path(sys.argv[1])
	codepoints = json.loads((source / "codepoints.json").read_text())
	full = TTFont(source / "lucide.ttf")
	font = TTFont(BUNDLED)
	assert full["head"].unitsPerEm == font["head"].unitsPerEm
	names = full.getBestCmap()
	order = font.getGlyphOrder()
	for name in sys.argv[2:]:
		code = codepoints[name]
		print(f"\tpublic static final int {name.upper().replace('-', '_')} = {hex(code)};")
		if code in font.getBestCmap():
			continue
		glyph = full["glyf"][names[code]]
		glyph.expand(full["glyf"])
		assert not glyph.isComposite()
		glyph = copy.deepcopy(glyph)
		glyph.removeHinting()
		new = "uni%04X" % code
		order = order + [new]
		font.setGlyphOrder(order)
		font["glyf"].glyphs[new] = glyph
		font["glyf"].glyphOrder = order
		font["hmtx"].metrics[new] = full["hmtx"].metrics[names[code]]
		for table in font["cmap"].tables:
			if table.isUnicode():
				table.cmap[code] = new
	font["maxp"].numGlyphs = len(order)
	font.save(BUNDLED)


main()
