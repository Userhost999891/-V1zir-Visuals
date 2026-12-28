package dev.v1zir.visuals.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * The blocks around the camera as the reflection pass (render/Reflections) sees them, in two small
 * textures that wrap around: block x lives in texel x &amp; (size - 1), so moving never shifts any
 * data. A rolling refresh rewrites a few rows every tick and the shader only trusts the part well
 * inside the window.
 * <ul>
 *   <li>Columns, 128 x 128: the first free Y above the highest motion-blocking block (where rain
 *   stops) in R and G, that block's material in B; alpha 0 marks columns not known yet.</li>
 *   <li>Materials, 64 x 32 x 64 blocks: one material byte per block, four Y layers per RGBA texel,
 *   the eight tiles of four layers stacked vertically. Kept only while Block Reflection is on.</li>
 *   <li>Far columns, 512 x 512, like the columns but out to the edge of a 16 chunk view, so water far
 *   away reflects too: refreshed slowly (the whole map every three seconds), only while Block Reflection
 *   is on. Alpha holds bits 9 to 11 of the block's x and z besides the known flag, so a texel still
 *   holding the column from the other side of the window (the camera moved since it was refreshed) is
 *   told apart and not trusted.</li>
 * </ul>
 */
public final class SurfaceMap {
	public static final byte AIR = 0;
	public static final byte SOLID = 1;
	public static final byte WATER = 2;
	/** Glass, ice, polished and smooth stone, quartz, concrete, gems: subtle reflections. */
	public static final byte GLOSSY = 3;
	public static final byte METAL = 4;
	/** Leaves and blocks without collision (plants, flowers, torches): never metal, no puddles. */
	public static final byte FOLIAGE = 5;
	public static final byte LAVA = 6;

	private static final int COLUMNS = 128;
	public static final int FAR = 512;
	/** Rows of far columns per tick (the whole map in 64 ticks), four times as many while it fills. */
	private static final int FAR_BAND = 8;
	private static final int FAR_BANDS = FAR / FAR_BAND;
	private static final int GRID = 64;
	private static final int LAYERS = 32;
	/** Rows of columns per tick (the whole map in 8 ticks); also what one upload covers. */
	private static final int BAND = 16;
	/** Material layers per tick: the whole grid in 16 ticks. */
	private static final int LAYERS_PER_TICK = 2;
	/** A camera jump further than this (teleport, respawn) forgets everything at once. */
	private static final int JUMP = 24;

	private static final String[] FOLIAGE_NAMES = {"leaves"};
	private static final String[] METAL_NAMES = {"iron_block", "gold_block", "netherite_block", "copper", "iron_bars", "iron_door",
		"iron_trapdoor", "anvil", "chain", "cauldron", "hopper", "lightning_rod", "heavy_core"};
	private static final String[] GLOSSY_NAMES = {"glass", "ice", "polished", "smooth", "quartz", "glazed_terracotta", "concrete",
		"obsidian", "amethyst", "diamond_block", "emerald_block", "lapis_block", "prismarine", "purpur", "honey_block", "slime_block"};

	private static final BlockPos.Mutable POS = new BlockPos.Mutable();
	private static final Reference2ByteOpenHashMap<BlockState> MATERIALS = new Reference2ByteOpenHashMap<>();
	private static ByteBuffer columns;
	private static ByteBuffer far;
	private static ByteBuffer grid;
	private static GpuTexture columnTexture;
	private static GpuTextureView columnView;
	private static GpuTexture gridTexture;
	private static GpuTextureView gridView;
	private static GpuTexture farTexture;
	private static GpuTextureView farView;
	private static ClientWorld world;
	/** False after a tick without refresh: what is kept may be outdated by then. */
	private static boolean live;
	private static int lastX;
	private static int lastY;
	private static int lastZ;
	private static int nextBand;
	private static int nextLayer;
	/** Layers refreshed since the grid was last started: it is trusted once every layer is fresh. */
	private static int freshLayers;
	private static int dirtyBands;
	private static int dirtyTiles;
	private static int nextFarBand;
	/** Far bands refreshed since the far map was last cleared (it fills faster until all are). */
	private static int farFilled;
	private static int farTick;
	private static long dirtyFar;
	/** Texel columns of the far map written whole since the last upload (the strips the camera moved into along x). */
	private static final long[] dirtyFarColumns = new long[FAR / 64];
	/** Far columns gathered for an upload of a strip of them; up to FAR_STRIP wide. */
	private static ByteBuffer farStrip;
	private static final int FAR_STRIP = 32;
	/** The far map holds anything (it is cleared once when Block Reflection is turned off). */
	private static boolean farKept;

