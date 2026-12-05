package dev.v1zir.visuals.look;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.cosmetics.CosmeticsModule;
import dev.v1zir.visuals.module.impl.visuals.CharactersModule;
import dev.v1zir.visuals.module.impl.visuals.EmotesModule;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.render.cosmetic.CapeChain;
import dev.v1zir.visuals.render.cosmetic.Cosmetic;
import dev.v1zir.visuals.render.cosmetic.TextureCape;
import dev.v1zir.visuals.render.emote.Emote;
import dev.v1zir.visuals.render.emote.EmotePlayer;
import dev.v1zir.visuals.render.model.Characters;
import dev.v1zir.visuals.render.model.ModelPets;
import dev.v1zir.visuals.render.model.Wearable;
import dev.v1zir.visuals.render.model.Wearables;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;

/**
 * What a player wears and does that the players of this mod near them see (Looks): the cosmetics worn, slot by slot as
 * the Cosmetics settings name them, the cape's weight, the character they turned into, their model pet and the emote
 * they are playing. Only the mod's own items travel, never your own capes, and whatever arrives is checked against the
 * items this game knows: anything else is left off.
 * <p>
 * On the wire a small JSON object, {"v":1,"hat":"…","character":"…","emote":"wave","emoteAt":1.25}, at most MAX bytes.
 */
public final class Look {
	public static final int MAX = 2048;
	private static final int VERSION = 1;
	private static final int LONGEST = 64;
	/** The Cosmetics settings' slots by their names on the wire, and bkclient's slot each one holds. */
	private static final String[] KEYS = {"hat", "wings", "back", "ears", "tail", "paws", "stockings", "head"};
	private static final Wearable.Slot[] SLOTS = {Wearable.Slot.HAT, Wearable.Slot.WINGS, Wearable.Slot.BACKPACK, Wearable.Slot.EARS,
		Wearable.Slot.TAIL, Wearable.Slot.PAWS, Wearable.Slot.STOCKINGS, Wearable.Slot.HEAD};

	/** This mod's own hat and wings. */
	@Nullable
	public final Cosmetic hat;
	@Nullable
	public final Cosmetic wings;
	/** A picture cape of the mod's (bkclient's capes and the AV cape). */
	@Nullable
	public final TextureCape cape;
	/** How heavy the cape hangs (Cape gravity). */
	public final float gravity;
	@Nullable
	public final Characters.Entry character;
	@Nullable
	public final ModelPets.Entry pet;
	@Nullable
	public final Emote emote;
	/** How far into the emote it was when this look was made (seconds), and the speed it plays at. */
	public final float emoteAt;
	public final float emoteSpeed;
	/** bkclient's cosmetics by their slot. */
	private final Wearable[] wearables = new Wearable[Wearable.Slot.values().length];
	/** The titles worn by KEYS that are known (null where nothing is). */
	private final String[] titles = new String[KEYS.length];

	private Look(String[] worn, @Nullable String capeTitle, float gravity, @Nullable String characterId, @Nullable String petName,
				 @Nullable String emoteId, float emoteAt, float emoteSpeed) {
		Cosmetic ownHat = null;
		Cosmetic ownWings = null;
		for (int i = 0; i < KEYS.length; i++) {
			String title = worn[i];
			if (title == null || title.isEmpty() || title.length() > LONGEST || title.equals(Cosmetic.NONE)) continue;
			Wearable theirs = Wearables.byTitle(SLOTS[i], title);
			Cosmetic ours = SLOTS[i] == Wearable.Slot.HAT ? Cosmetic.byTitle(Cosmetic.Slot.HAT, title)
				: SLOTS[i] == Wearable.Slot.WINGS ? Cosmetic.byTitle(Cosmetic.Slot.WINGS, title) : null;
			if (theirs == null && ours == null) continue;
			titles[i] = title;
			wearables[SLOTS[i].ordinal()] = theirs;
			if (SLOTS[i] == Wearable.Slot.HAT) ownHat = ours;
			if (SLOTS[i] == Wearable.Slot.WINGS) ownWings = ours;
		}
		this.hat = ownHat;
		this.wings = ownWings;
		TextureCape picture = capeTitle == null || capeTitle.length() > LONGEST ? null : TextureCape.byTitle(capeTitle);
		this.cape = picture != null && !picture.custom() ? picture : null;
		this.gravity = Float.isFinite(gravity) ? MathHelper.clamp(gravity, 2f, 10f) : CapeChain.WEIGHT;
		this.character = character(characterId);
		this.pet = petName == null || petName.length() > LONGEST ? null : ModelPets.byName(petName);
		this.emote = emoteId == null || emoteId.length() > LONGEST ? null : Emote.byId(emoteId);
		this.emoteAt = Float.isFinite(emoteAt) ? MathHelper.clamp(emoteAt, 0f, 600f) : 0f;
		this.emoteSpeed = Float.isFinite(emoteSpeed) ? MathHelper.clamp(emoteSpeed, 0.5f, 2.5f) : 1f;
	}

