/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor$Attachment
 *  com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.frontend.FrontendRenderPass
 *  org.joml.Vector4fc
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.ModifyVariable
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import com.sulkan.shaders.graph.GraphShaderSources;
import com.sulkan.shaders.graph.NativePackRuntime;
import java.util.List;
import java.util.Optional;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={FrontendRenderPass.class})
public abstract class NativeRenderPassMixin {
    @Shadow
    @Final
    private List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> colorAttachments;
    @Unique
    private RenderPipeline sulkan$pipeline;

    @ModifyVariable(method={"setPipeline"}, at={@At(value="HEAD")}, argsOnly=true)
    private CompiledRenderPipeline sulkan$nativeScenePipeline(CompiledRenderPipeline compiled) {
        RenderPipeline original = GraphShaderSources.original(compiled);
        this.sulkan$pipeline = original == null ? null : NativePackRuntime.scenePipeline(original, this.colorAttachments);
        return this.sulkan$pipeline == null || this.sulkan$pipeline == original ? compiled : RenderSystem.getCompiledPipeline((RenderPipeline)this.sulkan$pipeline);
    }

    @Inject(method={"setPipeline"}, at={@At(value="RETURN")})
    private void sulkan$nativeFrameUniforms(CompiledRenderPipeline pipeline, CallbackInfo ci) {
        if (this.sulkan$pipeline != null) {
            NativePackRuntime.bindSceneUniforms((RenderPass)this, this.sulkan$pipeline);
        }
    }
}