	static {
		MATERIALS.defaultReturnValue((byte) -1);
	}

	private SurfaceMap() {
	}

	/** Refreshes the next rows around the camera block; materials only when the grid is needed. */
	public static void tick(ClientWorld w, int x, int y, int z, boolean materials) {
		if (columns == null) {
			columns = MemoryUtil.memCalloc(COLUMNS * COLUMNS * 4);
			grid = MemoryUtil.memCalloc(GRID * GRID * LAYERS);
			far = MemoryUtil.memCalloc(FAR * FAR * 4);
		}
		boolean fresh = !live || w != world || Math.abs(x - lastX) > JUMP || Math.abs(y - lastY) > JUMP || Math.abs(z - lastZ) > JUMP;
		if (fresh) {
			live = true;
			world = w;
			MemoryUtil.memSet(columns, 0);
			MemoryUtil.memSet(grid, 0);
			dirtyBands = (1 << COLUMNS / BAND) - 1;
			dirtyTiles = (1 << LAYERS / 4) - 1;
			freshLayers = 0;
			clearFar();
		}
		// The columns that came into the window as the camera moved are written at once, not when the rolling refresh
		// reaches their rows: nothing at the window's edge is ever stale or unknown while you walk, run or fly.
		if (!fresh && materials && (x != lastX || y != lastY || z != lastZ)) revealLayers(lastX, lastY, lastZ, x, y, z);
		if (!fresh && (x != lastX || z != lastZ)) {
			revealColumns(lastX, lastZ, x, z);
			// The far map too: flying fast, the water ahead reflects as soon as it is in reach, instead of when the far
			// refresh comes round to it (seconds later).
			if (farKept) revealFar(lastX, lastZ, x, z);
		}
		lastX = x;
		lastY = y;
		lastZ = z;
		if (fresh) {
			// Everything at once on a fresh start (a world joined, a teleport).
			for (int band = 0; band < COLUMNS / BAND; band++) refreshColumns(x, z);
		} else {
			refreshColumns(x, z);
		}
		if (materials) {
			refreshLayers(x, y, z);
			refreshFar(x, z);
		} else {
			freshLayers = 0;
			if (farKept) clearFar();
		}
	}

	private static void clearFar() {
		MemoryUtil.memSet(far, 0);
		dirtyFar = -1L;
		farFilled = 0;
		farKept = false;
	}

	/** A tick in which nothing needs the map: it starts from scratch when it is needed again. */
	public static void idle() {
		live = false;
		world = null;
	}

	public static boolean gridReady() {
		return freshLayers >= LAYERS;
	}

	public static GpuTextureView columns() {
		return columnView;
	}

	public static GpuTextureView grid() {
		return gridView;
	}

	public static GpuTextureView far() {
		return farView;
	}

