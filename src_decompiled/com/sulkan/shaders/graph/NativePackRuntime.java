/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.GsonBuilder
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.logging.LogUtils
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor$Attachment
 *  com.mojang.renderpearl.api.pipeline.RenderPipeline
 *  com.mojang.renderpearl.api.textures.GpuTextureView
 *  net.fabricmc.loader.api.FabricLoader
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.renderer.state.level.CameraRenderState
 *  net.minecraft.client.renderer.state.level.LevelRenderState
 *  net.minecraft.world.level.Level
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Vector4fc
 */
package com.sulkan.shaders.graph;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.sulkan.shaders.config.ShaderConfig;
import com.sulkan.shaders.graph.GraphFrame;
import com.sulkan.shaders.graph.GraphRenderer;
import com.sulkan.shaders.graph.MaterialTable;
import com.sulkan.shaders.graph.NativeEnvironmentSmoke;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.graph.ScenePrograms;
import com.sulkan.shaders.graph.SceneRenderPass;
import com.sulkan.shaders.pack.ShaderPackScanner;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.render.shadow.HeldLightShadowRenderer;
import com.sulkan.shaders.runtime.BackendStatus;
import com.sulkan.shaders.runtime.ShaderRuntime;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4fc;

public final class NativePackRuntime {
    private static GraphRenderer active;
    private static String activeId;
    private static String failure;
    private static boolean sceneScope;
    private static Exception sceneFailure;
    private static CameraRenderState camera;
    private static Matrix4fc view;
    private static Matrix4fc worldProjection;
    private static boolean geometryRebuildPending;

    public static void captureHandProjection(Matrix4fc projection) {
        if (sceneScope && active != null) {
            active.handProjection(projection);
        }
    }

    public static void captureWorldProjection(Matrix4fc projection) {
        worldProjection = new Matrix4f(projection);
    }

