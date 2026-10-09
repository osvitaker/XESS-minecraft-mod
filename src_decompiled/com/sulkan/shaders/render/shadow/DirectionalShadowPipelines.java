/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout
 *  com.mojang.renderpearl.api.pipeline.ColorTargetState
 *  com.mojang.renderpearl.api.pipeline.CompareOp
 *  com.mojang.renderpearl.api.pipeline.DepthStencilState
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Builder
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Snippet
 *  com.mojang.renderpearl.api.pipeline.UniformType
 *  net.minecraft.client.renderer.BindGroupLayouts
 *  net.minecraft.client.renderer.RenderPipelines
 */
package com.sulkan.shaders.render.shadow;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.sulkan.shaders.graph.GraphShaderSources;
import com.sulkan.shaders.mixin.RenderPipelinesAccessor;
import com.sulkan.shaders.runtime.ShaderResourceIds;
import java.util.Optional;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;

public final class DirectionalShadowPipelines {
    public static RenderPipeline ENTITY_DEPTH_SOLID;
    public static RenderPipeline ENTITY_DEPTH_CUTOUT;
    public static RenderPipeline ENTITY_DEPTH_TRANSLUCENT;

    private DirectionalShadowPipelines() {
    }

    public static void ensureInitialized() {
        if (ENTITY_DEPTH_SOLID != null) {
            return;
        }
        DirectionalShadowPipelines.close();
        DepthStencilState depthWrite = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, 0.0f, 0.0f);
        ColorTargetState shadowColor = new ColorTargetState(Optional.empty(), GpuFormat.R8_UNORM, 1);
        ENTITY_DEPTH_SOLID = DirectionalShadowPipelines.entity("pipeline/shadow/entity_depth_solid", "entity_shadow_depth").withColorTargetState(shadowColor).withDepthStencilState(depthWrite).withCull(false).withBindGroupLayout(DirectionalShadowPipelines.casterLayout()).build();
        ENTITY_DEPTH_CUTOUT = DirectionalShadowPipelines.entity("pipeline/shadow/entity_depth_cutout", "entity_shadow_depth").withColorTargetState(shadowColor).withDepthStencilState(depthWrite).withShaderDefine("ALPHA_CUTOUT", 0.1f).withCull(false).withBindGroupLayout(DirectionalShadowPipelines.casterLayout()).build();
        ENTITY_DEPTH_TRANSLUCENT = DirectionalShadowPipelines.entity("pipeline/shadow/entity_depth_translucent", "entity_shadow_depth").withColorTargetState(shadowColor).withDepthStencilState(depthWrite).withShaderDefine("ALPHA_CUTOUT", 0.1f).withCull(false).withBindGroupLayout(DirectionalShadowPipelines.casterLayout()).build();
    }

    public static void close() {
        for (RenderPipeline pipeline : new RenderPipeline[]{ENTITY_DEPTH_SOLID, ENTITY_DEPTH_CUTOUT, ENTITY_DEPTH_TRANSLUCENT}) {
            if (pipeline == null) continue;
            GraphShaderSources.remove(pipeline);
        }
        ENTITY_DEPTH_SOLID = null;
        ENTITY_DEPTH_CUTOUT = null;
        ENTITY_DEPTH_TRANSLUCENT = null;
    }

    public static RenderPipeline entityDepthPipeline(RenderPipeline pipeline) {
        if (pipeline == RenderPipelines.ENTITY_SOLID || pipeline == RenderPipelines.ENTITY_SOLID_Z_OFFSET_FORWARD) {
            return ENTITY_DEPTH_SOLID;
        }
        if (pipeline == RenderPipelines.ENTITY_CUTOUT || pipeline == RenderPipelines.ENTITY_CUTOUT_CULL || pipeline == RenderPipelines.ENTITY_CUTOUT_Z_OFFSET || pipeline == RenderPipelines.ENTITY_CUTOUT_DISSOLVE || pipeline == RenderPipelines.ARMOR_CUTOUT_NO_CULL || pipeline == RenderPipelines.ARMOR_DECAL_CUTOUT_NO_CULL) {
            return ENTITY_DEPTH_CUTOUT;
        }
        if (pipeline == RenderPipelines.ENTITY_TRANSLUCENT || pipeline == RenderPipelines.ENTITY_TRANSLUCENT_CULL) {
            return ENTITY_DEPTH_TRANSLUCENT;
        }
        return null;
    }

    private static RenderPipeline.Builder entity(String location, String shaderName) {
        return RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{RenderPipelinesAccessor.sulkan$entitySnippet()}).withLocation(ShaderResourceIds.id(location)).withVertexShader(ShaderResourceIds.coreShader(shaderName)).withFragmentShader(ShaderResourceIds.coreShader(shaderName)).withBindGroupLayout(BindGroupLayouts.SAMPLER1);
    }

    private static BindGroupLayout casterLayout() {
        return BindGroupLayout.builder().withUniform("SulkanCascade", UniformType.UNIFORM_BUFFER).build();
    }
}

