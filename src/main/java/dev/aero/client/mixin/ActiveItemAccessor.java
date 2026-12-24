package dev.aero.client.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface ActiveItemAccessor {
    @Accessor("activeItemStack")
    void aero$setActiveItem(ItemStack stack);

    @org.spongepowered.asm.mixin.gen.Invoker("setLivingFlag")
    void aero$setLivingFlag(int mask, boolean value);

    @Accessor("itemUseTimeLeft")
    void aero$setUseTimeLeft(int ticks);
}
