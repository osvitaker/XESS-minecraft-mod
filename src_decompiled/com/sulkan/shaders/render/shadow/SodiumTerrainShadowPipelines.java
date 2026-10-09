/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout
 *  com.mojang.renderpearl.api.pipeline.ColorTargetState
 *  com.mojang.renderpearl.api.pipeline.CompareOp
 *  com.mojang.renderpearl.api.pipeline.DepthStencilState
 *  com.mojang.renderpearl.api.pipeline.PrimitiveTopology
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Builder
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Snippet
 *  com.mojang.renderpearl.api.pipeline.UniformType
 *  com.mojang.renderpearl.api.vertex.VertexFormat
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass
 *  net.minecraft.resources.Identifier
 */
package com.sulkan.shaders.render.shadow;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.sulkan.shaders.runtime.ShaderResourceIds;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.resources.Identifier;

public final class SodiumTerrainShadowPipelines {
    private static final Map<VertexFormat, Map<TerrainRenderPass, RenderPipeline>> CASTERS = new IdentityHashMap<VertexFormat, Map<TerrainRenderPass, RenderPipeline>>();

    private SodiumTerrainShadowPipelines() {
    }

    public static RenderPipeline caster(TerrainRenderPass pass, VertexFormat vertexFormat) {
        return CASTERS.computeIfAbsent(vertexFormat, ignored -> new IdentityHashMap()).computeIfAbsent(pass, ignored -> SodiumTerrainShadowPipelines.build(pass, vertexFormat));
    }

    public static void close() {
        CASTERS.clear();
    }

    private static RenderPipeline build(TerrainRenderPass pass, VertexFormat vertexFormat) {
        String layer = pass.isTranslucent() ? "translucent" : (pass.supportsFragmentDiscard() ? "cutout" : "solid");
        String shader = "sodium_terrain_shadow";
        RenderPipeline.Builder builder = RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[0]).withBindGroupLayout(SodiumTerrainShadowPipelines.sodiumLayout()).withLocation(Identifier.fromNamespaceAndPath((String)"sulkan_sodium", (String)("pipeline/shadow/" + shader + "_" + layer))).withVertexShader(ShaderResourceIds.coreShader(shader)).withFragmentShader(ShaderResourceIds.coreShader(shader)).withPushConstantSize(20).withPrimitiveTopology(PrimitiveTopology.QUADS).withVertexBinding(0, vertexFormat).withShaderDefine("USE_VERTEX_COMPRESSION");
        builder.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, 0.0f, 0.0f)).withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.R8_UNORM, 1)).withCull(false);
        if (pass.isTranslucent()) {
            builder.withShaderDefine("ALPHA_CUTOUT", 0.01f);
        } else if (pass.supportsFragmentDiscard()) {
            builder.withShaderDefine("ALPHA_CUTOUT", 0.5f);
        }
        if (vertexFormat.getElements().stream().anyMatch(element -> element.name().equals("a_SulkanMaterial"))) {
            builder.withShaderDefine("SULKAN_VEGETATION");
        }
        return builder.build();
    }

    private static BindGroupLayout sodiumLayout() {
        return BindGroupLayout.builder().withUniform("u_LightTex", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("u_BlockTex", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("u_Globals", UniformType.UNIFORM_BUFFER).withUniform("SulkanWind", UniformType.UNIFORM_BUFFER).withUniform("u_SectionTimeInfo", UniformType.TEXEL_BUFFER, GpuFormat.R32_SINT).build();
    }
}

