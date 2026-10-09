/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.platform.NativeImage
 *  com.mojang.blaze3d.resource.RenderTargetDescriptor
 *  com.mojang.blaze3d.resource.RenderTargetDescriptor$TextureProperties
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.logging.LogUtils
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.buffers.GpuBuffer
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice$MappedView
 *  com.mojang.renderpearl.api.commands.CommandEncoder
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.commands.RenderPass$RenderArea
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor$Builder
 *  com.mojang.renderpearl.api.pipeline.ColorTargetState
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline$Snippet
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder$Vertex
 *  net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.Screenshot
 *  net.minecraft.client.renderer.RenderPipelines
 *  net.minecraft.client.renderer.state.level.CameraRenderState
 *  net.minecraft.client.server.IntegratedServer
 *  net.minecraft.commands.CommandSourceStack
 *  net.minecraft.commands.Commands
 *  net.minecraft.resources.Identifier
 *  net.minecraft.world.level.block.Blocks
 *  net.minecraft.world.level.block.state.BlockState
 *  net.minecraft.world.level.block.state.properties.BlockStateProperties
 *  net.minecraft.world.level.block.state.properties.Property
 *  net.minecraft.world.phys.Vec3
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Vector4f
 *  org.joml.Vector4fc
 *  org.lwjgl.system.MemoryUtil
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.sulkan.shaders.graph.GraphRenderer;
import com.sulkan.shaders.graph.MaterialChunkVertex;
import com.sulkan.shaders.graph.MaterialContext;
import com.sulkan.shaders.graph.MaterialTable;
import com.sulkan.shaders.graph.NativeEnvironmentSmoke;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.graph.NativeShadowSmoke;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.graph.PackSwitchSmoke;
import com.sulkan.shaders.graph.WaterReflectionSmoke;
import com.sulkan.shaders.runtime.ShaderRuntime;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.List;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryUtil;

public final class GraphGpuSmoke {
    private static int step;
    private static boolean pending;
    private static boolean worldSetup;
    private static boolean worldReload;
    private static GraphRenderer renderer;
    private static RenderTarget target;
    private static GpuBuffer sceneVertices;
    private static RenderPipeline scene;
    private static final CameraRenderState CAMERA;

