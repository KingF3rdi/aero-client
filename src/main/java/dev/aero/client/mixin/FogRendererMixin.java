package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import dev.aero.client.SkyFx;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sky Changer: pulls the distance fog toward the chosen sky color so the horizon matches (overworld, not underwater/in lava). */
@Mixin(value = FogRenderer.class, priority = 2000)
public class FogRendererMixin {
    @Unique
    private static boolean aero$customFog(Camera camera) {
        return AeroClient.CONFIG != null && AeroClient.CONFIG.customFog && camera.getSubmersionType() == CameraSubmersionType.NONE;
    }

    /** Custom Fog distance: only ever nearer than the game's own fog, never further. */
    @ModifyArg(method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"),
            index = 4, require = 0)
    private float aero$fogEnd(float end) {
        return aero$customFog(MinecraftClient.getInstance().gameRenderer.getCamera()) ? Math.min(end, AeroClient.CONFIG.customFogDistance) : end;
    }

    @ModifyArg(method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"),
            index = 3, require = 0)
    private float aero$fogStart(float start) {
        return aero$customFog(MinecraftClient.getInstance().gameRenderer.getCamera()) ? Math.min(start, AeroClient.CONFIG.customFogDistance * 0.25f) : start;
    }

    @Inject(method = "getFogColor(Lnet/minecraft/client/render/Camera;FLnet/minecraft/client/world/ClientWorld;IF)Lorg/joml/Vector4f;",
            at = @At("RETURN"), require = 0)
    private void aero$fog(Camera camera, float tickProgress, ClientWorld world, int viewDistance, float darkness,
                          CallbackInfoReturnable<Vector4f> cir) {
        if (aero$customFog(camera)) {
            int c = AeroClient.CONFIG.customFogColor;
            Vector4f v = cir.getReturnValue();
            // night still darkens it: scale by the brightness of the fog the game picked
            float dim = Math.min(1f, Math.max(0.12f, Math.max(v.x, Math.max(v.y, v.z)) / 0.75f));
            v.set(((c >> 16) & 0xFF) / 255f * dim, ((c >> 8) & 0xFF) / 255f * dim, (c & 0xFF) / 255f * dim, v.w);
            return;
        }
        if (!SkyFx.on() || !AeroClient.CONFIG.skyFogMatch || camera.getSubmersionType() != CameraSubmersionType.NONE
                || !world.getRegistryKey().equals(net.minecraft.world.World.OVERWORLD)) {
            return;
        }
        // keep the day/night brightness of the original fog: scale the sky color by its luminance ratio
        Vector4f v = cir.getReturnValue();
        float orig = Math.max(0.02f, Math.max(v.x, Math.max(v.y, v.z)));
        int rgb = SkyFx.skyScaled();
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float top = Math.max(0.02f, Math.max(r, Math.max(g, b)));
        float dim = Math.min(1f, orig / 0.75f); // ~0.75 is the brightest daytime fog channel
        v.set(r / top * dim * top, g / top * dim * top, b / top * dim * top, v.w);
    }
}
