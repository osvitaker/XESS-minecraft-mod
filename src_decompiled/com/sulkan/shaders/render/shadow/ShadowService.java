/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout$Builder
 *  com.mojang.renderpearl.api.pipeline.UniformType
 *  com.mojang.renderpearl.api.textures.FilterMode
 *  com.mojang.renderpearl.api.textures.GpuSampler
 */
package com.sulkan.shaders.render.shadow;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.sulkan.shaders.config.ShaderQualityPreset;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;

public final class ShadowService {
    private ShadowService() {
    }

    public static boolean enabled() {
        return NativePackRuntime.shadowQuality() > 0 && NativePackRuntime.shadowFrameReady();
    }

    public static boolean entities() {
        return ShadowService.enabled();
    }

    public static ShaderQualityPreset quality() {
        return NativePackRuntime.shadowQuality() > 0 ? ShaderQualityPreset.values()[NativePackRuntime.shadowQuality()] : ShaderQualityPreset.OFF;
    }

    public static float distance() {
        return NativePackRuntime.shadowQuality() > 0 ? (float)NativePackRuntime.shadowDistance() : 384.0f;
    }

    public static long memoryBytes(int quality) {
        int[] sizes;
        if (quality == 0) {
            return 0L;
        }
        long bytes = 560L;
        ShaderQualityPreset preset = ShaderQualityPreset.values()[quality];
        for (int size : sizes = DirectionalShadowRenderer.targetSizes(preset, Integer.MAX_VALUE)) {
            bytes += (long)size * (long)size * 5L;
        }
        for (int i = 0; i < 2; ++i) {
            int size = DirectionalShadowRenderer.entityTargetSize(preset, sizes, i);
            bytes += (long)size * (long)size * 5L;
        }
        return bytes;
    }

    public static void layout(BindGroupLayout.Builder layout) {
        int i;
        layout.withUniform("SulkanShadowData", UniformType.UNIFORM_BUFFER);
        for (i = 0; i < 4; ++i) {
            layout.withUniform("SulkanShadowMap" + i, UniformType.COMBINED_IMAGE_SAMPLER);
        }
        for (i = 0; i < 2; ++i) {
            layout.withUniform("SulkanEntityShadowMap" + i, UniformType.COMBINED_IMAGE_SAMPLER);
        }
    }

    public static void bindTerrain(RenderPass pass) {
        int i;
        DirectionalShadowRenderer shadows = DirectionalShadowRenderer.get();
        if (!shadows.resourcesReady()) {
            throw new IllegalStateException("Shadow producer did not run before native terrain");
        }
        pass.setUniform("SulkanShadowData", shadows.shadowDataSlice());
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        for (i = 0; i < 4; ++i) {
            pass.setUniform("SulkanShadowMap" + i, shadows.target(i).getDepthTextureView(), sampler);
        }
        for (i = 0; i < 2; ++i) {
            pass.setUniform("SulkanEntityShadowMap" + i, shadows.entityTarget(i).getDepthTextureView(), sampler);
        }
    }
}

