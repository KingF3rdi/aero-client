package dev.aero.client.mixin;

import dev.aero.client.ShieldFixes;
import dev.aero.client.Visuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Totem pops and shield hits right where the server's message arrives, before other mods can swallow them. */
@Mixin(value = ClientPlayNetworkHandler.class, priority = 500)
public class EntityStatusPacketMixin {
    @Inject(method = "onEntityStatus", at = @At("HEAD"), require = 0)
    private void aero$status(EntityStatusS2CPacket packet, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread() || mc.world == null) {
            return; // called once on the network thread first
        }
        var entity = packet.getEntity(mc.world);
        if (packet.getStatus() == EntityStatuses.USE_TOTEM_OF_UNDYING && entity instanceof LivingEntity living) {
            Visuals.onTotemPop(living);
        }
        if (packet.getStatus() == EntityStatuses.PLAY_DEATH_SOUND_OR_ADD_PROJECTILE_HIT_PARTICLES && entity instanceof LivingEntity living) {
            Visuals.forgetPops(living); // servers that respawn at once never show the player as dead
        }
        ShieldFixes.onStatus(entity, packet.getStatus());
    }
}
