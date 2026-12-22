package dev.aero.client.mixin;

import dev.aero.client.DynamicLights;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic Lights: the one light lookup behind chunks, block entities and particles. */
@Mixin(value = WorldRenderer.class, priority = 2000)
public class DynamicLightsMixin {
    @Inject(method = "getLightmapCoordinates(Lnet/minecraft/client/render/WorldRenderer$BrightnessGetter;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)I",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void aero$lift(WorldRenderer.BrightnessGetter getter, BlockRenderView world, BlockState state, BlockPos pos,
                                  CallbackInfoReturnable<Integer> cir) {
        if (DynamicLights.active() && !state.isOpaqueFullCube()) {
            cir.setReturnValue(DynamicLights.lift(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, cir.getReturnValueI()));
        }
    }
}
