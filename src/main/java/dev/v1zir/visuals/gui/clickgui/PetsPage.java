package dev.v1zir.visuals.gui.clickgui;

import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.ModuleManager;
import dev.v1zir.visuals.module.impl.visuals.PetsModule;
import dev.v1zir.visuals.render.font.Icons;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.ModelPets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Pets tab: the chosen pet large, and a card for every pet, the game's animals in the breed or colour chosen for
 * them and the model pets playing their animation, turning while hovered. Clicking a card makes it your pet; the
 * breeds, colours, its side and the rest are in its settings (the gear).
 */
final class PetsPage extends LibraryPage {
	/** The game's animals as the cards show them, made for the world they were made in. */
	private final Map<String, LivingEntity> mobs = new HashMap<>();
	private World madeFor;
	private int dressedAs = -1;

	PetsPage(Consumer<Module> openSettings) {
		super(openSettings);
	}

	private static PetsModule pets() {
		return ModuleManager.get(PetsModule.class);
	}

	@Override
	Module module() {
		return pets();
	}

	@Override
	String subtitle() {
		return PetsModule.ANIMALS.length + " pets";
	}

	@Override
	int count() {
		return PetsModule.ANIMALS.length;
	}

	@Override
	String title(int index) {
		return PetsModule.ANIMALS[index];
	}

	@Override
	int chosen() {
		PetsModule pets = pets();
		return pets == null ? -1 : pets.animal.index();
	}

	@Override
	void choose(int index) {
		PetsModule pets = pets();
		if (pets != null) pets.animal.set(PetsModule.ANIMALS[index]);
	}

	@Override
	int icon() {
		return Icons.PAW_PRINT;
	}

	@Override
	boolean drawCard(DrawContext ctx, int index, float x, float y, float w, float h, float hover) {
		return draw(ctx, index, x, y, w, h, cardTurn(hover), 4f, 0.8f);
	}

	@Override
	boolean drawStage(DrawContext ctx, int index, float x, float y, float w, float h, float yaw, float pitch) {
		return draw(ctx, index, x, y, w, h, yaw, pitch, 0.62f);
	}

	private boolean draw(DrawContext ctx, int index, float x, float y, float w, float h, float yaw, float pitch, float fill) {
		String name = PetsModule.ANIMALS[index];
		ModelPets.Entry model = ModelPets.byName(name);
		if (model != null) {
			ModelAsset asset = model.asset();
			return asset != null && Previews.player(ctx, x, y, w, h, yaw, pitch, fill, asset, null, clock * 20f, 0f, 0f);
		}
		LivingEntity mob = mob(name);
		if (mob == null) return false;
		Previews.entity(ctx, mob, x, y, w, h, yaw, pitch, fill);
		return true;
	}

	/** The animal for a card, made once per world and dressed again when a breed or colour changes. */
	private LivingEntity mob(String name) {
		PetsModule pets = pets();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (pets == null || mc.world == null) return null;
		if (madeFor != mc.world) {
			mobs.clear();
			madeFor = mc.world;
			dressedAs = -1;
		}
		int variants = pets.variants();
		if (variants != dressedAs) {
			dressedAs = variants;
			for (LivingEntity mob : mobs.values()) pets.dress(mob);
		}
		LivingEntity mob = mobs.get(name);
		if (mob == null && !mobs.containsKey(name)) {
			mob = pets.preview(name);
			mobs.put(name, mob);
		}
		if (mob != null) mob.age = (int) (clock * 20f);
		return mob;
	}
}
