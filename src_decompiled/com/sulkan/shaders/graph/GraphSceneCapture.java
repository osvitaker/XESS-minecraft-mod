/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.commands.CommandEncoder
 *  com.mojang.renderpearl.api.textures.GpuTexture
 *  com.mojang.renderpearl.api.textures.GpuTextureView
 *  org.joml.Vector4f
 *  org.joml.Vector4fc
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.sulkan.shaders.graph.PackGraph;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import org.joml.Vector4f;
import org.joml.Vector4fc;

final class GraphSceneCapture
implements AutoCloseable {
    static final String COLOR = "$terrainOpaque";
    static final String DEPTH = "$terrainOpaqueDepth";
    static final String WORLD_DEPTH = "$depth";
    static final String WEATHER = "$weather";
    private final Map<String, GpuFormat> formats = new LinkedHashMap<String, GpuFormat>();
    private Map<String, Image> images = new LinkedHashMap<String, Image>();
    private int width;
    private int height;
    private boolean captured;
    private boolean worldDepthCaptured;
    private long captures;

    static boolean isInput(String name) {
        return COLOR.equals(name) || DEPTH.equals(name);
    }

    GraphSceneCapture(PackGraph graph, RenderTarget main) {
        HashSet used = new HashSet();
        graph.schedule().forEach(pass -> used.addAll(pass.reads().values()));
        graph.scenePrograms().forEach(program -> used.addAll(program.textures().values()));
        if (used.contains(WEATHER)) {
            this.formats.put(WEATHER, main.getColorTexture().getFormat());
        }
        if (used.contains(COLOR)) {
            this.formats.put(COLOR, main.getColorTexture().getFormat());
        }
        if (used.contains(DEPTH)) {
            if (main.getDepthTexture() == null) {
                throw new IllegalArgumentException("Terrain depth capture requires a depth attachment");
            }
            this.formats.put(DEPTH, main.getDepthTexture().getFormat());
        }
        if (used.contains(WORLD_DEPTH)) {
            if (main.getDepthTexture() == null) {
                throw new IllegalArgumentException("World depth capture requires a depth attachment");
            }
            this.formats.put(WORLD_DEPTH, main.getDepthTexture().getFormat());
        }
    }

    long bytes(int width, int height) {
        return this.formats.values().stream().mapToLong(format -> (long)width * (long)height * (long)format.blockSize()).sum();
    }

    long captures() {
        return this.captures;
    }

    /*
     * Exception decompiling
     */
    void resize(int width, int height) {
        /*
         * This method has failed to decompile.  When submitting a bug report, please provide this stack trace, and (if you hold appropriate legal rights) the relevant class file.
         * 
         * org.benf.cfr.reader.util.ConfusedCFRException: Started 2 blocks at once
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.Op04StructuredStatement.getStartingBlocks(Op04StructuredStatement.java:412)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.Op04StructuredStatement.buildNestedBlocks(Op04StructuredStatement.java:487)
         *     at org.benf.cfr.reader.bytecode.analysis.opgraph.Op03SimpleStatement.createInitialStructuredBlock(Op03SimpleStatement.java:736)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisInner(CodeAnalyser.java:850)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysisOrWrapFail(CodeAnalyser.java:278)
         *     at org.benf.cfr.reader.bytecode.CodeAnalyser.getAnalysis(CodeAnalyser.java:201)
         *     at org.benf.cfr.reader.entities.attributes.AttributeCode.analyse(AttributeCode.java:94)
         *     at org.benf.cfr.reader.entities.Method.analyse(Method.java:531)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseMid(ClassFile.java:1055)
         *     at org.benf.cfr.reader.entities.ClassFile.analyseTop(ClassFile.java:942)
         *     at org.benf.cfr.reader.Driver.doJarVersionTypes(Driver.java:257)
         *     at org.benf.cfr.reader.Driver.doJar(Driver.java:139)
         *     at org.benf.cfr.reader.CfrDriverImpl.analyse(CfrDriverImpl.java:76)
         *     at org.benf.cfr.reader.Main.main(Main.java:54)
         */
        throw new IllegalStateException("Decompilation failed");
    }

    void beginFrame() {
        this.captured = false;
        this.worldDepthCaptured = false;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        this.images.forEach((name, image) -> {
            if (name.equals(WORLD_DEPTH)) {
                encoder.clearDepthTexture(image.texture, 0.0);
            } else if (name.equals(DEPTH)) {
                encoder.clearDepthTexture(image.texture, 1.0);
            } else {
                encoder.clearColorTexture(image.texture, (Vector4fc)new Vector4f(0.0f));
            }
        });
    }

    void capture(RenderTarget source) {
        if (this.captured || !this.images.containsKey(COLOR) && !this.images.containsKey(DEPTH)) {
            return;
        }
        if (source.width != this.width || source.height != this.height) {
            throw new IllegalStateException("Terrain snapshot size changed during scene rendering");
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        this.images.forEach((name, image) -> {
            if (name.equals(COLOR) || name.equals(DEPTH)) {
                encoder.copyTextureToTexture(name.equals(DEPTH) ? source.getDepthTexture() : source.getColorTexture(), image.texture, 0, 0, 0, 0, 0, this.width, this.height);
            }
        });
        this.captured = true;
        ++this.captures;
    }

    void captureWorldDepth(RenderTarget source) {
        Image image = this.images.get(WORLD_DEPTH);
        if (this.worldDepthCaptured || image == null) {
            return;
        }
        if (source.width != this.width || source.height != this.height) {
            throw new IllegalStateException("World depth size changed during scene rendering");
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(source.getDepthTexture(), image.texture, 0, 0, 0, 0, 0, this.width, this.height);
        this.worldDepthCaptured = true;
    }

    GpuTextureView weatherView() {
        Image image = this.images.get(WEATHER);
        return image == null ? null : image.view;
    }

    GpuTextureView view(String name) {
        return this.images.get((Object)name).view;
    }

    @Override
    public void close() {
        this.images.values().forEach(Image::close);
        this.images.clear();
    }

    private static /* synthetic */ void lambda$resize$0(Map old) {
        old.values().forEach(Image::close);
    }

    private record Image(GpuTexture texture, GpuTextureView view) implements AutoCloseable
    {
        @Override
        public void close() {
            this.view.close();
            this.texture.close();
        }
    }
}