	/**
	 * Sends the rows refreshed since the last frame to the GPU (render thread, once per frame).
	 * Returns false until the map has been ticked since it was last idle.
	 */
	public static boolean upload() {
		if (!live) return false;
		if (columnTexture == null) {
			columnTexture = RenderSystem.getDevice().createTexture("V1zir surface columns", 15, TextureFormat.RGBA8, COLUMNS, COLUMNS, 1, 1);
			columnView = RenderSystem.getDevice().createTextureView(columnTexture);
			gridTexture = RenderSystem.getDevice().createTexture("V1zir surface materials", 15, TextureFormat.RGBA8, GRID, GRID * LAYERS / 4, 1, 1);
			gridView = RenderSystem.getDevice().createTextureView(gridTexture);
			farTexture = RenderSystem.getDevice().createTexture("V1zir surface far columns", 15, TextureFormat.RGBA8, FAR, FAR, 1, 1);
			farView = RenderSystem.getDevice().createTextureView(farTexture);
			dirtyBands = (1 << COLUMNS / BAND) - 1;
			dirtyTiles = (1 << LAYERS / 4) - 1;
			dirtyFar = -1L;
		}
		if ((dirtyBands | dirtyTiles) == 0 && dirtyFar == 0L && !farColumnsDirty()) return true;
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		// Each band and tile is contiguous in its buffer, so the buffer window is moved instead of slicing it.
		for (int band = 0; dirtyBands != 0; band++) {
			if ((dirtyBands & 1 << band) == 0) continue;
			dirtyBands &= ~(1 << band);
			int from = band * BAND * COLUMNS * 4;
			columns.limit(from + BAND * COLUMNS * 4).position(from);
			encoder.writeToTexture(columnTexture, columns, NativeImage.Format.RGBA, 0, 0, 0, band * BAND, COLUMNS, BAND);
		}
		columns.clear();
		for (int tile = 0; dirtyTiles != 0; tile++) {
			if ((dirtyTiles & 1 << tile) == 0) continue;
			dirtyTiles &= ~(1 << tile);
			int from = tile * GRID * GRID * 4;
			grid.limit(from + GRID * GRID * 4).position(from);
			encoder.writeToTexture(gridTexture, grid, NativeImage.Format.RGBA, 0, 0, 0, tile * GRID, GRID, GRID);
		}
		grid.clear();
		// Every band written whole this frame already carries the columns.
		boolean allBands = dirtyFar == -1L;
		for (int band = 0; dirtyFar != 0L; band++) {
			if ((dirtyFar & 1L << band) == 0L) continue;
			dirtyFar &= ~(1L << band);
			int from = band * FAR_BAND * FAR * 4;
			far.limit(from + FAR_BAND * FAR * 4).position(from);
			encoder.writeToTexture(farTexture, far, NativeImage.Format.RGBA, 0, 0, 0, band * FAR_BAND, FAR, FAR_BAND);
		}
		far.clear();
		if (farColumnsDirty()) {
			if (!allBands) uploadFarColumns(encoder);
			java.util.Arrays.fill(dirtyFarColumns, 0L);
		}
		return true;
	}

	private static boolean farColumnsDirty() {
		for (long bits : dirtyFarColumns) if (bits != 0L) return true;
		return false;
	}

	/** The far texel columns written whole (strips the camera moved into along x), a run of them at a time. */
	private static void uploadFarColumns(CommandEncoder encoder) {
		if (farStrip == null) farStrip = MemoryUtil.memAlloc(FAR_STRIP * FAR * 4);
		int column = 0;
		while (column < FAR) {
			if ((dirtyFarColumns[column >> 6] & 1L << (column & 63)) == 0L) {
				column++;
				continue;
			}
			int start = column;
			while (column < FAR && column - start < FAR_STRIP && (dirtyFarColumns[column >> 6] & 1L << (column & 63)) != 0L) column++;
			int width = column - start;
			farStrip.clear();
			for (int row = 0; row < FAR; row++) {
				int from = (row * FAR + start) * 4;
				far.limit(from + width * 4).position(from);
				farStrip.put(far);
			}
			far.clear();
			farStrip.flip();
			encoder.writeToTexture(farTexture, farStrip, NativeImage.Format.RGBA, 0, 0, start, 0, width, FAR);
		}
	}

	private static void refreshColumns(int cx, int cz) {
		int bottom = world.getBottomY();
		int x0 = cx - COLUMNS / 2;
		int z0 = cz - COLUMNS / 2;
		for (int row = nextBand * BAND; row < (nextBand + 1) * BAND; row++) {
			// The z of the window that lives in this texel row.
			int z = z0 + Math.floorMod(row - z0, COLUMNS);
			for (int col = 0; col < COLUMNS; col++) {
				int x = x0 + Math.floorMod(col - x0, COLUMNS);
				int i = (row * COLUMNS + col) * 4;
				nearColumn(i, x, z, bottom);
			}
		}
		dirtyBands |= 1 << nextBand;
		nextBand = (nextBand + 1) % (COLUMNS / BAND);
	}

