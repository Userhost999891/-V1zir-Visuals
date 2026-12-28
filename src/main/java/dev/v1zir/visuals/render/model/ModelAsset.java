package dev.v1zir.visuals.render.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.V1zir;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A model of the mod's own (a pet or a character): its Bedrock geometry and animations from the mod's files
 * (assets/v1zir/bedrock/&lt;kind&gt;/&lt;id&gt;.geo.json and .animation.json) and its texture
 * (v1zir:textures/&lt;kind&gt;/&lt;id&gt;.png). Loaded the first time it is asked for (ModelWarmup asks for them all
 * off the render thread soon after the game starts), kept from then on; one that cannot be read is logged once and
 * then left out.
 */
public final class ModelAsset {
	private static final Map<String, ModelAsset> LOADED = new ConcurrentHashMap<>();
	private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

	public final String id;
	public final BedrockModel model;
	public final Map<String, BedrockAnimation.Clip> clips;
	public final Identifier texture;

	private ModelAsset(String id, BedrockModel model, Map<String, BedrockAnimation.Clip> clips, Identifier texture) {
		this.id = id;
		this.model = model;
		this.clips = clips;
		this.texture = texture;
	}

	/** The model kind/id ("characters", "tralalerotralala"), or null if it cannot be loaded. */
	@Nullable
	public static ModelAsset get(String kind, String id) {
		String key = kind + "/" + id;
		ModelAsset known = LOADED.get(key);
		if (known != null || FAILED.contains(key)) return known;
		try {
			BedrockModel model = BedrockModel.parse(json("/assets/v1zir/bedrock/" + key + ".geo.json"));
			Map<String, BedrockAnimation.Clip> clips = BedrockAnimation.parse(json("/assets/v1zir/bedrock/" + key + ".animation.json"));
			known = new ModelAsset(key, model, clips, V1zir.id("textures/" + key + ".png"));
			ModelAsset first = LOADED.putIfAbsent(key, known);
			return first != null ? first : known;
		} catch (IOException | RuntimeException e) {
			FAILED.add(key);
			V1zir.LOGGER.warn("Could not load the model {}", key, e);
			return null;
		}
	}

	private static JsonObject json(String path) throws IOException {
		try (InputStream in = ModelAsset.class.getResourceAsStream(path)) {
			if (in == null) throw new IOException("Missing " + path);
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}

	/** The first clip named one of these (exactly, or ending in "." + the name, as "animation.x.idle"). */
	@Nullable
	public BedrockAnimation.Clip clip(String... names) {
		for (String name : names) {
			BedrockAnimation.Clip exact = clips.get(name);
			if (exact != null) return exact;
			for (Map.Entry<String, BedrockAnimation.Clip> candidate : clips.entrySet()) {
				if (candidate.getKey().endsWith("." + name)) return candidate.getValue();
			}
		}
		return null;
	}

	/** Its idle clip, or its only one (a pet's single loop). */
	@Nullable
	public BedrockAnimation.Clip idle() {
		BedrockAnimation.Clip idle = clip("idle", "static_idle", "animation", "sway");
		return idle != null || clips.isEmpty() ? idle : clips.values().iterator().next();
	}
}
