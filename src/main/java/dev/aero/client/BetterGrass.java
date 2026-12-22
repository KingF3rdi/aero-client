package dev.aero.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowyBlock;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Better Grass: the sides of grass, podzol and mycelium get the top texture, so hills look like one green surface. */
public final class BetterGrass {
    private BetterGrass() {}

    static void register() {
        ModelLoadingPlugin.register(ctx -> ctx.modifyBlockModelAfterBake().register((model, block) -> {
            BlockState s = block.state();
            return s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.MYCELIUM) ? new Grassy(model) : model;
        }));
    }

    private static final class Grassy extends WrapperBlockStateModel {
        private BakedQuad top;

        Grassy(BlockStateModel model) {
            super(model);
        }

        private BakedQuad top() {
            if (top == null) {
                top = wrapped.getParts(Random.create(42L)).getFirst().getQuads(Direction.UP).getFirst();
            }
            return top;
        }

        private static boolean on(BlockState state) {
            return AeroClient.CONFIG != null && AeroClient.CONFIG.betterGrass && !state.get(SnowyBlock.SNOWY);
        }

        @Override
        public void emitQuads(QuadEmitter emitter, BlockRenderView view, BlockPos pos, BlockState state, Random random,
                              Predicate<@Nullable Direction> cullTest) {
            if (!on(state)) {
                super.emitQuads(emitter, view, pos, state, random, cullTest);
                return;
            }
            boolean everywhere = "All sides".equals(AeroClient.CONFIG.betterGrassMode);
            emitter.pushTransform(quad -> {
                Direction side = quad.nominalFace();
                if (side == null || side.getAxis().isVertical()) {
                    return true;
                }
                // only where the grass goes on one block lower; a cliff keeps its dirt
                if (!everywhere && !view.getBlockState(pos.offset(side).down()).isOf(state.getBlock())) {
                    return true;
                }
                if (quad.tintIndex() != -1) {
                    return false; // the green fringe that lies on top of the dirt side
                }
                quad.spriteBake(top().sprite(), MutableQuadView.BAKE_LOCK_UV);
                quad.tintIndex(top().tintIndex());
                return true;
            });
            super.emitQuads(emitter, view, pos, state, random, cullTest);
            emitter.popTransform();
        }

        @Override
        @Nullable
        public Object createGeometryKey(BlockRenderView view, BlockPos pos, BlockState state, Random random) {
            return on(state) ? null : super.createGeometryKey(view, pos, state, random); // depends on the neighbours
        }
    }
}
