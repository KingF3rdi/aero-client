package dev.aero.client.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drop Guard: the drop key needs a second press for valuable items. */
@Mixin(value = ClientPlayerEntity.class, priority = 2000)
public class DropGuardMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void aero$guard(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        if (dev.aero.client.Extras.stopDrop((ClientPlayerEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