	/** The columns that are in the window around (x, z) and were not in the one around (ox, oz), written now. */
	private static void revealColumns(int ox, int oz, int x, int z) {
		int bottom = world.getBottomY();
		int half = COLUMNS / 2;
		if (x != ox) {
			// A strip along the side the camera moved to, the window's whole depth.
			int from = x > ox ? Math.max(ox + half, x - half) : x - half;
			int to = x > ox ? x + half : Math.min(ox - half, x + half);
			for (int bx = from; bx < to; bx++) {
				for (int bz = z - half; bz < z + half; bz++) nearColumn(((bz & COLUMNS - 1) * COLUMNS + (bx & COLUMNS - 1)) * 4, bx, bz, bottom);
			}
			if (to > from) dirtyBands = (1 << COLUMNS / BAND) - 1;
		}
		if (z != oz) {
			int from = z > oz ? Math.max(oz + half, z - half) : z - half;
			int to = z > oz ? z + half : Math.min(oz - half, z + half);
			for (int bz = from; bz < to; bz++) {
				for (int bx = x - half; bx < x + half; bx++) nearColumn(((bz & COLUMNS - 1) * COLUMNS + (bx & COLUMNS - 1)) * 4, bx, bz, bottom);
				dirtyBands |= 1 << ((bz & COLUMNS - 1) / BAND);
			}
		}
	}

	/** The far columns that are in the window around (x, z) and were not in the one around (ox, oz), written now. */
	private static void revealFar(int ox, int oz, int x, int z) {
		int bottom = world.getBottomY();
		int half = FAR / 2;
		if (x != ox) {
			// A strip along the side the camera moved to, the window's whole depth; uploaded as columns of texels.
			int from = x > ox ? Math.max(ox + half, x - half) : x - half;
			int to = x > ox ? x + half : Math.min(ox - half, x + half);
			for (int bx = from; bx < to; bx++) {
				int chunkZ = Integer.MIN_VALUE;
				WorldChunk chunk = null;
				for (int bz = z - half; bz < z + half; bz++) {
					if (bz >> 4 != chunkZ) {
						chunkZ = bz >> 4;
						chunk = world.isChunkLoaded(bx >> 4, chunkZ) ? world.getChunk(bx >> 4, chunkZ) : null;
					}
					farColumn(((bz & FAR - 1) * FAR + (bx & FAR - 1)) * 4, chunk, bx, bz, bottom);
				}
				int column = bx & FAR - 1;
				dirtyFarColumns[column >> 6] |= 1L << (column & 63);
			}
		}
		if (z != oz) {
			int from = z > oz ? Math.max(oz + half, z - half) : z - half;
			int to = z > oz ? z + half : Math.min(oz - half, z + half);
			for (int bz = from; bz < to; bz++) {
				int chunkX = Integer.MIN_VALUE;
				WorldChunk chunk = null;
				for (int bx = x - half; bx < x + half; bx++) {
					if (bx >> 4 != chunkX) {
						chunkX = bx >> 4;
						chunk = world.isChunkLoaded(chunkX, bz >> 4) ? world.getChunk(chunkX, bz >> 4) : null;
					}
					farColumn(((bz & FAR - 1) * FAR + (bx & FAR - 1)) * 4, chunk, bx, bz, bottom);
				}
				dirtyFar |= 1L << ((bz & FAR - 1) / FAR_BAND);
			}
		}
	}

	/** One near column into texel i. */
	private static void nearColumn(int i, int x, int z, int bottom) {
		// getTopY answers the bottom of the world for chunks that are not loaded.
		int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
		if (top <= bottom) {
			columns.putInt(i, 0);
			return;
		}
		int height = Math.min(top - bottom, 0xFFFF);
		columns.put(i, (byte) (height >> 8));
		columns.put(i + 1, (byte) height);
		columns.put(i + 2, classify(world.getBlockState(POS.set(x, top - 1, z))));
		columns.put(i + 3, (byte) 0xFF);
	}

