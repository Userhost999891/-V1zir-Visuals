package dev.v1zir.visuals.render.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * bkclient's cosmetics that are worn (hats, wings, backpacks, ears, tails, paws, stockings and animal heads): the
 * catalog (assets/v1zir/cosmetics/catalog.json, bkclient's own, with its files beside it) and each one's model,
 * animations and idle clip, loaded the first time it is asked for (ModelWarmup asks for them all off the render
 * thread soon after the game starts). One that cannot be read is logged once and left out.
 * <p>
 * The catalog, models, textures and animations are bkclient's (Copyright (c) 2026 bkclient, used under its licence,
 * see THIRD_PARTY_NOTICES.md); the loading follows its CosmeticCatalog and CosmeticRenderer.
 */
public final class Wearables {
	private static final String CATALOG = "cosmetics/catalog.json";
	private static final Map<Wearable.Slot, List<Wearable>> BY_SLOT = load();
	private static final Map<String, Asset> ASSETS = new ConcurrentHashMap<>();
	private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

	private Wearables() {
	}

	/** Every cosmetic of a slot, in the catalog's order. */
	public static List<Wearable> of(Wearable.Slot slot) {
		return BY_SLOT.getOrDefault(slot, List.of());
	}

	/** How many there are in all. */
	public static int count() {
		int n = 0;
		for (List<Wearable> list : BY_SLOT.values()) n += list.size();
		return n;
	}

	/** The titles of a slot's cosmetics, for its setting. */
	public static List<String> titles(Wearable.Slot slot) {
		List<String> out = new ArrayList<>();
		for (Wearable w : of(slot)) out.add(w.title());
		return out;
	}

	/** The cosmetic of this slot with this title, or null. */
	@Nullable
	public static Wearable byTitle(Wearable.Slot slot, String title) {
		for (Wearable w : of(slot)) {
			if (w.title().equals(title)) return w;
		}
		return null;
	}

	/** Its model, animations and idle clip, or null if they cannot be loaded. */
	@Nullable
	public static Asset asset(Wearable wearable) {
		String key = wearable.slot() + ":" + wearable.id();
		Asset known = ASSETS.get(key);
		if (known != null || FAILED.contains(key)) return known;
		try {
			boolean imported = wearable.mount() != Wearable.Mount.DEFAULT;
			BedrockModel model = BedrockModel.parse(json(wearable.model()).getAsJsonObject(), imported, wearable.mount() == Wearable.Mount.LEGACY_HAT);
			Map<String, BedrockAnimation.Clip> clips = wearable.animation() == null ? Map.of()
				: BedrockAnimation.parse(json(wearable.animation()).getAsJsonObject());
			known = new Asset(model, clips, idle(clips));
			Asset first = ASSETS.putIfAbsent(key, known);
			return first != null ? first : known;
		} catch (IOException | RuntimeException e) {
			FAILED.add(key);
			V1zir.LOGGER.warn("Could not load the cosmetic {}", wearable.id(), e);
			return null;
		}
	}

	/** bkclient's choice of the clip that plays while worn: its idle, else its only one. */
	@Nullable
	private static BedrockAnimation.Clip idle(Map<String, BedrockAnimation.Clip> clips) {
		for (String name : new String[]{"static_idle", "idle", "animation", "sway"}) {
			BedrockAnimation.Clip exact = clips.get(name);
			if (exact != null) return exact;
			for (Map.Entry<String, BedrockAnimation.Clip> candidate : clips.entrySet()) {
				if (candidate.getKey().endsWith("." + name)) return candidate.getValue();
			}
		}
		return clips.isEmpty() ? null : clips.values().iterator().next();
	}

	private static Map<Wearable.Slot, List<Wearable>> load() {
		Map<Wearable.Slot, List<Wearable>> result = new EnumMap<>(Wearable.Slot.class);
		for (Wearable.Slot slot : Wearable.Slot.values()) result.put(slot, new ArrayList<>());
		try {
			JsonArray entries = json(CATALOG).getAsJsonArray();
			for (JsonElement element : entries) {
				JsonObject e = element.getAsJsonObject();
				Wearable.Slot slot = Wearable.Slot.valueOf(e.get("slot").getAsString());
				Wearable.Mount mount = e.has("mount") ? Wearable.Mount.valueOf(e.get("mount").getAsString()) : Wearable.Mount.DEFAULT;
				String model = path(e, "model");
				String texture = path(e, "texture");
				String animation = e.has("animation") ? path(e, "animation") : null;
				String id = e.get("id").getAsString();
				String title = title(slot, e.get("name").getAsString(), id, result.get(slot));
				result.get(slot).add(new Wearable(id, title, slot, mount, model, V1zir.id(texture), animation, number(e, "scale", 1f),
					number(e, "offsetX", 0f), number(e, "offsetY", 0f), number(e, "offsetZ", 0f), Math.max(1, (int) number(e, "frames", 1f))));
			}
		} catch (IOException | RuntimeException e) {
			V1zir.LOGGER.warn("Could not read the cosmetics catalog", e);
			for (List<Wearable> list : result.values()) list.clear();
		}
		result.replaceAll((slot, list) -> List.copyOf(list));
		return Collections.unmodifiableMap(result);
	}

	/** Its name, unless a cosmetic of this mod's own in the same slot has it: then a name made from its id. */
	private static String title(Wearable.Slot slot, String name, String id, List<Wearable> before) {
		Set<String> taken = new HashSet<>();
		Cosmetic.Slot ours = slot == Wearable.Slot.HAT ? Cosmetic.Slot.HAT : slot == Wearable.Slot.WINGS ? Cosmetic.Slot.WINGS : null;
		if (ours != null) taken.addAll(List.of(Cosmetic.titles(ours)));
		taken.add(Cosmetic.NONE);
		for (Wearable w : before) taken.add(w.title());
		if (!taken.contains(name)) return name;
		String base = pretty(id);
		String title = base;
		for (int n = 2; taken.contains(title); n++) title = base + " " + n;
		return title;
	}

	/** "hat_pulse_halo" as "Pulse Halo". */
	private static String pretty(String id) {
		String[] words = id.replaceFirst("^(hat|wings|ears|tail|paws|head|backpack)_", "").split("_");
		StringBuilder out = new StringBuilder();
		for (String word : words) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}
		return out.toString();
	}

	private static String path(JsonObject e, String key) {
		String path = e.get(key).getAsString();
		if (!path.startsWith("cosmetics/") || path.contains("..") || !path.matches("[a-z0-9_./-]+")) {
			throw new IllegalArgumentException("Bad cosmetic path " + path);
		}
		return path;
	}

	private static float number(JsonObject e, String key, float fallback) {
		return e.has(key) && !e.get(key).isJsonNull() ? e.get(key).getAsFloat() : fallback;
	}

	private static JsonElement json(String path) throws IOException {
		try (InputStream in = Wearables.class.getResourceAsStream("/assets/v1zir/" + path)) {
			if (in == null) throw new IOException("Missing " + path);
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader);
			}
		}
	}

	/** A cosmetic's loaded model and animations, and the clip it plays while worn (null for none). */
	public record Asset(BedrockModel model, Map<String, BedrockAnimation.Clip> clips, @Nullable BedrockAnimation.Clip idle) {
	}
}
