package ru.mentions.utils.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LevelProjection {
    private static GpuBufferSlice slice;

    private LevelProjection() {
    }

    public static void set(GpuBufferSlice value) {
        slice = value;
    }

    public static GpuBufferSlice get() {
        return slice;
    }
}
