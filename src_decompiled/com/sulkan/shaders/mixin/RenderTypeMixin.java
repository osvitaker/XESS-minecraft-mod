/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  net.minecraft.client.renderer.StagedVertexBuffer$ExecuteInfo
 *  net.minecraft.client.renderer.rendertype.PreparedRenderType
 *  net.minecraft.client.renderer.rendertype.PreparedRenderType$Texture
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.sulkan.shaders.render.shadow.DirectionalShadowPipelines;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.runtime.ShaderRuntime;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={PreparedRenderType.class})
public abstract class RenderTypeMixin {
    @Inject(method={"draw"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$drawEntityShadowCaster(StagedVertexBuffer.ExecuteInfo info, RenderPass pass, RenderPipeline pipeline, CallbackInfo ci) {
        if (ShaderRuntime.resourceReloading() || !DirectionalShadowRenderer.isRenderingShadowMap()) {
            return;
        }
        PreparedRenderType prepared = (PreparedRenderType)this;
        RenderPipeline caster = DirectionalShadowPipelines.entityDepthPipeline(pipeline);
        ci.cancel();
        if (caster == null) {
            return;
        }
        pass.setPipeline(RenderSystem.getCompiledPipeline((RenderPipeline)caster));
        RenderSystem.bindDefaultUniforms((RenderPass)pass);
        pass.setUniform("DynamicTransforms", prepared.dynamicTransforms());
        pass.setUniform("SulkanCascade", DirectionalShadowRenderer.get().cascadeSlice());
        pass.setVertexBuffer(0, info.vertexBuffer().slice());
        for (PreparedRenderType.Texture texture : prepared.textures()) {
            if (!"Sampler0".equals(texture.name())) continue;
            pass.setUniform(texture.name(), texture.textureView(), texture.sampler());
        }
        pass.setIndexBuffer(info.indexBuffer(), info.indexType());
        pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
    }
}

