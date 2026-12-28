package dev.v1zir.visuals.render.world;

import dev.v1zir.visuals.gui.FadedPicture;
import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.Wearable;
import org.jetbrains.annotations.Nullable;

/**
 * What the effects decided about an entity for one frame, carried on its render state from the
 * moment vanilla extracts it until it is drawn (EntityRenderStateMixin, EntityRenderManagerMixin).
 */
public interface MarkedRenderState extends FadedPicture {
	/** Chams colour (ARGB) of the entity this frame, 0 for none. */
	int v1zir$chams();

	void v1zir$setChams(int argb);

	/** The entity is not drawn at all this frame (a finisher of Kill Effects has its body). */
	boolean v1zir$hidden();

	void v1zir$setHidden(boolean hidden);

	/** The emote pose of a player doing an emote this frame (Emotes), else null. */
	@Nullable
	EmotePose v1zir$emote();

	void v1zir$setEmote(@Nullable EmotePose pose);

	/** A model drawn in place of this player (a preview in the click GUI: a character or a model pet), else null. */
	@Nullable
	ModelAsset v1zir$model();

	void v1zir$setModel(@Nullable ModelAsset model);

	/** Drawn as the player whatever character you are (previews of emotes and cosmetics, which are the player's). */
	boolean v1zir$plain();

	void v1zir$setPlain(boolean plain);

	/** A picture of one of bkclient's cosmetics (a card in the Cosmetics tab): only it is drawn, not the player. */
	@Nullable
	Wearable v1zir$wearable();

	void v1zir$setWearable(@Nullable Wearable wearable);
}
