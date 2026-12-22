package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Numerical Enchantments: "Sharpness 5" instead of "Sharpness V". */
@Mixin(value = Enchantment.class, priority = 2000)
public class EnchantmentMixin {
    @Inject(method = "getName", at = @At("RETURN"), require = 0)
    private static void aero$number(RegistryEntry<Enchantment> enchantment, int level, CallbackInfoReturnable<Text> cir) {
        if (AeroClient.CONFIG == null || !AeroClient.CONFIG.enchantNumbers || level == 1 && enchantment.value().getMaxLevel() == 1) {
            return;
        }
        var parts = cir.getReturnValue().getSiblings(); // ..., space, level
        if (!parts.isEmpty()) {
            parts.set(parts.size() - 1, Text.literal(String.valueOf(level)));
        }
    }
}
