package dev.aero.client.mixin;

import dev.aero.client.clip.Clips;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clips: the finished picture, just before it goes to the monitor. */
@Mixin(MinecraftClient.class)
public class ClipFrameMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;swapBuffers(Lnet/minecraft/client/util/tracy/TracyFrameCapturer;)V"), require = 0)
    private void aero$clip(boolean tick, CallbackInfo ci) {
        Clips.frame((MinecraftClient) (Object) this);
    }
}
