/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.textures.GpuSampler
 *  net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer
 *  net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices
 *  net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup
 *  net.minecraft.client.renderer.oit.OitStage
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin.sodium;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.runtime.ShaderRuntime;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={SodiumWorldRenderer.class}, remap=false)
public abstract class SodiumWorldRendererMixin {
    @Inject(method={"drawChunkLayer"}, at={@At(value="HEAD")})
    private void sulkan$captureSceneBeforeSodiumTranslucent(RenderPass renderPass, ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double cameraX, double cameraY, double cameraZ, GpuSampler sampler, OitStage stage, CallbackInfo ci) {
        if (group != ChunkSectionLayerGroup.TRANSLUCENT || ShaderRuntime.resourceReloading() || DirectionalShadowRenderer.isRenderingShadowMap()) {
            return;
        }
        NativePackRuntime.captureTerrain();
    }

    @Inject(method={"drawChunkLayer"}, at={@At(value="RETURN")})
    private void sulkan$captureTranslucentDepth(RenderPass renderPass, ChunkSectionLayerGroup group, ChunkRenderMatrices matrices, double x, double y, double z, GpuSampler sampler, OitStage stage, CallbackInfo ci) {
        if (group == ChunkSectionLayerGroup.TRANSLUCENT && !DirectionalShadowRenderer.isRenderingShadowMap()) {
            NativePackRuntime.captureTranslucentDepth();
        }
    }
}

