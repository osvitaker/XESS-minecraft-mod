/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.platform.NativeImage
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice
 *  com.mojang.renderpearl.api.commands.CommandEncoder
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.commands.RenderPass$RenderArea
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor$Attachment
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor$Builder
 *  com.mojang.renderpearl.api.device.GpuDevice
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout
 *  com.mojang.renderpearl.api.pipeline.BindGroupLayout$Builder
 *  com.mojang.renderpearl.api.pipeline.ColorTargetState
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Builder
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Snippet
 *  com.mojang.renderpearl.api.pipeline.UniformType
 *  com.mojang.renderpearl.api.textures.AddressMode
 *  com.mojang.renderpearl.api.textures.FilterMode
 *  com.mojang.renderpearl.api.textures.GpuSampler
 *  com.mojang.renderpearl.api.textures.GpuTexture
 *  com.mojang.renderpearl.api.textures.GpuTextureView
 *  com.mojang.renderpearl.util.UncheckedAutoCloseable
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.minecraft.client.renderer.RenderPipelines
 *  net.minecraft.client.renderer.state.level.CameraRenderState
 *  net.minecraft.client.renderer.state.level.LevelRenderState
 *  net.minecraft.resources.Identifier
 *  org.joml.Matrix4fc
 *  org.joml.Vector4f
 *  org.joml.Vector4fc
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.util.UncheckedAutoCloseable;
import com.sulkan.shaders.graph.ComputeProgram;
import com.sulkan.shaders.graph.GraphAllocations;
import com.sulkan.shaders.graph.GraphBuffers;
import com.sulkan.shaders.graph.GraphFrame;
import com.sulkan.shaders.graph.GraphMipmaps;
import com.sulkan.shaders.graph.GraphSceneCapture;
import com.sulkan.shaders.graph.GraphShaderSources;
import com.sulkan.shaders.graph.MaterialTable;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.graph.ScenePrograms;
import com.sulkan.shaders.graph.StorageImageScope;
import com.sulkan.shaders.mixin.GraphDeviceAccessor;
import com.sulkan.shaders.render.shadow.HeldLightShadowRenderer;
import com.sulkan.shaders.render.shadow.ShadowService;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class GraphRenderer
implements AutoCloseable {
    private static long generation;
    private static final String VERTEX = "#version 450\nlayout(location=0) out vec2 texCoord;\nvoid main() {\n\ttexCoord = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);\n\tgl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);\n}\n";
    private static final String PRESENT = "#version 450\nlayout(location=0) in vec2 texCoord;\nlayout(location=0) out vec4 color;\nuniform sampler2D Source;\nvoid main() { color = texture(Source, texCoord); }\n";
    private final PackGraph graph;
    private final MaterialTable materials;
    private final List<PackGraph.Pass> schedule;
    private final Map<PackGraph.Pass, RenderPipeline> pipelines = new LinkedHashMap<PackGraph.Pass, RenderPipeline>();
    private final Map<PackGraph.Pass, ComputeProgram> computePipelines = new LinkedHashMap<PackGraph.Pass, ComputeProgram>();
    private final List<RenderPipeline> ownedPipelines = new ArrayList<RenderPipeline>();
    private final Map<String, Image[]> images = new LinkedHashMap<String, Image[]>();
    private final GraphFrame frame = new GraphFrame();
    private HeldLightShadowRenderer heldShadows;
    private final GpuSampler sampler;
    private GpuSampler linearSampler;
    private final RenderPipeline present;
    private int width;
    private int height;
    private int parity;
    private boolean closed;
    private long renderedFrames;
    private ScenePrograms scenePrograms;
    private GpuBufferSlice windUniforms;
    private final ByteBuffer windBytes = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder());
    private static final long WIND_START;
    private GpuBufferSlice sceneUniforms;
    private final Map<String, Image> customTextures = new LinkedHashMap<String, Image>();
    private final Map<String, GpuSampler> textureSamplers = new LinkedHashMap<String, GpuSampler>();
    private final Map<String, Integer> mipFilters = new HashMap<String, Integer>();
    private long textureBytes;
    private GraphBuffers buffers;
    private GraphSceneCapture sceneCapture;
    private final Set<RenderPipeline> heldPostPipelines = new HashSet<RenderPipeline>();
    private final Set<RenderPipeline> shadowPostPipelines = new HashSet<RenderPipeline>();

    public MaterialTable materials() {
        return this.materials;
    }

    public HeldLightShadowRenderer heldShadows() {
        return this.heldShadows;
    }

    public long renderedFrames() {
        return this.renderedFrames;
    }

    public long sceneReplacementCount() {
        return this.scenePrograms.replacementCount();
    }

    public void invalidateHistory() {
        this.frame.reset();
    }

    public long terrainCaptures() {
        return this.sceneCapture.captures();
    }

    public void captureTerrain(RenderTarget main) {
        this.sceneCapture.capture(main);
    }

    public void captureWorldDepth(RenderTarget main) {
        this.sceneCapture.captureWorldDepth(main);
    }

    public GraphRenderer(PackGraph graph, PackFiles files, RenderTarget main) throws IOException {
        this.graph = graph;
        this.schedule = graph.schedule();
        this.frame.heldLighting = graph.options().getOrDefault("HELD_LIGHTING", 0.0) > 0.0;
        this.materials = MaterialTable.compile(graph.materials());
        this.materials.vegetationWind = graph.options().containsKey("VEGETATION_WIND");
        GpuDevice device = RenderSystem.getDevice();
        this.sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        try {
            this.linearSampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
            if (graph.sceneTargets().size() + 1 > device.getDeviceInfo().limits().maxColorAttachments()) {
                throw new IOException("GPU cannot provide the pack's scene attachments");
            }
            this.sceneCapture = new GraphSceneCapture(graph, main);
            if (this.frame.heldLighting) {
                this.heldShadows = new HeldLightShadowRenderer(this.frame.heldLight);
            }
            this.scenePrograms = new ScenePrograms(graph, files);
            for (PackGraph.Pass pass : this.schedule) {
                if (pass.isCompute()) {
                    this.computePipelines.put(pass, new ComputeProgram(graph, pass, files));
                    continue;
                }
                if (pass.writes().size() > device.getDeviceInfo().limits().maxColorAttachments()) {
                    throw new IOException("Device cannot provide " + pass.writes().size() + " color attachments for " + pass.name());
                }
                List<GpuFormat> formats = pass.writes().stream().map(n -> graph.resources().get(n).format()).toList();
                this.pipelines.put(pass, this.pipeline(pass.name(), files.shader(pass.fragment(), graph.options()), pass.reads().keySet(), formats, true));
            }
            this.present = this.pipeline("present", PRESENT, Set.of("Source"), List.of(main.getColorTexture().getFormat()), false);
            this.loadTextures(files);
            this.allocate(main.width, main.height);
            this.buffers = new GraphBuffers(graph);
        }
        catch (Exception failure) {
            this.close();
            throw new IOException("Cannot activate " + graph.name() + ": " + failure.getMessage(), failure);
        }
    }

    private RenderPipeline pipeline(String label, String fragment, Set<String> inputs, List<GpuFormat> formats, boolean frameUniform) throws IOException {
        boolean held;
        boolean shadows;
        String path = "native/g" + ++generation + "/" + label;
        BindGroupLayout.Builder bindings = BindGroupLayout.builder();
        inputs.forEach(name -> bindings.withUniform(name, UniformType.COMBINED_IMAGE_SAMPLER));
        if (frameUniform) {
            bindings.withUniform("SulkanFrame", UniformType.UNIFORM_BUFFER);
        }
        boolean bl = shadows = frameUniform && this.graph.shadowQuality() > 0 && fragment.contains("uniform SulkanShadowData");
        if (shadows) {
            ShadowService.layout(bindings);
        }
        boolean bl2 = held = this.frame.heldLighting && fragment.contains("uniform sampler2D SulkanHeldShadow0");
        if (held) {
            HeldLightShadowRenderer.layout(bindings);
        }
        RenderPipeline.Builder builder = RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{RenderPipelines.POST_PROCESSING_SNIPPET}).withLocation(Identifier.fromNamespaceAndPath((String)"sulkan", (String)path)).withVertexShader(Identifier.fromNamespaceAndPath((String)"sulkan", (String)(path + "_vertex"))).withFragmentShader(Identifier.fromNamespaceAndPath((String)"sulkan", (String)(path + "_fragment"))).withBindGroupLayout(bindings.build());
        for (int i = 0; i < formats.size(); ++i) {
            builder.withColorTargetState(i, new ColorTargetState(Optional.empty(), formats.get(i), 15));
        }
        RenderPipeline pipeline = builder.build();
        this.ownedPipelines.add(pipeline);
        if (shadows) {
            this.shadowPostPipelines.add(pipeline);
        }
        if (held) {
            this.heldPostPipelines.add(pipeline);
        }
        GraphShaderSources.put(pipeline, VERTEX, fragment);
        if (RenderSystem.getCompiledPipelineNullable((RenderPipeline)pipeline) == null) {
            throw new IOException("Shader compilation failed in pass " + label + "; see log for source diagnostics");
        }
        return pipeline;
    }

    private void allocate(int width, int height) {
        width = Math.max(1, width);
        height = Math.max(1, height);
        if (this.width == width && this.height == height) {
            return;
        }
        if (this.graph.allocationBytes(width, height) + this.textureBytes + (this.heldShadows == null ? 0L : 0x780000L) + this.sceneCapture.bytes(width, height) + ShadowService.memoryBytes(this.graph.shadowQuality()) > this.graph.budgetBytes()) {
            throw new IllegalArgumentException("Textures and render targets exceed pack memory budget");
        }
        LinkedHashMap<String, Image[]> fresh = new LinkedHashMap<String, Image[]>();
        GraphAllocations plan = GraphAllocations.plan(this.graph);
        HashSet<Integer> storageSlots = new HashSet<Integer>();
        for (PackGraph.Pass pass : this.schedule) {
            if (!pass.isCompute()) continue;
            for (String output : pass.writes()) {
                storageSlots.add(plan.resourceSlots().get(output));
            }
        }
        HashMap<Integer, Image[]> physical = new HashMap<Integer, Image[]>();
        try {
            GpuDevice device = RenderSystem.getDevice();
            for (String name : plan.resourceSlots().keySet()) {
                int slot;
                PackGraph.Resource r = this.graph.resources().get(name);
                if (r.mipmaps()) {
                    this.mipFilters.put(name, GraphMipmaps.filter(r.format()));
                }
                if (physical.containsKey(slot = plan.resourceSlots().get(name).intValue())) {
                    fresh.put(name, (Image[])physical.get(slot));
                    continue;
                }
                int w = r.width(width);
                int h = r.height(height);
                int limit = device.getDeviceInfo().limits().maxTextureSizeForFormat(r.format());
                if (w > limit || h > limit) {
                    throw new IllegalArgumentException("Unsupported size/format for " + name + ": " + w + "x" + h);
                }
                long size = r.bytes(width, height);
                if (size > device.getDeviceInfo().limits().maxMemoryAllocationSize()) {
                    throw new IllegalArgumentException("Allocation exceeds device limit: " + name);
                }
                Image[] pair = new Image[r.history() ? 2 : 1];
                fresh.put(name, pair);
                physical.put(slot, pair);
                for (int i = 0; i < pair.length; ++i) {
                    try (StorageImageScope scope = new StorageImageScope(storageSlots.contains(slot), r.depth());){
                        GpuTexture texture = ((GraphDeviceAccessor)device).sulkan$backend().createTexture("Sulkan " + name, (r.depth() == 1 ? 8 : 0) | 4 | (r.history() || this.graph.sceneTargets().contains(name) || r.mipmaps() ? 1 : 0) | (r.mipmaps() ? 2 : 0), r.format(), w, h, r.depth(), r.mipLevels(width, height));
                        try {
                            GpuTextureView sampled = device.createTextureView(texture);
                            try {
                                pair[i] = new Image(texture, sampled, r.mipmaps() ? device.createTextureView(texture, 0, 1) : sampled);
                                continue;
                            }
                            catch (Exception failure) {
                                sampled.close();
                                throw failure;
                            }
                        }
                        catch (Exception failure) {
                            texture.close();
                            throw failure;
                        }
                    }
                }
            }
        }
        catch (Exception failure) {
            GraphRenderer.destroy(fresh);
            throw failure;
        }
        try {
            this.sceneCapture.resize(width, height);
        }
        catch (Exception failure) {
            GraphRenderer.destroy(fresh);
            throw failure;
        }
        LinkedHashMap<String, Image[]> old = new LinkedHashMap<String, Image[]>(this.images);
        this.images.clear();
        this.images.putAll(fresh);
        if (!old.isEmpty()) {
            RenderSystem.queueFencedTask(() -> GraphRenderer.destroy(old));
        }
        this.width = width;
        this.height = height;
        this.parity = 0;
        this.frame.reset();
    }

    public void render(RenderTarget main, CameraRenderState camera, Matrix4fc view, Object world) {
        if (this.closed) {
            throw new IllegalStateException("Graph is closed");
        }
        this.allocate(main.width, main.height);
        this.sceneCapture.captureWorldDepth(main);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        boolean reset = this.frame.discontinuity(camera, world, view);
        this.buffers.beginFrame(this.parity, reset);
        if (reset) {
            for (Image[] pair : this.images.values()) {
                if (pair.length != 2) continue;
                for (Image image : pair) {
                    if (image.texture.getDepthOrLayers() > 1) {
                        ComputeProgram.clearVolume(image.texture);
                        continue;
                    }
                    encoder.clearColorTexture(image.texture, (Vector4fc)new Vector4f(0.0f));
                }
            }
        }
        GpuBufferSlice uniforms = this.frame.upload(encoder, camera, view, this.width, this.height, reset);
        boolean directPresent = GraphRenderer.canPresentDirectly(this.graph, this.schedule.getLast(), main.getColorTexture().getFormat(), this.width, this.height);
        this.graph.sceneTargets().forEach(this::generateMipmaps);
        for (PackGraph.Pass node : this.schedule) {
            if (node.isCompute()) {
                this.computePipelines.get(node).dispatch(uniforms, resource -> node.writes().contains(resource) ? this.image((String)resource).attachment : this.resolve((String)resource, main), this::sampler, this.buffers);
                node.writes().forEach(this::generateMipmaps);
                continue;
            }
            RenderPassDescriptor.Builder descriptor = RenderPassDescriptor.builder(() -> this.graph.name() + "/" + node.name());
            GpuTexture first = this.image((String)node.writes().getFirst()).texture;
            descriptor.withRenderArea(new RenderPass.RenderArea(0, 0, first.getWidth(0), first.getHeight(0)));
            boolean outputToMain = directPresent && node.equals(this.schedule.getLast());
            for (String output : node.writes()) {
                descriptor.withColorAttachment(outputToMain ? main.getColorTextureView() : this.image((String)output).attachment, Optional.of(new Vector4f(0.0f)));
            }
            try (RenderPass pass = encoder.createRenderPass(descriptor.build());){
                pass.setPipeline(RenderSystem.getCompiledPipeline((RenderPipeline)this.pipelines.get(node)));
                RenderSystem.bindDefaultUniforms((RenderPass)pass);
                pass.setUniform("SulkanFrame", uniforms);
                if (this.heldPostPipelines.contains(this.pipelines.get(node))) {
                    this.heldShadows.bind(pass);
                }
                if (this.shadowPostPipelines.contains(this.pipelines.get(node))) {
                    ShadowService.bindTerrain(pass);
                }
                node.reads().forEach((binding, resource) -> pass.setUniform(binding, this.resolve((String)resource, main), node.linearReads().contains(binding) ? this.linearSampler : this.sampler((String)resource)));
                pass.draw(3, 1, 0, 0);
            }
            node.writes().forEach(this::generateMipmaps);
        }
        if (!directPresent) {
            try (RenderPass pass = encoder.createRenderPass(() -> "Sulkan present", main.getColorTextureView(), Optional.empty());){
                pass.setPipeline(RenderSystem.getCompiledPipeline((RenderPipeline)this.present));
                RenderSystem.bindDefaultUniforms((RenderPass)pass);
                pass.setUniform("Source", this.image((String)this.graph.present()).view, this.sampler);
                pass.draw(3, 1, 0, 0);
            }
        }
        encoder.submit();
        this.parity ^= 1;
        this.frame.commit(camera, view, world);
        ++this.renderedFrames;
    }

    static boolean canPresentDirectly(PackGraph graph, PackGraph.Pass last, GpuFormat format, int width, int height) {
        PackGraph.Resource output = graph.resources().get(graph.present());
        return !last.isCompute() && last.writes().equals(List.of(graph.present())) && !last.reads().containsValue("$scene") && !output.history() && !output.mipmaps() && output.depth() == 1 && output.format() == format && output.width(width) == width && output.height(height) == height;
    }

    private Image image(String name) {
        Image[] pair;
        return pair[(pair = this.images.get(PackGraph.current(name))).length == 1 ? 0 : (PackGraph.previous(name) ? this.parity ^ 1 : this.parity)];
    }

    private void generateMipmaps(String name) {
        if (this.graph.resources().get(name).mipmaps()) {
            GraphMipmaps.generate(this.image((String)name).texture, this.mipFilters.get(name));
        }
    }

    private GpuTextureView resolve(String resource, RenderTarget main) {
        return switch (resource) {
            case "$scene" -> main.getColorTextureView();
            case "$weather" -> this.sceneCapture.view("$weather");
            case "$depth" -> this.sceneCapture.view("$depth");
            case "$handDepth" -> main.getDepthTextureView();
            case "$terrainOpaque", "$terrainOpaqueDepth" -> this.sceneCapture.view(resource);
            default -> resource.startsWith("$texture/") ? this.customTextures.get((Object)resource.substring((int)9)).view : this.image((String)resource).view;
        };
    }

    private GpuSampler sampler(String resource) {
        return resource.startsWith("$texture/") ? this.textureSamplers.get(resource.substring(9)) : this.sampler;
    }

    private void loadTextures(PackFiles files) throws IOException {
        HashSet used = new HashSet();
        this.schedule.forEach(pass -> pass.reads().values().forEach(input -> {
            if (input.startsWith("$texture/")) {
                used.add(input.substring(9));
            }
        }));
        this.graph.scenePrograms().forEach(program -> program.textures().values().stream().filter(asset -> !GraphSceneCapture.isInput(asset)).forEach(used::add));
        GpuDevice device = RenderSystem.getDevice();
        for (String name : used) {
            byte[] png;
            PackGraph.Texture definition;
            block19: {
                definition = this.graph.textures().get(name);
                if (definition.source().equals("$minecraft/clouds")) {
                    try (InputStream stream = Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace((String)"textures/environment/clouds.png"));){
                        png = stream.readNBytes(0x800001);
                        if (png.length > 0x800000) {
                            throw new IOException("Cloud texture exceeds 8 MiB");
                        }
                        break block19;
                    }
                }
                png = files.binary(definition.source());
            }
            ByteBuffer header = ByteBuffer.wrap(png).order(ByteOrder.BIG_ENDIAN);
            if (png.length < 24 || header.getLong(0) != -8552249625308161526L || header.getInt(12) != 1229472850) {
                throw new IOException("Custom textures must be PNG: " + name);
            }
            int w = header.getInt(16);
            int h = header.getInt(20);
            int limit = device.getDeviceInfo().limits().maxTextureSizeForFormat(GpuFormat.RGBA8_UNORM);
            long bytes = (long)w * (long)h * 4L;
            if (w <= 0 || h <= 0 || w > limit || h > limit || bytes > device.getDeviceInfo().limits().maxMemoryAllocationSize() || bytes > this.graph.budgetBytes() - this.textureBytes) {
                throw new IOException("Custom texture exceeds device or pack limits: " + name);
            }
            try (NativeImage image = NativeImage.read((InputStream)new ByteArrayInputStream(png));){
                GpuTexture texture = device.createTexture("Sulkan texture " + name, 5, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
                try {
                    this.customTextures.put(name, new Image(texture, device.createTextureView(texture)));
                }
                catch (Exception failure) {
                    texture.close();
                    throw failure;
                }
                device.createCommandEncoder().writeToTexture(texture, image);
            }
            AddressMode wrap = definition.repeat() ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
            FilterMode filter = definition.linear() ? FilterMode.LINEAR : FilterMode.NEAREST;
            this.textureSamplers.put(name, device.createSampler(wrap, wrap, filter, filter, 1, OptionalDouble.empty()));
            this.textureBytes += bytes;
            if (!definition.source().equals("$minecraft/clouds")) continue;
            this.frame.cloudTextureWidth(w);
        }
    }

    public void beginScene(RenderTarget target, CameraRenderState camera, Matrix4fc view, Object world) {
        this.allocate(target.width, target.height);
        this.sceneCapture.beginFrame();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        for (String name : this.graph.sceneTargets()) {
            encoder.clearColorTexture(this.image((String)name).texture, (Vector4fc)new Vector4f(0.0f));
        }
        this.sceneUniforms = this.frame.upload(encoder, camera, view, this.width, this.height, this.frame.discontinuity(camera, world, view));
        this.windBytes.clear();
        this.windBytes.putFloat((float)(camera.pos.x - Math.floor(camera.pos.x / 4096.0) * 4096.0)).putFloat((float)(camera.pos.y - Math.floor(camera.pos.y / 4096.0) * 4096.0)).putFloat((float)(camera.pos.z - Math.floor(camera.pos.z / 4096.0) * 4096.0)).putFloat((float)(System.nanoTime() - WIND_START) * 1.0E-9f);
        this.windBytes.putFloat(this.graph.options().getOrDefault("VEGETATION_WIND", 0.0).floatValue()).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f).flip();
        this.windUniforms = encoder.transientMemory().uploadGpu(this.windBytes, (long)RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), 128);
    }

    public GpuTextureView weatherView() {
        return this.sceneCapture.weatherView();
    }

    public void handProjection(Matrix4fc projection) {
        this.frame.handProjection(projection);
    }

    public void projection(Matrix4fc projection) {
        this.frame.projection(projection);
    }

    public void environment(LevelRenderState state, ClientLevel level, float partialTick) {
        this.frame.environment(state, level, partialTick);
    }

    public PackGraph.Environment environment() {
        return this.graph.environment();
    }

    public int shadowQuality() {
        return this.graph.shadowQuality();
    }

    public int shadowDistance() {
        return this.graph.shadowDistance();
    }

    public RenderPipeline scenePipeline(RenderPipeline original) {
        return this.scenePrograms.replace(original, !this.graph.sceneTargets().isEmpty());
    }

    public RenderPipeline scenePipeline(RenderPipeline original, boolean attachments) {
        return this.scenePrograms.replace(original, attachments);
    }

    public RenderPipeline sceneFallback(RenderPipeline original, boolean attachments) {
        return this.scenePrograms.fallback(original, attachments);
    }

    public RenderPassDescriptor sceneAttachments(RenderPassDescriptor descriptor, RenderTarget main) {
        if (this.graph.sceneTargets().isEmpty() || descriptor.colorAttachments().size() != 1 || descriptor.colorAttachments().getFirst() == null) {
            return descriptor;
        }
        if (((RenderPassDescriptor.Attachment)descriptor.colorAttachments().getFirst()).textureView().texture() != main.getColorTexture()) {
            return descriptor;
        }
        ArrayList<RenderPassDescriptor.Attachment> attachments = new ArrayList<RenderPassDescriptor.Attachment>(descriptor.colorAttachments());
        for (String name : this.graph.sceneTargets()) {
            attachments.add(new RenderPassDescriptor.Attachment(this.image((String)name).attachment, Optional.empty()));
        }
        return new RenderPassDescriptor(descriptor.label(), attachments, descriptor.depthAttachment(), descriptor.renderArea());
    }

    public boolean hasSceneAttachments(List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> attachments) {
        return !this.graph.sceneTargets().isEmpty() && attachments.size() == this.graph.sceneTargets().size() + 1 && attachments.get(1) != null && attachments.get(1).textureView() == this.image((String)this.graph.sceneTargets().getFirst()).attachment;
    }

    public void bindSceneUniforms(RenderPass pass, RenderPipeline pipeline) {
        if (this.windUniforms != null && (ScenePrograms.isReplacement(pipeline) || pipeline.getShaderDefines().flags().contains("SULKAN_VEGETATION"))) {
            pass.setUniform("SulkanWind", this.windUniforms);
        }
        if (ScenePrograms.isReplacement(pipeline) && this.heldShadows != null) {
            this.heldShadows.bind(pass);
        }
        if (ScenePrograms.isReplacement(pipeline) && this.sceneUniforms != null) {
            pass.setUniform("SulkanFrame", this.sceneUniforms);
        }
        if (ScenePrograms.isReplacement(pipeline) && this.graph.shadowQuality() > 0) {
            ShadowService.bindTerrain(pass);
        }
        ScenePrograms.textures(pipeline).forEach((binding, asset) -> pass.setUniform(binding, GraphSceneCapture.isInput(asset) ? this.sceneCapture.view((String)asset) : this.customTextures.get((Object)asset).view, GraphSceneCapture.isInput(asset) ? this.sampler : this.textureSamplers.get(asset)));
    }

    private static void destroy(Map<String, Image[]> targets) {
        Set unique = Collections.newSetFromMap(new IdentityHashMap());
        unique.addAll(targets.values());
        unique.forEach(pair -> {
            for (Image image : pair) {
                if (image == null) continue;
                image.close();
            }
        });
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        if (this.scenePrograms != null) {
            this.scenePrograms.close();
        }
        if (this.buffers != null) {
            this.buffers.close();
        }
        if (this.sceneCapture != null) {
            this.sceneCapture.close();
        }
        if (this.heldShadows != null) {
            this.heldShadows.close();
        }
        this.computePipelines.values().forEach(ComputeProgram::close);
        this.computePipelines.clear();
        this.customTextures.values().forEach(Image::close);
        this.customTextures.clear();
        this.textureSamplers.values().forEach(UncheckedAutoCloseable::close);
        this.textureSamplers.clear();
        GraphRenderer.destroy(this.images);
        this.images.clear();
        this.sampler.close();
        if (this.linearSampler != null) {
            this.linearSampler.close();
        }
        this.ownedPipelines.forEach(GraphShaderSources::remove);
        this.ownedPipelines.clear();
    }

    static {
        WIND_START = System.nanoTime();
    }

    private record Image(GpuTexture texture, GpuTextureView view, GpuTextureView attachment) implements AutoCloseable
    {
        Image(GpuTexture texture, GpuTextureView view) {
            this(texture, view, view);
        }

        @Override
        public void close() {
            if (this.attachment != this.view) {
                this.attachment.close();
            }
            this.view.close();
            this.texture.close();
        }
    }
}
