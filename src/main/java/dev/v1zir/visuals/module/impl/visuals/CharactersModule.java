package dev.v1zir.visuals.module.impl.visuals;

import dev.v1zir.visuals.module.Category;
import dev.v1zir.visuals.module.Module;
import dev.v1zir.visuals.module.setting.ModeSetting;
import dev.v1zir.visuals.render.model.Characters;

/**
 * Turns your player into a character: its model in place of yours, as tall as you, playing its idle, walk and attack
 * animations as you stand, move and swing (Characters draws it). Only on your screen. The Characters tab picks one.
 * <p>
 * Adapted from bkclient's character cosmetics (Copyright (c) 2026 bkclient, used under its licence, see
 * THIRD_PARTY_NOTICES.md).
 */
public final class CharactersModule extends Module {
	public final ModeSetting character = add(new ModeSetting("Character", Characters.ALL.getFirst().name(),
		Characters.ALL.stream().map(Characters.Entry::name).toArray(String[]::new)));

	public CharactersModule() {
		super("Characters", "Turn into a character, with its animations", Category.CHARACTERS);
	}

	public Characters.Entry entry() {
		return Characters.byName(character.get());
	}
}
