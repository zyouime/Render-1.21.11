package me.zyouime.mre.utils;

import java.util.function.Consumer;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;

public final class UniformBuffer implements AutoCloseable {

    private final String name;
    private final int size;
    private GpuBuffer buffer;

    public UniformBuffer(String name, int size) {
        this.name = name;
        this.size = size;
    }

    private GpuBuffer buffer() {
        if (this.buffer == null) {
            this.buffer = RenderSystem.getDevice().createBuffer(() -> this.name, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, this.size);
        }
        return this.buffer;
    }


    public GpuBufferSlice write(Consumer<Std140Builder> writer) {
        GpuBuffer buf = buffer();
        try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buf, false, true)) {
            writer.accept(Std140Builder.intoBuffer(view.data()));
        }
        return buf.slice();
    }

    @Override
    public void close() {
        if (this.buffer != null) {
            this.buffer.close();
            this.buffer = null;
        }
    }
}