	/**
	 * The next far rows around the camera, chunk by chunk along each row (one chunk lookup per sixteen columns). A
	 * column of a chunk that is not loaded is left unknown.
	 */
	private static void refreshFar(int cx, int cz) {
		farKept = true;
		int bottom = world.getBottomY();
		int x0 = cx - FAR / 2;
		int z0 = cz - FAR / 2;
		// Filling: four bands a tick. Then one every third tick: the camera's moves and the chunks that arrive are
		// written at once (revealFar, chunkLoaded), so this only catches blocks changing far off.
		if (farFilled >= FAR_BANDS && ++farTick % 3 != 0) return;
		int bands = farFilled < FAR_BANDS ? 4 : 1;
		for (int n = 0; n < bands; n++) {
			int band = nextFarBand;
			nextFarBand = (nextFarBand + 1) % FAR_BANDS;
			if (farFilled < FAR_BANDS) farFilled++;
			for (int row = band * FAR_BAND; row < (band + 1) * FAR_BAND; row++) {
				int z = z0 + Math.floorMod(row - z0, FAR);
				int chunkZ = z >> 4;
				int chunkX = Integer.MIN_VALUE;
				WorldChunk chunk = null;
				for (int col = 0; col < FAR; col++) {
					int x = x0 + Math.floorMod(col - x0, FAR);
					int i = (row * FAR + col) * 4;
					if (x >> 4 != chunkX) {
						chunkX = x >> 4;
						chunk = world.isChunkLoaded(chunkX, chunkZ) ? world.getChunk(chunkX, chunkZ) : null;
					}
					farColumn(i, chunk, x, z, bottom);
				}
			}
			dirtyFar |= 1L << band;
		}
	}

