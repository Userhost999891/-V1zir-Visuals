package dev.v1zir.visuals.mixin;

import dev.v1zir.visuals.render.emote.EmotePose;
import dev.v1zir.visuals.render.model.ModelAsset;
import dev.v1zir.visuals.render.model.Wearable;
import dev.v1zir.visuals.render.world.MarkedRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The per-frame marks of an entity (chams colour, hidden body), from extraction to drawing. */
@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements MarkedRenderState {
	@Unique
	private int v1zir$chams;
	@Unique
	private boolean v1zir$hidden;
	@Unique
	private EmotePose v1zir$emote;
	@Unique
	private ModelAsset v1zir$model;
	@Unique
	private boolean v1zir$plain;
	@Unique
	private Wearable v1zir$wearable;
	@Unique
	private float v1zir$faded;

	@Override
	public int v1zir$chams() {
		return v1zir$chams;
	}

	@Override
	public void v1zir$setChams(int argb) {
		v1zir$chams = argb;
	}

	@Override
	public boolean v1zir$hidden() {
		return v1zir$hidden;
	}

	@Override
	public void v1zir$setHidden(boolean hidden) {
		v1zir$hidden = hidden;
	}

	@Override
	public EmotePose v1zir$emote() {
		return v1zir$emote;
	}

	@Override
	public void v1zir$setEmote(EmotePose pose) {
		v1zir$emote = pose;
	}

	@Override
	public ModelAsset v1zir$model() {
		return v1zir$model;
	}

	@Override
	public void v1zir$setModel(ModelAsset model) {
		v1zir$model = model;
	}

	@Override
	public boolean v1zir$plain() {
		return v1zir$plain;
	}

	@Override
	public void v1zir$setPlain(boolean plain) {
		v1zir$plain = plain;
	}

	@Override
	public Wearable v1zir$wearable() {
		return v1zir$wearable;
	}

	@Override
	public void v1zir$setWearable(Wearable wearable) {
		v1zir$wearable = wearable;
	}

	@Override
	public float v1zir$faded() {
		return v1zir$faded;
	}

	@Override
	public void v1zir$setFaded(float faded) {
		v1zir$faded = faded;
	}
}
