package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Non-player entities only (players go through PlayerEntityRendererMixin, which overrides these
 * methods): nametag scale, and No Shadows by emptying the shadow pieces of the render state.
 */
@Mixin(value = EntityRenderer.class, priority = 2000)
public class EntityRendererMixin {
    @Inject(method = "updateShadow(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;)V",
            at = @At("TAIL"), require = 0)
    private void aero$noShadow(Entity entity, EntityRenderState state, CallbackInfo ci) {
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.noShadows && state != null) {
            state.shadowPieces.clear();
        }
    }

    @Inject(method = "getLight(Lnet/minecraft/entity/Entity;F)I", at = @At("RETURN"), cancellable = true, require = 0)
    private void aero$dynamicLight(Entity entity, float tickProgress, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> cir) {
        if (dev.aero.client.DynamicLights.active()) {
            cir.setReturnValue(dev.aero.client.DynamicLights.lift(entity.getX(), entity.getEyeY(), entity.getZ(), cir.getReturnValueI()));
        }
    }

    /** TNT Timer: the seconds left as a nametag, so walls hide it like any other tag. */
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void aero$tntTimer(Entity entity, EntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (entity instanceof net.minecraft.entity.decoration.ArmorStandEntity && state.displayName != null) {
            dev.aero.client.Visuals.namedBy(entity, state.displayName.getString()); // older servers float names on armor stands
        }
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.tntTimer && entity instanceof net.minecraft.entity.TntEntity tnt) {
            float s = Math.max(0f, tnt.getFuse() - tickProgress) / 20f;
            state.displayName = net.minecraft.text.Text.literal(String.format(java.util.Locale.ROOT, "%.1fs", s))
                    .withColor(s > 2f ? 0x55D66B : s > 1f ? 0xFFB03A : 0xFF5555);
            state.nameLabelPos = new net.minecraft.util.math.Vec3d(0, entity.getHeight(), 0);
        }
    }

    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), require = 0)
    private void aero$scale(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                             CameraRenderState cameraState, CallbackInfo ci) {
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.nametags && matrices != null && !(state instanceof PlayerEntityRenderState)) {
            float s = Math.max(0.5F, AeroClient.CONFIG.nametagScale);
            matrices.push();
            matrices.scale(s, s, s);
        }
    }

    @Inject(method = "renderLabelIfPresent", at = @At("RETURN"), require = 0)
    private void aero$unscale(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                               CameraRenderState cameraState, CallbackInfo ci) {
        if (AeroClient.CONFIG != null && AeroClient.CONFIG.nametags && matrices != null && !(state instanceof PlayerEntityRenderState)) {
            try {
                matrices.pop();
            } catch (Throwable ignored) {
            }
        }
    }
}
