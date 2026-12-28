#!/usr/bin/env python3
"""Makes the texture of Winter's lying snow (assets/v1zir/textures/block/winter_snow.png).

128 x 128 pixels that lie over 4 x 4 blocks and repeat without a seam: near white with a fine, soft grain and a few
crystals that catch the light. Everything larger than the grain (swell, drifts, shade) comes from the mesh
(render/winter/SnowMesher), so the texture itself never shows as a pattern.

	python3 tools/winter/snow_texture.py
"""
import math
import os
import random
import struct
import zlib

SIZE = 128
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/assets/v1zir/textures/block/winter_snow.png")


def noise(cells, seed):
	"""Smooth noise with a period of the whole texture, -1 to 1."""
	rng = random.Random(seed)
	grid = [[rng.uniform(-1, 1) for _ in range(cells)] for _ in range(cells)]
	step = SIZE / cells

	def at(x, y):
		fx, fy = x / step, y / step
		ix, iy = int(fx), int(fy)
		tx, ty = fx - ix, fy - iy
		tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
		a = grid[iy % cells][ix % cells]
		b = grid[iy % cells][(ix + 1) % cells]
		c = grid[(iy + 1) % cells][ix % cells]
		d = grid[(iy + 1) % cells][(ix + 1) % cells]
		return (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty

	return at


def main():
	layers = [(noise(16, 1), 0.010), (noise(32, 2), 0.012), (noise(64, 3), 0.012), (noise(128, 4), 0.010)]
	rng = random.Random(5)
	crystals = {(rng.randrange(SIZE), rng.randrange(SIZE)) for _ in range(170)}
	rows = bytearray()
	for y in range(SIZE):
		rows.append(0)
		for x in range(SIZE):
			grain = sum(layer(x, y) * amount for layer, amount in layers)
			light = 0.972 + grain
			if (x, y) in crystals:
				light = 1.0
			dark = 1 - min(1.0, light)
			# The darker grains are a touch bluer, as shaded snow is.
			for strength in (1.15, 1.0, 0.7):
				rows.append(max(0, min(255, round(255 * (1 - dark * strength)))))
			rows.append(255)

	def chunk(kind, data):
		return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

	png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0))
	png += chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b"")
	with open(OUT, "wb") as file:
		file.write(png)
	print(os.path.normpath(OUT), len(png), "bytes")


if __name__ == "__main__":
	main()