    private GraphGpuSmoke() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void tick(Minecraft client) {
        if (Boolean.getBoolean("sulkan.reflectionSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment()) {
            WaterReflectionSmoke.tick(client);
            return;
        }
        if (Boolean.getBoolean("sulkan.environmentSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment()) {
            NativeEnvironmentSmoke.tick(client);
            return;
        }
        if (Boolean.getBoolean("sulkan.shadowSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment()) {
            NativeShadowSmoke.tick(client);
            return;
        }
        if (Boolean.getBoolean("sulkan.switchSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment()) {
            PackSwitchSmoke.tick(client);
            return;
        }
        if (Boolean.getBoolean("sulkan.worldSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment() && !pending) {
            if (!worldSetup && NativePackRuntime.renderedFrames() >= 40L) {
                worldSetup = true;
                GraphGpuSmoke.setupDemoScene(client);
            }
            if (!worldReload && Boolean.getBoolean("sulkan.worldSmokeReload") && NativePackRuntime.renderedFrames() >= 160L) {
                worldReload = true;
                ShaderRuntime.applyConfig(client, ShaderRuntime.config(), true).whenComplete((ignored, error) -> {
                    if (error != null) {
                        LogUtils.getLogger().error("SULKAN_WORLD_SMOKE_FAIL reload", error);
                        pending = true;
                        client.stop();
                    } else {
                        LogUtils.getLogger().info("SULKAN_WORLD_RELOAD_PASS");
                    }
                });
                return;
            }
            if (NativePackRuntime.failure() != null) {
                LogUtils.getLogger().error("SULKAN_WORLD_SMOKE_FAIL {}", (Object)NativePackRuntime.failure());
                pending = true;
                client.stop();
            } else if (NativePackRuntime.renderedFrames() >= (long)Integer.getInteger("sulkan.worldSmokeFrames", 120).intValue()) {
                pending = true;
                String screenshot = System.getProperty("sulkan.worldSmokeImage");
                if (screenshot == null) {
                    GraphGpuSmoke.finishWorldSmoke(client);
                } else {
                    Screenshot.takeScreenshot((RenderTarget)client.gameRenderer.mainRenderTarget(), image -> {
                        try (NativeImage twrVar0$ = image;){
                            Path path = Path.of(screenshot, new String[0]).toAbsolutePath();
                            Files.createDirectories(path.getParent(), new FileAttribute[0]);
                            image.writeToFile(path);
                            GraphGpuSmoke.finishWorldSmoke(client);
                        }
                        catch (Exception failure) {
                            LogUtils.getLogger().error("SULKAN_WORLD_SMOKE_FAIL screenshot", (Throwable)failure);
                            client.stop();
                        }
                    });
                }
            }
            return;
        }
        String source = System.getProperty("sulkan.graphSmoke");
        if (source == null || !FabricLoader.getInstance().isDevelopmentEnvironment() || client.gui.overlay() != null || pending) {
            return;
        }
        try {
            if (step == 0 || step == 2) {
                if (step == 0) {
                    GraphGpuSmoke.checkMaterialEncoding();
                }
                if (target != null) {
                    target.destroyBuffers();
                }
                int size = step == 0 ? 16 : 32;
                RenderTargetDescriptor descriptor = new RenderTargetDescriptor(size, size, new RenderTargetDescriptor.TextureProperties((Vector4fc)new Vector4f(0.0f), GpuFormat.RGBA8_UNORM), RenderTargetDescriptor.TextureProperties.DEFAULT_DEPTH);
                target = descriptor.allocate();
                descriptor.prepare(target);
                if (renderer == null) {
                    PackFiles files = PackFiles.read(Path.of(source, new String[0]));
                    renderer = new GraphRenderer(PackGraph.parse(files.text("sulkan.json")), files, target);
                    scene = RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{RenderPipelines.POST_PROCESSING_SNIPPET}).withColorTargetState(ColorTargetState.DEFAULT).withVertexBinding(0, new MaterialChunkVertex(renderer.materials()).getVertexFormat()).withLocation(Identifier.fromNamespaceAndPath((String)"sulkan_smoke", (String)"scene")).withVertexShader("unused").withFragmentShader("unused").build();
                    NativePackRuntime.activate(renderer, "__gpu_conformance__");
                }
                GraphGpuSmoke.CAMERA.pos = Vec3.ZERO;
                GraphGpuSmoke.CAMERA.projectionMatrix = new Matrix4f();
            }
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.clearColorAndDepthTextures(target.getColorTexture(), (Vector4fc)new Vector4f(0.25f, 0.5f, 0.75f, 1.0f), target.getDepthTexture(), 1.0);
            GraphGpuSmoke.CAMERA.pos = new Vec3((double)(step & 1), 0.0, 0.0);
            renderer.beginScene(target, CAMERA, (Matrix4fc)new Matrix4f(), GraphGpuSmoke.class);
            if (step < 4 && (step & 1) == 0) {
                encoder.clearDepthTexture(target.getDepthTexture(), 0.25);
                renderer.captureTerrain(target);
                encoder.clearColorAndDepthTextures(target.getColorTexture(), (Vector4fc)new Vector4f(1.0f, 0.0f, 0.0f, 1.0f), target.getDepthTexture(), 1.0);
                renderer.captureTerrain(target);
            }
            if (step < 4) {
                RenderPassDescriptor.Builder sceneDescriptor = RenderPassDescriptor.builder(() -> "Native scene conformance").withColorAttachment(target.getColorTextureView()).withRenderArea(new RenderPass.RenderArea(0, 0, GraphGpuSmoke.target.width, GraphGpuSmoke.target.height));
                RenderPassDescriptor scenePass = renderer.sceneAttachments(sceneDescriptor.build(), target);
                NativePackRuntime.scope(true);
                try (RenderPass pass = encoder.createRenderPass(scenePass);){
                    pass.setPipeline(RenderSystem.getCompiledPipeline((RenderPipeline)renderer.scenePipeline(scene)));
                    RenderSystem.bindDefaultUniforms((RenderPass)pass);
                    pass.setVertexBuffer(0, sceneVertices.slice());
                    pass.draw(3, 1, 0, 0);
                }
                finally {
                    NativePackRuntime.scope(false);
                }
                encoder.clearColorTexture(target.getColorTexture(), (Vector4fc)new Vector4f(1.0f, 0.0f, 0.0f, 1.0f));
            }
            encoder.clearDepthTexture(target.getDepthTexture(), 0.375);
            renderer.captureWorldDepth(target);
            encoder.clearDepthTexture(target.getDepthTexture(), 0.0);
            renderer.render(target, CAMERA, (Matrix4fc)new Matrix4f(), GraphGpuSmoke.class);
            GpuBuffer readback = RenderSystem.getDevice().createBuffer(() -> "Graph smoke readback", 9, (long)(GraphGpuSmoke.target.width * GraphGpuSmoke.target.height) * 4L);
            pending = true;
            encoder.copyTextureToBuffer(target.getColorTexture(), readback, 0L, () -> {
                try (GpuBufferSlice.MappedView mapped = readback.map(true, false);){
                    ByteBuffer bytes = mapped.data();
                    int[] expected = new int[]{64, 128, 191, 255};
                    for (int pixel = 0; pixel < bytes.remaining() / 4; ++pixel) {
                        for (int channel = 0; channel < 4; ++channel) {
                            int actual = Byte.toUnsignedInt(bytes.get(pixel * 4 + channel));
                            if (Math.abs(actual - expected[channel]) <= 2) continue;
                            throw new IllegalStateException("RGBA=" + String.valueOf(List.of(Integer.valueOf(Byte.toUnsignedInt(bytes.get(pixel * 4))), Integer.valueOf(Byte.toUnsignedInt(bytes.get(pixel * 4 + 1))), Integer.valueOf(Byte.toUnsignedInt(bytes.get(pixel * 4 + 2))), Integer.valueOf(Byte.toUnsignedInt(bytes.get(pixel * 4 + 3))))) + " Pixel " + pixel + " channel " + channel + " expected " + expected[channel] + " got " + actual);
                        }
                    }
                    LogUtils.getLogger().info("SULKAN_GRAPH_SMOKE_PASS frame={} extent={}", (Object)step, (Object)GraphGpuSmoke.target.width);
                    ++step;
                }
                catch (Exception failure) {
                    LogUtils.getLogger().error("SULKAN_GRAPH_SMOKE_FAIL", (Throwable)failure);
                    step = 6;
                }
                finally {
                    readback.close();
                    pending = false;
                }
                if (step >= 6) {
                    renderer.close();
                    sceneVertices.close();
                    target.destroyBuffers();
                    client.stop();
                    pending = true;
                }
            }, 0);
            encoder.submit();
        }
        catch (Exception failure) {
            LogUtils.getLogger().error("SULKAN_GRAPH_SMOKE_FAIL", (Throwable)failure);
            pending = true;
            client.stop();
        }
    }

    private static void finishWorldSmoke(Minecraft client) {
        LogUtils.getLogger().info("SULKAN_WORLD_SMOKE_PASS frames={} terrainCaptures={} scenePipelines={}", new Object[]{NativePackRuntime.renderedFrames(), NativePackRuntime.terrainCaptures(), NativePackRuntime.sceneReplacementCount()});
        client.stop();
    }

    private static void setupDemoScene(Minecraft client) {
        String preset = System.getProperty("sulkan.demoScene");
        if (preset == null) {
            return;
        }
        IntegratedServer server = client.getSingleplayerServer();
        if (server == null || !server.getWorldData().getLevelName().equals("Sulkan QA")) {
            LogUtils.getLogger().error("SULKAN_WORLD_SMOKE_FAIL demo setup requires Sulkan QA world");
            pending = true;
            client.stop();
            return;
        }
        server.execute(() -> {
            Commands commands = server.getCommands();
            CommandSourceStack source = server.createCommandSourceStack();
            commands.performPrefixedCommand(source, "weather clear");
            commands.performPrefixedCommand(source, "time set " + (preset.equals("night") ? "18000" : "6000"));
            commands.performPrefixedCommand(source, "gamemode spectator @a");
            if (preset.equals("land")) {
                commands.performPrefixedCommand(source, "execute as @a at @s run tp @s ~ ~6 ~ ~180 15");
            }
            if (preset.equals("underwater")) {
                commands.performPrefixedCommand(source, "execute as @a at @s run tp @s ^ ^-3 ^20");
            }
        });
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void checkMaterialEncoding() {
        MaterialTable table = MaterialTable.compile(Map.of("minecraft:stone", 123, "minecraft:grass_block", 4, "minecraft:grass_block[snowy=true]", 5));
        if (table.id((BlockState)Blocks.GRASS_BLOCK.defaultBlockState().setValue((Property)BlockStateProperties.SNOWY, (Comparable)Boolean.valueOf(true))) != 5) {
            throw new IllegalStateException("Material state selector was not applied");
        }
        ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();
        for (int i = 0; i < 4; ++i) {
            vertices[i].x = i;
            vertices[i].y = i + 1;
            vertices[i].z = i + 2;
            vertices[i].color = -8359872 + i;
            vertices[i].ao = 1.0f;
            vertices[i].u = (float)i * 0.1f;
            vertices[i].v = (float)i * 0.2f;
            vertices[i].light = 0xF000F0;
        }
        long compact = MemoryUtil.nmemCalloc((long)1L, (long)80L);
        long extended = MemoryUtil.nmemCalloc((long)1L, (long)104L);
        try {
            new CompactChunkVertex().getEncoder().write(compact, 3, vertices, 7);
            MaterialContext.enter(Blocks.STONE.defaultBlockState());
            MemoryUtil.memPutLong((long)(extended + 96L), (long)81985529216486895L);
            if (new MaterialChunkVertex(table).getEncoder().write(extended, 3, vertices, 7) != extended + 96L) {
                throw new IllegalStateException("Incorrect material vertex stride");
            }
            for (int vertex = 0; vertex < 4; ++vertex) {
                for (int word = 0; word < 5; ++word) {
                    if (MemoryUtil.memGetInt((long)(compact + (long)vertex * 20L + (long)word * 4L)) == MemoryUtil.memGetInt((long)(extended + (long)vertex * 24L + (long)word * 4L))) continue;
                    throw new IllegalStateException("Material encoding corrupted compact attributes");
                }
                if (MemoryUtil.memGetInt((long)(extended + (long)vertex * 24L + 20L)) == 123) continue;
                throw new IllegalStateException("Incorrect encoded material ID");
            }
            if (MemoryUtil.memGetLong((long)(extended + 96L)) != 81985529216486895L) {
                throw new IllegalStateException("Material encoding exceeded allocated vertices");
            }
            sceneVertices = RenderSystem.getDevice().createBuffer(() -> "Material conformance vertices", 32, MemoryUtil.memByteBuffer((long)extended, (int)96));
            LogUtils.getLogger().info("SULKAN_MATERIAL_ENCODING_PASS");
        }
        finally {
            MaterialContext.leave();
            MemoryUtil.nmemFree((long)compact);
            MemoryUtil.nmemFree((long)extended);
        }
    }

    static {
        CAMERA = new CameraRenderState();
    }
}

