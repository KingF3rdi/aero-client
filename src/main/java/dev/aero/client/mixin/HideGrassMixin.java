package dev.aero.client.mixin;

import dev.aero.client.AeroClient;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowerBlock;
import net.minecraft.block.TallFlowerBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hide Grass: plants that only decorate are left out of the chunk meshes (Extras.tick rebuilds them on a change). */
@Mixin(value = AbstractBlock.AbstractBlockState.class, priority = 2000)
public abstract class HideGrassMixin {
    @Shadow public abstract Block getBlock();

    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true, require = 0)
    private void aero$hideGrass(CallbackInfoReturnable<BlockRenderType> cir) {
        var c = AeroClient.CONFIG;
        if (c == null || !c.hideGrass) {
            return;
        }
        Block b = getBlock();
        if (b == Blocks.SHORT_GRASS || b == Blocks.TALL_GRASS || b == Blocks.FERN || b == Blocks.LARGE_FERN || b == Blocks.BUSH
                || b == Blocks.SHORT_DRY_GRASS || b == Blocks.TALL_DRY_GRASS
                || c.hideFlowers && (b instanceof FlowerBlock || b instanceof TallFlowerBlock)) {
            cir.setReturnValue(BlockRenderType.INVISIBLE);
        }
    }
}
