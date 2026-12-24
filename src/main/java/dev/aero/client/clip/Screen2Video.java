package dev.aero.client.clip;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;

/** Shrinks and converts the finished picture on the graphics card and fetches it a little later, so the game never waits. */
final class Screen2Video {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("aero", "pipeline/nv12"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.of("aero", "core/nv12"))
            .withSampler("InSampler")
            .withUniform("ClipSize", UniformType.UNIFORM_BUFFER)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .build();

    private static final class Slot {
        GpuBuffer buffer;
        boolean busy;
    }

    private final Recorder to;
    private final GpuTexture texture;
    private final GpuTextureView view;
    private final GpuBuffer size;
    private final Slot[] slots = {new Slot(), new Slot(), new Slot(), new Slot()};
    private boolean closed;

    Screen2Video(Recorder to) {
        this.to = to;
        var device = RenderSystem.getDevice();
        int bytes = to.w * to.h * 3 / 2;
        texture = device.createTexture(() -> "Aero clip", GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_RENDER_ATTACHMENT, TextureFormat.RED8, to.w, to.h * 3 / 2, 1, 1);
        view = device.createTextureView(texture);
        ByteBuffer s = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        s.putFloat(0, to.w).putFloat(4, to.h);
        size = device.createBuffer(() -> "Aero clip size", GpuBuffer.USAGE_UNIFORM, s);
        for (Slot slot : slots) {
            slot.buffer = device.createBuffer(() -> "Aero clip picture", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, bytes);
        }
    }

    void grab(Framebuffer screen, long time) {
        Slot free = null;
        for (Slot s : slots) {
            if (!s.busy) {
                free = s;
                break;
            }
        }
        if (free == null || screen.getColorAttachmentView() == null) {
            return;
        }
        Slot slot = free;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(() -> "Aero clip", view, OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.bindTexture("InSampler", screen.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.setUniform("ClipSize", size);
            pass.draw(0, 3);
        }
        slot.busy = true;
        encoder.copyTextureToBuffer(texture, slot.buffer, 0L, () -> {
            slot.busy = false;
            if (closed) {
                slot.buffer.close();
                return;
            }
            ByteBuffer out = to.empty();
            if (out != null) {
                try (GpuBuffer.MappedView m = RenderSystem.getDevice().createCommandEncoder().mapBuffer(slot.buffer, true, false)) {
                    out.put(m.data());
                }
                to.add(out.flip(), time);
            }
        }, 0);
    }

    void close() {
        closed = true;
        view.close();
        texture.close();
        size.close();
        for (Slot s : slots) {
            if (!s.busy) {
                s.buffer.close();
            }
        }
    }
}
