package dev.aero.client.mixin;

import dev.aero.client.Visuals;
import net.minecraft.client.render.entity.DisplayEntityRenderer;
import net.minecraft.client.render.entity.state.TextDisplayEntityRenderState;
import net.minecraft.entity.decoration.DisplayEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Many PvP servers hide the real nametags and float a text over each player instead: tiers and totem pops go there too. */
@Mixin(value = DisplayEntityRenderer.TextDisplayEntityRenderer.class, priority = 2000)
public class TextDisplayMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/decoration/DisplayEntity$TextDisplayEntity;Lnet/minecraft/client/render/entity/state/TextDisplayEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void aero$tags(DisplayEntity.TextDisplayEntity entity, TextDisplayEntityRenderState state, float tickDelta, CallbackInfo ci) {
        state.textLines = Visuals.withTags(entity, state.textLines);
    }
}
