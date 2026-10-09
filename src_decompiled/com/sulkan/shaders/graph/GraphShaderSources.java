/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline
 *  com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline$Pending
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.ShaderSource
 *  com.mojang.renderpearl.api.pipeline.ShaderSource$CachedIncludeSource
 *  com.mojang.renderpearl.api.pipeline.ShaderType
 *  net.minecraft.resources.Identifier
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.sulkan.shaders.runtime.NativeShaderPreprocessor;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.resources.Identifier;

public final class GraphShaderSources {
    private static final Map<RenderPipeline, Source> SOURCES = new IdentityHashMap<RenderPipeline, Source>();
    private static final Map<RenderPipeline, CompiledRenderPipeline> COMPILED = new IdentityHashMap<RenderPipeline, CompiledRenderPipeline>();
    private static final Map<CompiledRenderPipeline, RenderPipeline> ORIGINAL = new WeakHashMap<CompiledRenderPipeline, RenderPipeline>();
    private static final Map<RenderPipeline, Runnable> RETIRE = new IdentityHashMap<RenderPipeline, Runnable>();

    private GraphShaderSources() {
    }

    public static void put(RenderPipeline pipeline, String vertex, String fragment) {
        SOURCES.put(pipeline, new Source(vertex, fragment));
    }

    public static String get(RenderPipeline pipeline, ShaderType type) {
        Source source = SOURCES.get(pipeline);
        return source == null ? null : (type == ShaderType.VERTEX ? source.vertex : source.fragment);
    }

    public static boolean contains(RenderPipeline pipeline) {
        return SOURCES.containsKey(pipeline);
    }

    public static boolean isNative(RenderPipeline pipeline) {
        return GraphShaderSources.contains(pipeline) || pipeline.getShaders().values().stream().anyMatch(id -> id.getNamespace().equals("sulkan"));
    }

    public static void remember(RenderPipeline pipeline, CompiledRenderPipeline compiled) {
        if (compiled != null) {
            ORIGINAL.put(compiled, pipeline);
        }
    }

    public static RenderPipeline original(CompiledRenderPipeline compiled) {
        return ORIGINAL.get(compiled);
    }

    public static CompiledRenderPipeline compile(RenderPipeline pipeline, ShaderSource fallback) {
        CompiledRenderPipeline cached = COMPILED.get(pipeline);
        if (cached != null && !cached.isClosed()) {
            return cached;
        }
        try (NativeSources sources = new NativeSources(pipeline, fallback);){
            CompiledRenderPipeline compiled = ((CompiledRenderPipeline.Pending)RenderSystem.getDevice().compilePipeline(pipeline, (ShaderSource)sources, Runnable::run).join()).finishCompile();
            if (compiled == null) {
                throw new IllegalStateException("Failed to compile native pipeline " + String.valueOf(pipeline.getLocation()));
            }
            COMPILED.put(pipeline, compiled);
            GraphShaderSources.remember(pipeline, compiled);
            CompiledRenderPipeline compiledRenderPipeline = compiled;
            return compiledRenderPipeline;
        }
    }

    public static void onRetire(RenderPipeline pipeline, Runnable callback) {
        RETIRE.put(pipeline, callback);
    }

    public static void remove(RenderPipeline pipeline) {
        Runnable retire;
        SOURCES.remove(pipeline);
        CompiledRenderPipeline compiled = COMPILED.remove(pipeline);
        if (compiled != null) {
            ORIGINAL.remove(compiled);
            compiled.close();
        }
        if ((retire = RETIRE.remove(pipeline)) != null) {
            retire.run();
        }
    }

    private record Source(String vertex, String fragment) {
    }

    public static final class NativeSources
    implements ShaderSource {
        private final RenderPipeline pipeline;
        private final ShaderSource fallback;
        private final Map<Identifier, ShaderSource.CachedIncludeSource> includes = new HashMap<Identifier, ShaderSource.CachedIncludeSource>();

        NativeSources(RenderPipeline pipeline, ShaderSource fallback) {
            this.pipeline = pipeline;
            this.fallback = fallback;
        }

        public boolean isNative(ShaderType type) {
            return GraphShaderSources.get(this.pipeline, type) != null || ((Identifier)this.pipeline.getShaders().get(type)).getNamespace().equals("sulkan");
        }

        public String getShader(Identifier id, ShaderType type) {
            String custom = GraphShaderSources.get(this.pipeline, type);
            if (custom != null) {
                return custom;
            }
            if (!id.getNamespace().equals("sulkan")) {
                return this.fallback.getShader(id, type);
            }
            String source = NativeSources.text("assets/" + id.getNamespace() + "/shaders/" + id.getPath() + (type == ShaderType.FRAGMENT ? ".fsh" : ".vsh"));
            if (source == null) {
                return null;
            }
            final HashSet imported = new HashSet();
            return String.join((CharSequence)"", new NativeShaderPreprocessor(this){
                {
                    Objects.requireNonNull(this$0);
                }

                @Override
                public String applyImport(boolean local, String name) {
                    if (!imported.add(name)) {
                        return null;
                    }
                    Identifier include = Identifier.parse((String)name);
                    String body = NativeSources.text("assets/" + include.getNamespace() + "/shaders/include/" + include.getPath());
                    if (body == null) {
                        throw new IllegalArgumentException("Missing shader include " + name);
                    }
                    return body;
                }
            }.process(source));
        }

        public ShaderSource.CachedIncludeSource getInclude(Identifier id) {
            if (!id.getNamespace().equals("sulkan")) {
                return this.fallback.getInclude(id);
            }
            return this.includes.computeIfAbsent(id, key -> ShaderSource.CachedIncludeSource.create((Identifier)key, (String)Objects.requireNonNull(NativeSources.text("assets/sulkan/shaders/include/" + key.getPath()))));
        }

        public void close() {
            this.includes.values().forEach(ShaderSource.CachedIncludeSource::close);
        }

        private static String text(String path) {
            String string;
            block8: {
                InputStream stream = GraphShaderSources.class.getClassLoader().getResourceAsStream(path);
                try {
                    String string2 = string = stream == null ? null : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                    if (stream == null) break block8;
                }
                catch (Throwable throwable) {
                    try {
                        if (stream != null) {
                            try {
                                stream.close();
                            }
                            catch (Throwable throwable2) {
                                throwable.addSuppressed(throwable2);
                            }
                        }
                        throw throwable;
                    }
                    catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                }
                stream.close();
            }
            return string;
        }
    }
}

