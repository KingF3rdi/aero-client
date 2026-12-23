package dev.aero.client.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface ActiveItemAccessor {
    @Accessor("activeItemStack")
    void aero$setActiveItem(ItemStack stack);

    @Accessor("itemUseTimeLeft")
    void aero$setUseTimeLeft(int ticks);
}
