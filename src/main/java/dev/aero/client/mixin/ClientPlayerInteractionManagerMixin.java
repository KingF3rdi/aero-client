package dev.aero.client.mixin;

import dev.aero.client.Optimizer;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPlayerInteractionManager.class, priority = 2000)
public class ClientPlayerInteractionManagerMixin {
    @Inject(method = {"attackEntity", "attack"}, at = @At("TAIL"), require = 0)
    private void aero$crystal(PlayerEntity player, Entity target, CallbackInfo ci) {
        Optimizer.onAttackEntity(target);
        dev.aero.client.Extras.onAttack(player, target);
        if (target instanceof PlayerEntity victim && player != null) {
            dev.aero.client.ShieldFixes.onAttack(player, victim);
        }
    }
}
