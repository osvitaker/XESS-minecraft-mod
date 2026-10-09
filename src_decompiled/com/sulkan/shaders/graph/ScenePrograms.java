/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout$Builder
 *  com.mojang.renderpearl.api.pipeline.ColorTargetState
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.ShaderType
 *  com.mojang.renderpearl.api.pipeline.UniformType
 *  com.mojang.renderpearl.api.vertex.VertexFormat
 *  net.minecraft.client.renderer.RenderPipelines
 *  net.minecraft.client.renderer.ShaderDefines
 *  net.minecraft.resources.Identifier
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.sulkan.shaders.graph.GraphShaderSources;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.render.shadow.HeldLightShadowRenderer;
import com.sulkan.shaders.render.shadow.ShadowService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;

final class ScenePrograms
implements AutoCloseable {
    private final List<Sources> rules = new ArrayList<Sources>();
    private final Map<RenderPipeline, RenderPipeline> cache = new IdentityHashMap<RenderPipeline, RenderPipeline>();
    private final Map<RenderPipeline, RenderPipeline> targetCache = new IdentityHashMap<RenderPipeline, RenderPipeline>();
    private final Map<RenderPipeline, RenderPipeline> fallbackCache = new IdentityHashMap<RenderPipeline, RenderPipeline>();
    private final PackGraph graph;
    private static long sequence;

    ScenePrograms(PackGraph graph, PackFiles files) throws IOException {
        this.graph = graph;
        try {
            for (PackGraph.SceneProgram rule2 : graph.scenePrograms()) {
                this.rules.add(new Sources(rule2, files.shader(rule2.vertex(), graph.options()), files.shader(rule2.fragment(), graph.options())));
            }
            for (RenderPipeline pipeline : Stream.concat(RenderPipelines.requiredPipelines().stream(), RenderPipelines.optionalPipelines().stream()).toList()) {
                if (!this.rules.stream().anyMatch(rule -> rule.rule.matches(pipeline.getLocation().toString()))) continue;
                this.replace(pipeline, !graph.sceneTargets().isEmpty());
            }
        }
        catch (Exception failure) {
            this.close();
            throw new IOException("Invalid scene program: " + failure.getMessage(), failure);
        }
    }

    RenderPipeline replace(RenderPipeline base, boolean sceneTargets) {
        if (base instanceof ScenePipeline) {
            return base;
        }
        Map<RenderPipeline, RenderPipeline> cache = sceneTargets ? this.targetCache : this.cache;
        RenderPipeline cached = cache.get(base);
        if (cached != null) {
            return cached;
        }
        Sources selected = null;
        for (Sources rule : this.rules) {
            if (!rule.rule.matches(base.getLocation().toString())) continue;
            if (selected != null) {
                throw new IllegalArgumentException("Overlapping scene program selectors for " + String.valueOf(base.getLocation()));
            }
            selected = rule;
        }
        if (selected != null && !selected.rule.writes().isEmpty() && !sceneTargets) {
            selected = null;
        }
        if (selected == null && !sceneTargets) {
            cache.put(base, base);
            return base;
        }
        Identifier id = ScenePrograms.replacementLocation(base.getLocation(), sequence++);
        ScenePipeline replacement = new ScenePipeline(base, id, selected != null, this.targets(base, selected, sceneTargets), selected == null ? Map.of() : selected.rule.textures(), this.graph.shadowQuality() > 0, this.graph.options().getOrDefault("HELD_LIGHTING", 0.0) > 0.0);
        GraphShaderSources.put(replacement, selected == null ? null : selected.vertex, selected == null ? null : selected.fragment);
        try {
            if (RenderSystem.getCompiledPipelineNullable((RenderPipeline)replacement) == null) {
                throw new IllegalArgumentException("Scene shader is incompatible with " + String.valueOf(base.getLocation()));
            }
        }
        catch (RuntimeException failure) {
            GraphShaderSources.remove(replacement);
            throw failure;
        }
        cache.put(base, replacement);
        return replacement;
    }

    private ColorTargetState[] targets(RenderPipeline base, Sources selected, boolean enabled) {
        if (!enabled) {
            return (ColorTargetState[])base.getColorTargetStates().toArray(ColorTargetState[]::new);
        }
        return ScenePrograms.attachmentStates(base, this.graph, selected == null ? List.of() : selected.rule.writes());
    }

    static ColorTargetState[] attachmentStates(RenderPipeline base, PackGraph graph, List<String> writes) {
        ColorTargetState[] targets = new ColorTargetState[graph.sceneTargets().size() + 1];
        targets[0] = (ColorTargetState)base.getColorTargetStates().getFirst();
        for (int i = 1; i < targets.length; ++i) {
            String name = graph.sceneTargets().get(i - 1);
            boolean enabled = writes.contains(name);
            targets[i] = new ColorTargetState(Optional.empty(), graph.resources().get(name).format(), enabled ? 15 : 0);
        }
        return targets;
    }

    RenderPipeline fallback(RenderPipeline base, boolean sceneTargets) {
        if (!sceneTargets) {
            return base;
        }
        return this.fallbackCache.computeIfAbsent(base, original -> {
            Identifier id = ScenePrograms.replacementLocation(original.getLocation(), sequence++);
            ScenePipeline pipeline = new ScenePipeline((RenderPipeline)original, id, false, this.targets((RenderPipeline)original, null, true), Map.of(), false, false);
            GraphShaderSources.put(pipeline, null, null);
            if (RenderSystem.getCompiledPipelineNullable((RenderPipeline)pipeline) == null) {
                GraphShaderSources.remove(pipeline);
                throw new IllegalStateException("Cannot restore scene pipeline " + String.valueOf(base.getLocation()));
            }
            return pipeline;
        });
    }

    static Identifier replacementLocation(Identifier original, long generation) {
        String namespace = original.getNamespace().contains("sodium") ? "sulkan_sodium" : "sulkan";
        return Identifier.fromNamespaceAndPath((String)namespace, (String)("native_geometry/" + generation));
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean isReplacement(RenderPipeline pipeline) {
        if (!(pipeline instanceof ScenePipeline)) return false;
        ScenePipeline scene = (ScenePipeline)pipeline;
        if (!scene.nativeShader) return false;
        return true;
    }

    long replacementCount() {
        return Stream.concat(this.cache.values().stream(), this.targetCache.values().stream()).filter(ScenePrograms::isReplacement).distinct().count();
    }

    static Map<String, String> textures(RenderPipeline pipeline) {
        Map<String, String> map;
        if (pipeline instanceof ScenePipeline) {
            ScenePipeline scene = (ScenePipeline)pipeline;
            map = scene.textures;
        } else {
            map = Map.of();
        }
        return map;
    }

    @Override
    public void close() {
        for (Map<RenderPipeline, RenderPipeline> entries : List.of(this.cache, this.targetCache, this.fallbackCache)) {
            entries.forEach((base, replacement) -> {
                if (base != replacement) {
                    GraphShaderSources.remove(replacement);
                }
            });
            entries.clear();
        }
    }

    private record Sources(PackGraph.SceneProgram rule, String vertex, String fragment) {
    }

    private static final class ScenePipeline
    extends RenderPipeline {
        private final boolean nativeShader;
        private final Map<String, String> textures;

        ScenePipeline(RenderPipeline base, Identifier id, boolean nativeShader, ColorTargetState[] targets, Map<String, String> textures, boolean shadows, boolean held) {
            super(id, nativeShader ? Map.of(ShaderType.VERTEX, id.withSuffix("_vertex"), ShaderType.FRAGMENT, id.withSuffix("_fragment")) : base.getShaders(), ScenePipeline.defines(base, nativeShader), nativeShader ? ScenePipeline.layouts(base, textures.keySet(), shadows, held) : base.getBindGroupLayouts(), targets, base.getDepthStencilState(), base.getPolygonMode(), base.isCull(), (VertexFormat[])base.getVertexFormatBindings().toArray(VertexFormat[]::new), base.getPrimitiveTopology(), base.pushConstantSize(), base.getSortKey());
            this.nativeShader = nativeShader;
            this.textures = textures;
        }

        private static ShaderDefines defines(RenderPipeline base, boolean nativeShader) {
            if (!nativeShader || !base.getLocation().getPath().equals("pipeline/translucent_terrain")) {
                return base.getShaderDefines();
            }
            return ShaderDefines.builder().define("SULKAN_TRANSLUCENT").build().withOverrides(base.getShaderDefines());
        }

        private static List<BindGroupLayout> layouts(RenderPipeline base, Set<String> textures, boolean shadows, boolean held) {
            ArrayList<BindGroupLayout> layouts = new ArrayList<BindGroupLayout>(base.getBindGroupLayouts());
            BindGroupLayout.Builder extra = BindGroupLayout.builder().withUniform("SulkanFrame", UniformType.UNIFORM_BUFFER).withUniform("SulkanWind", UniformType.UNIFORM_BUFFER);
            if (shadows) {
                ShadowService.layout(extra);
            }
            if (held) {
                HeldLightShadowRenderer.layout(extra);
            }
            for (String texture : textures) {
                if (BindGroupLayout.flattenUniforms((List)base.getBindGroupLayouts()).stream().anyMatch(uniform -> uniform.name().equals(texture))) {
                    throw new IllegalArgumentException("Scene texture conflicts with Minecraft binding " + texture);
                }
                extra.withUniform(texture, UniformType.COMBINED_IMAGE_SAMPLER);
            }
            layouts.add(extra.build());
            return List.copyOf(layouts);
        }
    }
}

