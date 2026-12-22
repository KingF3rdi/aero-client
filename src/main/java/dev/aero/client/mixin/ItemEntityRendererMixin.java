package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: dropped items lie on the ground instead of spinning in the air, at any size. */
@Mixin(value = ItemEntityRenderer.class, priority = 2000)
public class ItemEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void aero$rest(ItemEntity item, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
        var c = AeroClient.CONFIG;
        if (c != null && c.itemPhysics && c.itemFlat && item.isOnGround()) {
            state.age = 0f; // no spinning or bobbing; uniqueOffset still turns every item differently
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V"),
            require = 0)
    private void aero$lay(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                          CameraRenderState camera, CallbackInfo ci) {
        var c = AeroClient.CONFIG;
        if (c == null || !c.itemPhysics) {
            return;
        }
        if (c.itemFlat) {
            var box = state.itemRenderState.getModelBoundingBox();
            float bob = MathHelper.sin(state.age / 10.0F + state.uniqueOffset) * 0.1F + 0.1F;
            if (box.getLengthZ() > 0.0625) { // blocks: upright on the ground
                matrices.translate(0f, -bob - 0.06f, 0f);
            } else { // flat items: on their side, a stack's layers piled up
                matrices.translate(0f, -bob + (float) box.minY - 0.04f + 0.024f * (state.renderedAmount - 1), 0f);
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
            }
        }
        matrices.scale(c.itemScale, c.itemScale, c.itemScale);
    }
}
