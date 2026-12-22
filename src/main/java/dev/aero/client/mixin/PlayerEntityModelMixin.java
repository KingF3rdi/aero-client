package dev.aero.client.mixin;

import dev.aero.client.SkinLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D Skin Layers: the angles are set right before each player is drawn, so the meshes of their skin go in here too. */
@Mixin(value = PlayerEntityModel.class, priority = 2000)
public class PlayerEntityModelMixin implements SkinLayers.Model {
    @Unique private boolean aero$skin;

    @Override
    public void aero$wearsSkin() {
        aero$skin = true;
    }

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"), require = 0)
    private void aero$layers(PlayerEntityRenderState state, CallbackInfo ci) {
        if (aero$skin) {
            SkinLayers.apply((PlayerEntityModel) (Object) this, state);
        }
    }
}
