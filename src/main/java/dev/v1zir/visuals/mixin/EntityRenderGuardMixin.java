package dev.v1zir.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.v1zir.visuals.module.impl.client.AntiCrashModule;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Anti Crash, broken entities: an entity that fails to draw (broken data from a server, a clash between mods) is
 * skipped for that frame, its pushes of the matrix stack undone, instead of the game crashing.
 */
@Mixin(EntityRenderManager.class)
public abstract class EntityRenderGuardMixin {
	@WrapMethod(method = "render")
	private <S extends EntityRenderState> void v1zir$guard(S state, CameraRenderState camera, double x, double y, double z, MatrixStack matrices,
														   OrderedRenderCommandQueue queue, Operation<Void> original) {
		if (!AntiCrashModule.guardsEntities()) {
			original.call(state, camera, x, y, z, matrices, queue);
			return;
		}
		MatrixStack.Entry top = matrices.peek();
		try {
			original.call(state, camera, x, y, z, matrices, queue);
		} catch (RuntimeException e) {
			while (!matrices.isEmpty() && matrices.peek() != top) matrices.pop();
			AntiCrashModule.entityFailed(state, e);
		}
	}
}
