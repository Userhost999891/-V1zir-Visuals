package dev.v1zir.visuals.render.sky;

/**
 * The colour of the sky round the horizon for the presets whose sky follows the time of day, which the fog over the land
 * takes, so that the edge of the world drawn melts into the sky. Measured from the sky shader itself (the mean of the first
 * three degrees over the horizon) for the sun at different heights, looking away from it and towards it, in clear weather
 * and in rain.
 */
final class SkyHorizon {
	/** How high the sun is (the sine of its height) in each pair of colours. */
	private static final float[] HEIGHTS = {-0.4f, -0.3f, -0.24f, -0.18f, -0.13f, -0.09f, -0.05f, -0.02f, 0.01f, 0.05f, 0.1f, 0.16f, 0.25f, 0.4f, 0.6f, 0.98f};

	private static final int[] REALISTIC = {
		0x535961, 0x434E5A, 0x575B60, 0x424C57, 0x595B5E, 0x424B54, 0x5A595A, 0x535253, 0x4E4B4B, 0x92765D, 0x4A3E40, 0xAF886D,
		0x8D808B, 0xBEA099, 0x9F96A6, 0xD1A59E, 0xC4A4A4, 0xE4AA8D, 0xD6C6B1, 0xECC49C, 0xDBDDCC, 0xEFD8B5, 0xD7E6DD, 0xEFE4C9,
		0xD0E7E8, 0xEDECDB, 0xC5E3EC, 0xE3EEE9, 0xBBDCEB, 0xCEE5ED, 0xAED0E6, 0xAFD0E6};
	private static final int[] REALISTIC_RAIN = {
		0x4A4C4F, 0x3D4146, 0x4C4E50, 0x3C4044, 0x4D4E4F, 0x3B3F43, 0x4C4C4C, 0x484848, 0x3F3E3E, 0x796D63, 0x373233, 0x968379,
		0x787277, 0xAB9D9A, 0x8E8B92, 0xBFAAA7, 0xB1A2A2, 0xD7B9AC, 0xCCC4BB, 0xE4CEBC, 0xD7D7D0, 0xEADDCD, 0xD9E0DC, 0xECE6D9,
		0xD9E3E4, 0xECEBE3, 0xD4E2E7, 0xE6ECEA, 0xCDDCE4, 0xDAE4E8, 0xC1D1DC, 0xC2D2DD};
	private static final int[] WINTER = {
		0x5F6371, 0x4F576A, 0x646470, 0x4E5568, 0x66656F, 0x505466, 0x6F6672, 0x716374, 0x6C5D6C, 0xA78184, 0x6A5165, 0xBD9093,
		0x9C889B, 0xC7A6B1, 0xAA9BAE, 0xD4AEB6, 0xC3ABB2, 0xE3B7B1, 0xD5CBC3, 0xEACFBD, 0xDCDED7, 0xEEE0CE, 0xDBE5E3, 0xEFE9DC,
		0xD7E7EA, 0xEEEEE7, 0xD1E4EC, 0xE6EEEF, 0xC9DEEA, 0xD7E6ED, 0xBED4E4, 0xBFD4E4};
	private static final int[] WINTER_RAIN = {
		0x53555B, 0x464952, 0x56565B, 0x454850, 0x57565B, 0x46484F, 0x5D595E, 0x5E5860, 0x565056, 0x8D7C7D, 0x50464E, 0xA59091,
		0x857C85, 0xB6A6AB, 0x98929B, 0xC4B2B6, 0xB2A7AB, 0xD8C2BF, 0xCCC7C3, 0xE3D5CD, 0xD7D8D5, 0xE9E2DA, 0xDBE0DF, 0xECE9E3,
		0xDCE3E5, 0xEDEDE9, 0xDAE2E6, 0xE8ECEC, 0xD4DEE4, 0xDEE5E8, 0xC9D3DB, 0xCAD4DC};

	private SkyHorizon() {
	}

	/** Whether a preset's horizon is known here. */
	static boolean knows(SkyPreset preset) {
		return preset == SkyPreset.REALISTIC || preset == SkyPreset.WINTER;
	}

	/**
	 * The horizon's colour (opaque) with the sun this high (the sine of its height), looking towards it (1) to away from it
	 * (0), in rain and thunder (0 to 1 each).
	 */
	static int color(SkyPreset preset, float sun, float towards, float rain, float thunder) {
		boolean winter = preset == SkyPreset.WINTER;
		int last = HEIGHTS.length - 1;
		int at = 0;
		while (at < last - 1 && sun > HEIGHTS[at + 1]) at++;
		float share = Math.min(1f, Math.max(0f, (sun - HEIGHTS[at]) / (HEIGHTS[at + 1] - HEIGHTS[at])));
		int color = 0;
		for (int shift = 16; shift >= 0; shift -= 8) {
			float clear = channel(winter ? WINTER : REALISTIC, at, share, towards, shift);
			float wet = channel(winter ? WINTER_RAIN : REALISTIC_RAIN, at, share, towards, shift);
			// As the sky shader does, a thunderstorm darkens all of it (it works on the light, this on the colour shown).
			float value = (clear + (wet - clear) * rain) * (float) Math.pow(1f - thunder * 0.45f, 1.0 / 2.2);
			color |= Math.min(255, Math.max(0, Math.round(value))) << shift;
		}
		return 0xFF000000 | color;
	}

	private static float channel(int[] table, int at, float share, float towards, int shift) {
		float a = mix(table[at * 2] >> shift & 0xFF, table[at * 2 + 1] >> shift & 0xFF, towards);
		float b = mix(table[at * 2 + 2] >> shift & 0xFF, table[at * 2 + 3] >> shift & 0xFF, towards);
		return mix(a, b, share);
	}

	private static float mix(float a, float b, float share) {
		return a + (b - a) * share;
	}
}