	@Nullable
	private static Characters.Entry character(@Nullable String id) {
		if (id == null) return null;
		for (Characters.Entry entry : Characters.ALL) {
			if (entry.id().equals(id)) return entry;
		}
		return null;
	}

	/** bkclient's cosmetic worn in this slot, or null. */
	@Nullable
	public Wearable wearable(Wearable.Slot slot) {
		return wearables[slot.ordinal()];
	}

	/** Nothing worn, no character, pet or emote: nothing to show. */
	public boolean empty() {
		for (String title : titles) if (title != null) return false;
		return cape == null && character == null && pet == null && emote == null;
	}

	/** Your own look now: what the Cosmetics, Characters and Pets modules have on, and the emote you are playing. */
	public static Look mine() {
		String[] worn = new String[KEYS.length];
		String capeTitle = null;
		float gravity = CapeChain.WEIGHT;
		CosmeticsModule cosmetics = ModuleManager.get(CosmeticsModule.class);
		if (cosmetics != null && cosmetics.isEnabled()) {
			for (int i = 0; i < KEYS.length; i++) worn[i] = cosmetics.setting(SLOTS[i]).get();
			TextureCape picture = cosmetics.textureCape();
			if (picture != null && !picture.custom()) capeTitle = picture.title();
			gravity = cosmetics.capeGravity.f();
		}
		CharactersModule characters = ModuleManager.get(CharactersModule.class);
		String characterId = characters != null && characters.isEnabled() ? characters.entry().id() : null;
		PetsModule pets = ModuleManager.get(PetsModule.class);
		ModelPets.Entry pet = pets != null && pets.isEnabled() ? pets.modelPet() : null;
		Emote emote = EmotePlayer.current();
		EmotesModule emotes = ModuleManager.get(EmotesModule.class);
		return new Look(worn, capeTitle, gravity, characterId, pet != null ? pet.name() : null, emote != null ? emote.id : null,
			EmotePlayer.seconds(), emotes != null ? emotes.speed.f() : 1f);
	}

	/** A look as it came from the relay, or null when it is not one. */
	@Nullable
	public static Look decode(byte[] payload) {
		if (payload.length == 0 || payload.length > MAX) return null;
		try {
			JsonElement parsed = JsonParser.parseString(new String(payload, StandardCharsets.UTF_8));
			if (!parsed.isJsonObject()) return null;
			JsonObject o = parsed.getAsJsonObject();
			if (number(o, "v", 0f) != VERSION) return null;
			String[] worn = new String[KEYS.length];
			for (int i = 0; i < KEYS.length; i++) worn[i] = text(o, KEYS[i]);
			return new Look(worn, text(o, "cape"), number(o, "gravity", CapeChain.WEIGHT), text(o, "character"), text(o, "pet"),
				text(o, "emote"), number(o, "emoteAt", 0f), number(o, "emoteSpeed", 1f));
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** As it travels; an empty look as nothing at all (which clears it from the relay). */
	public byte[] encode() {
		return empty() ? new byte[0] : json(true).toString().getBytes(StandardCharsets.UTF_8);
	}

	/** What it shows, without how far the emote has got: the same for two moments of one look. */
	public String signature() {
		return empty() ? "" : json(false).toString();
	}

	private JsonObject json(boolean progress) {
		JsonObject o = new JsonObject();
		o.addProperty("v", VERSION);
		for (int i = 0; i < KEYS.length; i++) {
			if (titles[i] != null) o.addProperty(KEYS[i], titles[i]);
		}
		if (cape != null) {
			o.addProperty("cape", cape.title());
			if (gravity != CapeChain.WEIGHT) o.addProperty("gravity", gravity);
		}
		if (character != null) o.addProperty("character", character.id());
		if (pet != null) o.addProperty("pet", pet.name());
		if (emote != null) {
			o.addProperty("emote", emote.id);
			if (emoteSpeed != 1f) o.addProperty("emoteSpeed", emoteSpeed);
			if (progress) o.addProperty("emoteAt", Math.round(emoteAt * 100f) / 100f);
		}
		return o;
	}

	@Nullable
	private static String text(JsonObject o, String key) {
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return null;
		String s = e.getAsString();
		return s.isEmpty() || s.length() > LONGEST ? null : s;
	}

	private static float number(JsonObject o, String key, float fallback) {
		JsonElement e = o.get(key);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return fallback;
		float f = e.getAsFloat();
		return Float.isFinite(f) ? f : fallback;
	}
}