    private NativePackRuntime() {
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public static boolean isNative(Path path) {
        try {
            if (Files.isDirectory(path, new LinkOption[0])) {
                try (Stream<Path> files = Files.walk(path, 2, new FileVisitOption[0]);){
                    boolean bl = files.anyMatch(p -> p.getFileName().toString().equals("sulkan.json") && Files.isRegularFile(p, new LinkOption[0]));
                    return bl;
                }
            }
            try (ZipFile zip = new ZipFile(path.toFile());){
                boolean bl = zip.stream().anyMatch(e -> !e.isDirectory() && (e.getName().equals("sulkan.json") || e.getName().matches("[^/]+/sulkan\\.json")));
                return bl;
            }
        }
        catch (IOException ignored) {
            return false;
        }
    }

    public static boolean selected(ShaderConfig config) {
        return "__builtin__".equals(config.selectedPackId()) || config.selectedPackId() != null && PackFiles.safe(config.selectedPackId()) && !config.selectedPackId().contains("/") && !"__builtin__".equals(config.selectedPackId()) && NativePackRuntime.isNative(ShaderPackScanner.shaderPackDirectory().resolve(config.selectedPackId()));
    }

    private static PackFiles packFiles(String id) throws IOException {
        return "__builtin__".equals(id) ? PackFiles.bundled() : PackFiles.read(ShaderPackScanner.shaderPackDirectory().resolve(id));
    }

    public static GraphRenderer prepare(ShaderConfig config) throws IOException {
        if (!config.enabled() || !BackendStatus.vulkanActive()) {
            return null;
        }
        if (!NativePackRuntime.selected(config)) {
            throw new IOException("This pack is not a native Sulkan shader pack. Select Sulkan Realistic or a pack with sulkan.json.");
        }
        PackFiles files = NativePackRuntime.packFiles(config.selectedPackId());
        PackGraph graph = NativePackRuntime.loadOptions(PackGraph.parse(files.text("sulkan.json")), config.selectedPackId());
        return new GraphRenderer(graph, files, Minecraft.getInstance().gameRenderer.mainRenderTarget());
    }

    public static PackGraph settings(String id) throws IOException {
        PackFiles files = NativePackRuntime.packFiles(id);
        return NativePackRuntime.loadOptions(PackGraph.parse(files.text("sulkan.json")), id);
    }

    private static Path optionFile(String id) {
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(id.getBytes(StandardCharsets.UTF_8)));
            return FabricLoader.getInstance().getConfigDir().resolve("sulkan-packs").resolve(hash + ".json");
        }
        catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError((Object)impossible);
        }
    }

    private static PackGraph loadOptions(PackGraph graph, String id) throws IOException {
        Path path = NativePackRuntime.optionFile(id);
        if (!Files.isRegularFile(path, new LinkOption[0])) {
            return graph;
        }
        try {
            JsonObject json = JsonParser.parseString((String)Files.readString(path)).getAsJsonObject();
            TreeMap<String, Double> values = new TreeMap<String, Double>();
            json.entrySet().forEach(e -> {
                PackGraph.Option definition = graph.optionDefinitions().get(e.getKey());
                double value = ((JsonElement)e.getValue()).getAsDouble();
                if (definition != null && definition.values().contains(value)) {
                    values.put((String)e.getKey(), value);
                }
            });
            return graph.withOptions(values);
        }
        catch (RuntimeException malformed) {
            throw new IOException("Invalid saved pack options: " + String.valueOf(path), malformed);
        }
    }

    public static void applyOptions(String id, Map<String, Double> values) throws IOException {
        PackFiles files = NativePackRuntime.packFiles(id);
        PackGraph graph = PackGraph.parse(files.text("sulkan.json")).withOptions(values);
        ShaderConfig config = ShaderRuntime.config();
        GraphRenderer candidate = config.enabled() && BackendStatus.vulkanActive() && id.equals(config.selectedPackId()) ? new GraphRenderer(graph, files, Minecraft.getInstance().gameRenderer.mainRenderTarget()) : null;
        Path destination = NativePackRuntime.optionFile(id);
        Path temporary = destination.resolveSibling(String.valueOf(destination.getFileName()) + ".tmp");
        try {
            Files.createDirectories(destination.getParent(), new FileAttribute[0]);
            Files.writeString(temporary, (CharSequence)new GsonBuilder().setPrettyPrinting().create().toJson(graph.options()), new OpenOption[0]);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (IOException failure) {
            if (candidate != null) {
                candidate.close();
            }
            throw failure;
        }
        if (candidate != null) {
            NativePackRuntime.activate(candidate, id);
        }
    }

    public static void activate(GraphRenderer next, String id) {
        sceneFailure = null;
        GraphRenderer old = active;
        active = next;
        activeId = next == null ? null : id;
        failure = null;
        if (old != null && old.materials().enabled() || next != null && next.materials().enabled()) {
            NativePackRuntime.rebuildGeometry();
        }
        if (old != null) {
            RenderSystem.queueFencedTask(old::close);
        }
    }

    public static boolean render(ShaderConfig config, CameraRenderState camera, Matrix4fc view) {
        if (!(config.enabled() && BackendStatus.vulkanActive() && active != null && config.selectedPackId().equals(activeId))) {
            return false;
        }
        try {
            active.render(Minecraft.getInstance().gameRenderer.mainRenderTarget(), camera, view, Minecraft.getInstance().level);
        }
        catch (Exception problem) {
            NativePackRuntime.pause(problem);
        }
        return true;
    }

    public static HeldLightShadowRenderer heldShadows() {
        return NativePackRuntime.shadowFrameReady() && active != null ? active.heldShadows() : null;
    }

    public static boolean usesNativeTransparency() {
        return active != null && !ShaderRuntime.resourceReloading();
    }

    public static void scope(boolean enabled) {
        sceneScope = enabled;
    }

    public static void beginScene(CameraRenderState currentCamera, Matrix4fc currentView, LevelRenderState state, float partialTick) {
        if (Boolean.getBoolean("sulkan.environmentSmoke") && FabricLoader.getInstance().isDevelopmentEnvironment()) {
            NativeEnvironmentSmoke.observe(state);
        }
        if (geometryRebuildPending || !GraphFrame.cameraReady(currentCamera, currentView)) {
            sceneScope = false;
            camera = null;
            view = null;
            if (active != null) {
                active.invalidateHistory();
            }
            return;
        }
        camera = currentCamera;
        Matrix4f matrix4f = view = currentView == null ? null : new Matrix4f(currentView);
        if (active != null) {
            try {
                active.projection(worldProjection);
                active.environment(state, Minecraft.getInstance().level, partialTick);
                active.beginScene(Minecraft.getInstance().gameRenderer.mainRenderTarget(), camera, view, Minecraft.getInstance().level);
            }
            catch (Exception problem) {
                NativePackRuntime.pause(problem);
            }
        }
    }

    public static void finishScene() {
        boolean ready = sceneScope && camera != null;
        sceneScope = false;
        if (sceneFailure != null) {
            Exception problem = sceneFailure;
            sceneFailure = null;
            NativePackRuntime.pause(problem);
        } else if (ready && !ShaderRuntime.resourceReloading()) {
            NativePackRuntime.render(ShaderRuntime.config(), camera, view);
        }
        camera = null;
        view = null;
    }

    public static RenderPassDescriptor sceneAttachments(RenderPassDescriptor descriptor) {
        if (DirectionalShadowRenderer.isRenderingShadowMap() || !sceneScope || active == null || ShaderRuntime.resourceReloading()) {
            return descriptor;
        }
        return active.sceneAttachments(descriptor, Minecraft.getInstance().gameRenderer.mainRenderTarget());
    }

    public static RenderPipeline scenePipeline(RenderPipeline base, List<RenderPassDescriptor.Attachment<Optional<Vector4fc>>> attachments) {
        if (DirectionalShadowRenderer.isRenderingShadowMap() || !sceneScope || active == null || ShaderRuntime.resourceReloading()) {
            return base;
        }
        boolean targets = active.hasSceneAttachments(attachments);
        if (sceneFailure != null) {
            return active.sceneFallback(base, targets);
        }
        try {
            RenderPipeline replacement = active.scenePipeline(base, targets);
            if (ScenePrograms.isReplacement(replacement) && active.shadowQuality() > 0 && !DirectionalShadowRenderer.get().resourcesReady()) {
                throw new IllegalStateException("Shadow producer did not run before native terrain");
            }
            return replacement;
        }
        catch (Exception problem) {
            sceneFailure = problem;
            return active.sceneFallback(base, targets);
        }
    }

    private static void pause(Exception problem) {
        failure = "Shader pack paused: " + problem.getMessage();
        LogUtils.getLogger().error(failure, (Throwable)problem);
        GraphRenderer old = active;
        active = null;
        activeId = null;
        if (old != null && old.materials().enabled()) {
            NativePackRuntime.rebuildGeometry();
        }
        if (old != null) {
            RenderSystem.queueFencedTask(old::close);
        }
    }

    public static void bindSceneUniforms(RenderPass pass, RenderPipeline pipeline) {
        if (sceneScope && active != null) {
            active.bindSceneUniforms(pass, pipeline);
        }
    }

    public static GpuTextureView weatherView() {
        return sceneScope && camera != null && active != null && sceneFailure == null && !ShaderRuntime.resourceReloading() ? active.weatherView() : null;
    }

    public static void captureTerrain() {
        if (!sceneScope || camera == null || active == null || sceneFailure != null || ShaderRuntime.resourceReloading()) {
            return;
        }
        try {
            SceneRenderPass.outside(() -> active.captureTerrain(Minecraft.getInstance().gameRenderer.mainRenderTarget()));
        }
        catch (Exception problem) {
            sceneFailure = problem;
        }
    }

    public static void captureTranslucentDepth() {
        if (!sceneScope || camera == null || active == null || sceneFailure != null || ShaderRuntime.resourceReloading()) {
            return;
        }
        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (target != null) {
            try {
                SceneRenderPass.outside(() -> active.captureWorldDepth(target));
            }
            catch (Exception problem) {
                sceneFailure = problem;
            }
        }
    }

    public static long terrainCaptures() {
        return active == null ? 0L : active.terrainCaptures();
    }

    public static void captureWorldDepth() {
        if (!sceneScope || camera == null || active == null || sceneFailure != null || ShaderRuntime.resourceReloading()) {
            return;
        }
        try {
            active.captureWorldDepth(Minecraft.getInstance().gameRenderer.mainRenderTarget());
        }
        catch (Exception problem) {
            sceneFailure = problem;
        }
    }

    public static void failScene(Exception problem) {
        sceneFailure = problem;
    }

    public static String failure() {
        return failure;
    }

    public static long renderedFrames() {
        return active == null ? 0L : active.renderedFrames();
    }

    public static long sceneReplacementCount() {
        return active == null ? 0L : active.sceneReplacementCount();
    }

    public static boolean replacesEnvironment(boolean clouds) {
        Minecraft client = Minecraft.getInstance();
        return active != null && NativePackRuntime.shadowFrameReady() && !ShaderRuntime.resourceReloading() && client.level != null && client.level.dimension().equals(Level.OVERWORLD) && (clouds ? active.environment().clouds() : active.environment().sky());
    }

    public static int shadowQuality() {
        return active == null ? 0 : active.shadowQuality();
    }

    public static int shadowDistance() {
        return active == null ? 128 : active.shadowDistance();
    }

    public static boolean shadowFrameReady() {
        return sceneScope && camera != null && !geometryRebuildPending && sceneFailure == null;
    }

    public static MaterialTable materials() {
        return active == null ? null : active.materials();
    }

    private static void rebuildGeometry() {
        NativePackRuntime.requestGeometryRebuild();
    }

    public static void requestGeometryRebuild() {
        geometryRebuildPending = true;
    }

    public static void flushGeometryRebuild() {
        if (!geometryRebuildPending || ShaderRuntime.resourceReloading()) {
            return;
        }
        geometryRebuildPending = false;
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            RenderSystem.getDevice().createCommandEncoder().submit();
            client.levelRenderer.invalidateCompiledGeometry(client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
        }
    }

    public static void close() {
        if (active != null) {
            active.close();
            active = null;
        }
        activeId = null;
    }
}

