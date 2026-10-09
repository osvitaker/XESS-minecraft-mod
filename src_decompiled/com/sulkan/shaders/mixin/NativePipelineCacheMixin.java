/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.PipelineCache
 *  com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.ShaderSource
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package com.sulkan.shaders.mixin;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.sulkan.shaders.graph.GraphShaderSources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={PipelineCache.class})
public abstract class NativePipelineCacheMixin {
    @Shadow
    @Final
    private ShaderSource shaderSource;

    @Inject(method={"get"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$nativePipeline(RenderPipeline pipeline, CallbackInfoReturnable<CompiledRenderPipeline> cir) {
        if (GraphShaderSources.isNative(pipeline)) {
            cir.setReturnValue((Object)GraphShaderSources.compile(pipeline, this.shaderSource));
        }
    }

    @Inject(method={"get"}, at={@At(value="RETURN")})
    private void sulkan$rememberPipeline(RenderPipeline pipeline, CallbackInfoReturnable<CompiledRenderPipeline> cir) {
        GraphShaderSources.remember(pipeline, (CompiledRenderPipeline)cir.getReturnValue());
    }

    @Inject(method={"insert"}, at={@At(value="HEAD")})
    private void sulkan$rememberPrecompiled(RenderPipeline pipeline, CompiledRenderPipeline compiled, CallbackInfo ci) {
        GraphShaderSources.remember(pipeline, compiled);
    }
}

