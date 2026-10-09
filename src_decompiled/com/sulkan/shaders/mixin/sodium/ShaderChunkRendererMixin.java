/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.vertex.VertexFormat
 *  net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass
 *  net.minecraft.client.renderer.oit.OitStage
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package com.sulkan.shaders.mixin.sodium;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.render.shadow.SodiumTerrainShadowPipelines;
import com.sulkan.shaders.runtime.ShaderRuntime;
import java.util.IdentityHashMap;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.renderer.oit.OitStage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={ShaderChunkRenderer.class}, remap=false)
public abstract class ShaderChunkRendererMixin {
    @Unique
    private final Map<TerrainRenderPass, RenderPipeline> sulkan$programs = new IdentityHashMap<TerrainRenderPass, RenderPipeline>();
    @Shadow
    @Final
    protected VertexFormat vertexFormat;

    @Shadow
    private RenderPipeline createShader(String path, TerrainRenderPass pass) {
        throw new AssertionError();
    }

    @Inject(method={"compileProgram"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$useTerrainShadowPipeline(TerrainRenderPass pass, OitStage stage, CallbackInfoReturnable<RenderPipeline> cir) {
        if (ShaderRuntime.resourceReloading()) {
            return;
        }
        if (DirectionalShadowRenderer.isRenderingShadowMap()) {
            cir.setReturnValue((Object)SodiumTerrainShadowPipelines.caster(pass, this.vertexFormat));
        } else if (stage == null) {
            cir.setReturnValue((Object)this.sulkan$programs.computeIfAbsent(pass, key -> this.createShader("blocks/block_layer_opaque", (TerrainRenderPass)key)));
        }
    }
}

