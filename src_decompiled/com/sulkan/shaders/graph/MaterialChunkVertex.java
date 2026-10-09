/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.vertex.VertexFormat
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder$Vertex
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex
 *  org.lwjgl.system.MemoryUtil
 */
package com.sulkan.shaders.graph;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.sulkan.shaders.graph.MaterialContext;
import com.sulkan.shaders.graph.MaterialTable;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex;
import org.lwjgl.system.MemoryUtil;

public final class MaterialChunkVertex
implements ChunkVertexType {
    private static final VertexFormat FORMAT = VertexFormat.builder((int)0).addAttribute("a_Position", GpuFormat.RG32_UINT).addAttribute("a_Color", GpuFormat.RGBA8_UNORM).addAttribute("a_TexCoord", GpuFormat.RG16_UINT).addAttribute("a_LightAndData", GpuFormat.RGBA8_UINT).addAttribute("a_SulkanMaterial", GpuFormat.R32_UINT).build();
    private final ChunkVertexEncoder encoder;

    public MaterialChunkVertex(MaterialTable materials) {
        ChunkVertexEncoder compact = new CompactChunkVertex().getEncoder();
        this.encoder = (pointer, material, vertices, section) -> {
            compact.write(pointer, material, vertices, section);
            int id = materials.id(MaterialContext.state());
            float minY = Float.POSITIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            for (ChunkVertexEncoder.Vertex v : vertices) {
                minY = Math.min(minY, v.y);
                maxY = Math.max(maxY, v.y);
            }
            for (int vertex = 3; vertex >= 0; --vertex) {
                for (int word = 4; word >= 0; --word) {
                    MemoryUtil.memPutInt((long)(pointer + (long)vertex * 24L + (long)word * 4L), (int)MemoryUtil.memGetInt((long)(pointer + (long)vertex * 20L + (long)word * 4L)));
                }
                int packed = id;
                if (materials.vegetationWind && id >= 2 && id <= 5) {
                    float tip = Math.clamp((vertices[vertex].y - minY) / Math.max(maxY - minY, 0.001f), 0.0f, 1.0f);
                    float weight = id == 5 ? 1.0f : (id == 3 ? tip * 0.5f : (id == 4 ? 0.5f + tip * 0.5f : tip));
                    packed = id | Math.round(weight * 65535.0f) << 16;
                }
                MemoryUtil.memPutInt((long)(pointer + (long)vertex * 24L + 20L), (int)packed);
            }
            return pointer + 96L;
        };
    }

    public VertexFormat getVertexFormat() {
        return FORMAT;
    }

    public ChunkVertexEncoder getEncoder() {
        return this.encoder;
    }
}

