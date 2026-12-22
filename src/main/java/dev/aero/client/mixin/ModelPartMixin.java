package dev.aero.client.mixin;

import dev.aero.client.SkinLayers;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** 3D Skin Layers: lets a model part draw a prepared mesh instead of its boxes. */
@Mixin(ModelPart.class)
public class ModelPartMixin implements SkinLayers.Part {
    @Shadow @Final private List<ModelPart.Cuboid> cuboids;
    @Unique private float[] aero$mesh;

    @Override
    public void aero$mesh(float[] mesh) {
        aero$mesh = mesh;
    }

    @Override
    public ModelPart.Cuboid aero$box() {
        return cuboids.size() == 1 ? cuboids.getFirst() : null;
    }

    @Inject(method = "renderCuboids", at = @At("HEAD"), cancellable = true, require = 0)
    private void aero$drawMesh(MatrixStack.Entry entry, VertexConsumer vertices, int light, int overlay, int color, CallbackInfo ci) {
        if (aero$mesh != null) {
            SkinLayers.draw(aero$mesh, entry, vertices, light, overlay, color);
            ci.cancel();
        }
    }
}
