/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.backend.api.GpuDeviceBackend
 *  com.mojang.renderpearl.frontend.FrontendGpuDevice
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package com.sulkan.shaders.mixin;

import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value={FrontendGpuDevice.class})
public interface GraphDeviceAccessor {
    @Accessor(value="backend")
    public GpuDeviceBackend sulkan$backend();
}