	/** One far column into texel i (chunk null: not loaded, unknown). */
	private static void farColumn(int i, WorldChunk chunk, int x, int z, int bottom) {
		int top = chunk != null ? chunk.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x & 15, z & 15) + 1 : bottom;
		if (top <= bottom) {
			far.putInt(i, 0);
			return;
		}
		int height = Math.min(top - bottom, 0xFFFF);
		far.put(i, (byte) (height >> 8));
		far.put(i + 1, (byte) height);
		far.put(i + 2, classify(chunk.getBlockState(POS.set(x, top - 1, z))));
		// Known, and which 512 block tile of x and z it belongs to (bits 9 to 11).
		far.put(i + 3, (byte) (0x80 | (x >> 9 & 7) << 3 | (z >> 9 & 7)));
	}

	/**
	 * A chunk arrived (or was sent again): its columns are written at once wherever the maps hold them, instead of
	 * waiting for the rolling refresh to come round to them (until then the reflections left it out).
	 */
	public static void chunkLoaded(ClientWorld w, WorldChunk chunk) {
		if (!live || w != world || columns == null) return;
		int bottom = world.getBottomY();
		int x0 = chunk.getPos().getStartX();
		int z0 = chunk.getPos().getStartZ();
		boolean near = Math.abs(x0 + 8 - lastX) < COLUMNS / 2 + 8 && Math.abs(z0 + 8 - lastZ) < COLUMNS / 2 + 8;
		boolean inFar = farKept && Math.abs(x0 + 8 - lastX) < FAR / 2 + 8 && Math.abs(z0 + 8 - lastZ) < FAR / 2 + 8;
		if (!near && !inFar) return;
		for (int z = z0; z < z0 + 16; z++) {
			for (int x = x0; x < x0 + 16; x++) {
				if (near && Math.abs(x - lastX) < COLUMNS / 2 && Math.abs(z - lastZ) < COLUMNS / 2) {
					nearColumn(((z & COLUMNS - 1) * COLUMNS + (x & COLUMNS - 1)) * 4, x, z, bottom);
					dirtyBands |= 1 << ((z & COLUMNS - 1) / BAND);
				}
				if (inFar && Math.abs(x - lastX) < FAR / 2 && Math.abs(z - lastZ) < FAR / 2) {
					farColumn(((z & FAR - 1) * FAR + (x & FAR - 1)) * 4, chunk, x, z, bottom);
					dirtyFar |= 1L << ((z & FAR - 1) / FAR_BAND);
				}
			}
		}
	}

	/**
	 * A block changed (broken, placed, a door opened, leaves gone): its column, near and far, and its cell of the
	 * material grid are written now instead of when the refreshes come round to them. Main thread, as the game's own
	 * change is.
	 */
	public static void blockChanged(BlockPos pos, BlockState state) {
		if (!live || world == null || columns == null) return;
		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();
		int bottom = world.getBottomY();
		int nx = x - lastX;
		int nz = z - lastZ;
		if (nx >= -COLUMNS / 2 && nx < COLUMNS / 2 && nz >= -COLUMNS / 2 && nz < COLUMNS / 2) {
			nearColumn(((z & COLUMNS - 1) * COLUMNS + (x & COLUMNS - 1)) * 4, x, z, bottom);
			dirtyBands |= 1 << ((z & COLUMNS - 1) / BAND);
		}
		if (farKept && nx >= -FAR / 2 && nx < FAR / 2 && nz >= -FAR / 2 && nz < FAR / 2) {
			WorldChunk chunk = world.isChunkLoaded(x >> 4, z >> 4) ? world.getChunk(x >> 4, z >> 4) : null;
			farColumn(((z & FAR - 1) * FAR + (x & FAR - 1)) * 4, chunk, x, z, bottom);
			dirtyFar |= 1L << ((z & FAR - 1) / FAR_BAND);
		}
		int ny = y - lastY;
		if (nx >= -GRID / 2 && nx < GRID / 2 && nz >= -GRID / 2 && nz < GRID / 2 && ny >= -LAYERS / 2 && ny < LAYERS / 2) {
			int layer = y & LAYERS - 1;
			POS.set(x, y, z);
			grid.put((layer >> 2) * GRID * GRID * 4 + (layer & 3) + (z & GRID - 1) * GRID * 4 + (x & GRID - 1) * 4, classify(state));
			dirtyTiles |= 1 << (layer >> 2);
		}
	}

	/**
	 * The material grid's blocks that came into it as the camera moved, written now: its columns along the side moved
	 * to (every layer of them) and its layers above or below. Flying fast, the rolling refresh (two layers a tick) falls
	 * behind, and the grid, which wraps round, would still hold the blocks of 64 back.
	 */
	private static void revealLayers(int ox, int oy, int oz, int x, int y, int z) {
		int half = GRID / 2;
		if (x != ox) {
			int from = x > ox ? Math.max(ox + half, x - half) : x - half;
			int to = x > ox ? x + half : Math.min(ox - half, x + half);
			for (int bx = from; bx < to; bx++) {
				for (int bz = z - half; bz < z + half; bz++) gridColumn(bx, bz, y);
			}
		}
		if (z != oz) {
			int from = z > oz ? Math.max(oz + half, z - half) : z - half;
			int to = z > oz ? z + half : Math.min(oz - half, z + half);
			for (int bz = from; bz < to; bz++) {
				for (int bx = x - half; bx < x + half; bx++) gridColumn(bx, bz, y);
			}
		}
		if (y != oy) {
			int layers = LAYERS / 2;
			int from = y > oy ? Math.max(oy + layers, y - layers) : y - layers;
			int to = y > oy ? y + layers : Math.min(oy - layers, y + layers);
			for (int by = from; by < to; by++) refreshLayer(Math.floorMod(by, LAYERS), x, y, z);
		}
		dirtyTiles = (1 << LAYERS / 4) - 1;
	}

	/** Every layer of the grid's column (bx, bz) around height cy. */
	private static void gridColumn(int bx, int bz, int cy) {
		int y0 = cy - LAYERS / 2;
		int sectionY = Integer.MIN_VALUE;
		ChunkSection section = null;
		for (int y = y0; y < y0 + LAYERS; y++) {
			if (y >> 4 != sectionY) {
				sectionY = y >> 4;
				section = section(bx >> 4, bz >> 4, y);
			}
			byte material = AIR;
			if (section != null) {
				POS.set(bx, y, bz);
				material = classify(section.getBlockState(bx & 15, y & 15, bz & 15));
			}
			int layer = y & LAYERS - 1;
			grid.put((layer >> 2) * GRID * GRID * 4 + (layer & 3) + (bz & GRID - 1) * GRID * 4 + (bx & GRID - 1) * 4, material);
		}
	}

	private static void refreshLayers(int cx, int cy, int cz) {
		for (int n = 0; n < LAYERS_PER_TICK; n++) {
			int layer = nextLayer;
			nextLayer = (nextLayer + 1) % LAYERS;
			refreshLayer(layer, cx, cy, cz);
			if (freshLayers < LAYERS) freshLayers++;
		}
	}

	/** One layer of the grid (the y in it within the window round cy), all of it. */
	private static void refreshLayer(int layer, int cx, int cy, int cz) {
		int x0 = cx - GRID / 2;
		int y0 = cy - LAYERS / 2;
		int z0 = cz - GRID / 2;
		{
			int y = y0 + Math.floorMod(layer - y0, LAYERS);
			int base = (layer >> 2) * GRID * GRID * 4 + (layer & 3);
			// Chunk by chunk, so each section is looked up once and empty ones are skipped whole.
			for (int chunkZ = z0 >> 4; chunkZ <= (z0 + GRID - 1) >> 4; chunkZ++) {
				int zFrom = Math.max(z0, chunkZ << 4);
				int zTo = Math.min(z0 + GRID, (chunkZ << 4) + 16);
				for (int chunkX = x0 >> 4; chunkX <= (x0 + GRID - 1) >> 4; chunkX++) {
					int xFrom = Math.max(x0, chunkX << 4);
					int xTo = Math.min(x0 + GRID, (chunkX << 4) + 16);
					ChunkSection section = section(chunkX, chunkZ, y);
					for (int z = zFrom; z < zTo; z++) {
						int row = base + (z & GRID - 1) * GRID * 4;
						for (int x = xFrom; x < xTo; x++) {
							byte material = AIR;
							if (section != null) {
								POS.set(x, y, z);
								material = classify(section.getBlockState(x & 15, y & 15, z & 15));
							}
							grid.put(row + (x & GRID - 1) * 4, material);
						}
					}
				}
			}
			dirtyTiles |= 1 << (layer >> 2);
		}
	}

	private static ChunkSection section(int chunkX, int chunkZ, int y) {
		if (!world.isChunkLoaded(chunkX, chunkZ)) return null;
		WorldChunk chunk = world.getChunk(chunkX, chunkZ);
		ChunkSection[] sections = chunk.getSectionArray();
		int index = chunk.getSectionIndex(y);
		if (index < 0 || index >= sections.length) return null;
		ChunkSection section = sections[index];
		return section == null || section.isEmpty() ? null : section;
	}

	/** Material of a block state, worked out once per state (POS must hold a position of it). */
	private static byte classify(BlockState state) {
		byte material = MATERIALS.getByte(state);
		if (material < 0) {
			material = material(state);
			MATERIALS.put(state, material);
		}
		return material;
	}

	private static byte material(BlockState state) {
		if (state.isAir()) return AIR;
		FluidState fluid = state.getFluidState();
		if (!fluid.isEmpty()) {
			if (fluid.isIn(FluidTags.LAVA)) return LAVA;
			// Waterlogged plants and slabs show the water around them.
			if (fluid.isIn(FluidTags.WATER) && !state.isOpaqueFullCube()) return WATER;
		}
		String name = Registries.BLOCK.getId(state.getBlock()).getPath();
		if (contains(name, FOLIAGE_NAMES) || state.getCollisionShape(world, POS).isEmpty()) return FOLIAGE;
		if (contains(name, METAL_NAMES)) return METAL;
		if (contains(name, GLOSSY_NAMES) && !name.endsWith("_ore") && !name.endsWith("powder")) return GLOSSY;
		return SOLID;
	}

	private static boolean contains(String name, String[] parts) {
		for (String part : parts) if (name.contains(part)) return true;
		return false;
	}
}
