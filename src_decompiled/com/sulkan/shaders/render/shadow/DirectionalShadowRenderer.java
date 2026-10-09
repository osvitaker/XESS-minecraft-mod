/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.resource.RenderTargetDescriptor
 *  com.mojang.blaze3d.resource.RenderTargetDescriptor$TextureProperties
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice
 *  com.mojang.renderpearl.api.commands.CommandEncoder
 *  com.mojang.renderpearl.api.device.DeviceLimits
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.renderer.state.level.LevelRenderState
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 *  org.joml.Vector4f
 *  org.joml.Vector4fc
 */
package com.sulkan.shaders.render.shadow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.sulkan.shaders.config.ShaderQualityPreset;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.render.shadow.ShadowService;
import com.sulkan.shaders.render.shadow.SodiumShadowTerrainRenderer;
import com.sulkan.shaders.render.sky.CustomCelestials;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class DirectionalShadowRenderer {
    private static final int CASCADE_COUNT = 4;
    private static final int ENTITY_CASCADE_COUNT = 1;
    private static final int ENTITY_TARGET_COUNT = 2;
    private static final float CELESTIAL_FADE_START = 0.02f;
    private static final float CELESTIAL_FADE_END = 0.2f;
    private static final float SHADOW_STRENGTH = 0.92f;
    private static final int[] CASCADE_UPDATE_INTERVALS = new int[]{3, 8, 16, 32};
    private static final int[] ENTITY_UPDATE_INTERVALS = new int[]{1, 1, 1, 1};
    private static final double[] CASCADE_MOVEMENT_LIMITS = new double[]{1.5, 4.0, 12.0, 24.0};
    private static final int CASCADE_UBO_BYTES = 144;
    private static final int SHADOW_DATA_BYTES = 416;
    private static final Vector4f CLEAR = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
    private static final ThreadLocal<Integer> ACTIVE_CASCADE = ThreadLocal.withInitial(() -> -1);
    private static final ThreadLocal<Boolean> ACTIVE_ENTITY_PASS = ThreadLocal.withInitial(() -> false);
    private static DirectionalShadowRenderer instance;
    private static RenderTarget localTarget;
    private static GpuBufferSlice localUniforms;
    private final RenderTarget[] targets = new RenderTarget[4];
    private final RenderTarget[] entityTargets = new RenderTarget[4];
    private final Matrix4f[] cascadeMatrices = new Matrix4f[4];
    private final Matrix4f[] renderedCascadeMatrices = new Matrix4f[4];
    private final Vector3f[] frustumCorners = new Vector3f[8];
    private final Vector3f[] renderedLightDirections = new Vector3f[4];
    private final Vector3f[] renderedCameraForwards = new Vector3f[4];
    private final float[] cascadeEnds = new float[4];
    private final float[] cascadeTexelWorldSizes = new float[4];
    private final float[] cascadeDepthRanges = new float[4];
    private final int[] targetSizes = new int[4];
    private final int[] entityTargetSizes = new int[4];
    private final boolean[] cascadeUpdates = new boolean[4];
    private final boolean[] cascadeInitialized = new boolean[4];
    private final boolean[] entityCascadeUpdates = new boolean[4];
    private final boolean[] entityCascadeInitialized = new boolean[4];
    private final double[] renderedCameraX = new double[4];
    private final double[] renderedCameraY = new double[4];
    private final double[] renderedCameraZ = new double[4];
    private final long[] renderedFrameSerial = new long[4];
    private final long[] renderedTerrainRevision = new long[4];
    private final long[] renderedEntityFrameSerial = new long[4];
    private final ByteBuffer cascadeUpload = ByteBuffer.allocateDirect(144).order(ByteOrder.nativeOrder());
    private final ByteBuffer shadowUpload = ByteBuffer.allocateDirect(416).order(ByteOrder.nativeOrder());
    private GpuBufferSlice cascadeSlice;
    private GpuBufferSlice shadowDataSlice;
    private int activeCascadeCount;
    private final Vector3f lightDirection = new Vector3f(0.0f, -1.0f, 0.0f);
    private final Vector3f sunDirection = new Vector3f();
    private final Vector3f moonDirection = new Vector3f();
    private final Vector3f cameraForward = new Vector3f(0.0f, 0.0f, -1.0f);
    private final Matrix4f inverseViewRotation = new Matrix4f();
    private long frameSerial;
    private float celestialShadowFade = 1.0f;
    private float lastCoverage = -1.0f;
    private int lastActiveCascadeCount = -1;
    private double cameraX;
    private double cameraY;
    private double cameraZ;

    public static void beginLocal(RenderTarget target, GpuBufferSlice uniforms) {
        ACTIVE_CASCADE.set(0);
        localTarget = target;
        localUniforms = uniforms;
    }

    private DirectionalShadowRenderer() {
        int i;
        for (i = 0; i < 4; ++i) {
            this.cascadeMatrices[i] = new Matrix4f();
            this.renderedCascadeMatrices[i] = new Matrix4f();
            this.renderedLightDirections[i] = new Vector3f();
            this.renderedCameraForwards[i] = new Vector3f();
        }
        for (i = 0; i < this.frustumCorners.length; ++i) {
            this.frustumCorners[i] = new Vector3f();
        }
    }

    public static DirectionalShadowRenderer get() {
        if (instance == null) {
            instance = new DirectionalShadowRenderer();
        }
        return instance;
    }

    public static boolean isRenderingShadowMap() {
        return ACTIVE_CASCADE.get() >= 0;
    }

    public static int activeCascade() {
        return ACTIVE_CASCADE.get();
    }

    public static void beginCascade(int cascade) {
        ACTIVE_CASCADE.set(cascade);
        ACTIVE_ENTITY_PASS.set(false);
    }

    public static void beginEntityCascade(int cascade) {
        ACTIVE_CASCADE.set(cascade);
        ACTIVE_ENTITY_PASS.set(true);
    }

    public static void endCascade() {
        ACTIVE_CASCADE.set(-1);
        localTarget = null;
        localUniforms = null;
        ACTIVE_ENTITY_PASS.set(false);
    }

    public void prepare(LevelRenderState levelRenderState) {
        ShaderQualityPreset quality = ShadowService.quality();
        if (!quality.enabled() || levelRenderState == null || levelRenderState.cameraRenderState == null) {
            this.activeCascadeCount = 0;
            return;
        }
        int nextActiveCascadeCount = switch (quality) {
            default -> throw new MatchException(null, null);
            case ShaderQualityPreset.LOW -> 1;
            case ShaderQualityPreset.MEDIUM -> 3;
            case ShaderQualityPreset.HIGH, ShaderQualityPreset.ULTRA -> 4;
            case ShaderQualityPreset.OFF -> 0;
        };
        DeviceLimits limits = RenderSystem.getDevice().getDeviceInfo().limits();
        int maxShadowSize = Math.min(limits.maxTextureSizeForFormat(GpuFormat.R8_UNORM), limits.maxTextureSizeForFormat(GpuFormat.D32_FLOAT));
        boolean resourcesChanged = this.ensureResources(DirectionalShadowRenderer.targetSizes(quality, maxShadowSize), quality, maxShadowSize);
        this.activeCascadeCount = nextActiveCascadeCount;
        ++this.frameSerial;
        if (levelRenderState.skyRenderState != null) {
            CustomCelestials.setCelestialDirection(levelRenderState.skyRenderState.sunAngle, this.sunDirection);
            CustomCelestials.setCelestialDirection(levelRenderState.skyRenderState.moonAngle, this.moonDirection);
            this.celestialShadowFade = DirectionalShadowRenderer.smoothstep(0.02f, 0.2f, Math.abs(this.sunDirection.y - this.moonDirection.y));
            this.lightDirection.set((Vector3fc)(this.sunDirection.y >= this.moonDirection.y ? this.sunDirection : this.moonDirection));
            if (this.lightDirection.y < 0.08f) {
                this.lightDirection.y = 0.08f;
            }
            this.lightDirection.normalize();
        } else {
            this.lightDirection.set(-0.35f, 0.82f, -0.44f).normalize();
            this.celestialShadowFade = 1.0f;
        }
        if (levelRenderState.cameraRenderState.viewRotationMatrix != null) {
            this.inverseViewRotation.set((Matrix4fc)levelRenderState.cameraRenderState.viewRotationMatrix).invert();
            this.cameraForward.set(0.0f, 0.0f, -1.0f);
            this.inverseViewRotation.transformDirection(this.cameraForward).normalize();
        } else {
            this.inverseViewRotation.identity();
            this.cameraForward.set(0.0f, 0.0f, -1.0f);
        }
        if (levelRenderState.cameraRenderState.pos != null) {
            this.cameraX = levelRenderState.cameraRenderState.pos.x;
            this.cameraY = levelRenderState.cameraRenderState.pos.y;
            this.cameraZ = levelRenderState.cameraRenderState.pos.z;
        } else {
            this.cameraX = 0.0;
            this.cameraY = 0.0;
            this.cameraZ = 0.0;
        }
        float coverage = Math.min(ShadowService.distance(), Math.max(64.0f, (float)Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0f));
        boolean layoutChanged = resourcesChanged || this.lastActiveCascadeCount != this.activeCascadeCount || Math.abs(this.lastCoverage - coverage) > 0.5f;
        this.lastActiveCascadeCount = this.activeCascadeCount;
        this.lastCoverage = coverage;
        float[] splits = DirectionalShadowRenderer.splitDistances(coverage, this.activeCascadeCount);
        Matrix4f inverseProjection = new Matrix4f((Matrix4fc)levelRenderState.cameraRenderState.projectionMatrix).invert();
        for (int i = 0; i < 4; ++i) {
            float end;
            float f = end = i < this.activeCascadeCount ? splits[i] : 0.0f;
            if (i < this.activeCascadeCount) {
                boolean entityUpdate;
                boolean update;
                this.cascadeUpdates[i] = update = this.shouldUpdateCascade(i, layoutChanged);
                if (update) {
                    float start = i == 0 ? 0.5f : splits[i - 1] * 0.82f;
                    this.cascadeEnds[i] = end;
                    this.fitCascadeMatrix(i, inverseProjection, start, end, this.renderedCascadeMatrices[i]);
                    this.renderedCameraX[i] = this.cameraX;
                    this.renderedCameraY[i] = this.cameraY;
                    this.renderedCameraZ[i] = this.cameraZ;
                    this.renderedFrameSerial[i] = this.frameSerial;
                    this.renderedTerrainRevision[i] = SodiumShadowTerrainRenderer.terrainRevision();
                    this.renderedCameraForwards[i].set((Vector3fc)this.cameraForward);
                    this.cascadeInitialized[i] = true;
                }
                this.cascadeMatrices[i].set((Matrix4fc)this.renderedCascadeMatrices[i]).translate((float)(this.cameraX - this.renderedCameraX[i]), (float)(this.cameraY - this.renderedCameraY[i]), (float)(this.cameraZ - this.renderedCameraZ[i]));
                this.entityCascadeUpdates[i] = entityUpdate = ShadowService.entities() && i < 1 && (layoutChanged || !this.entityCascadeInitialized[i] || update || this.frameSerial - this.renderedEntityFrameSerial[i] >= (long)ENTITY_UPDATE_INTERVALS[i]);
                if (!entityUpdate) continue;
                this.renderedEntityFrameSerial[i] = this.frameSerial;
                this.entityCascadeInitialized[i] = true;
                continue;
            }
            this.cascadeUpdates[i] = false;
            this.cascadeInitialized[i] = false;
            this.entityCascadeUpdates[i] = false;
            this.entityCascadeInitialized[i] = false;
            this.cascadeEnds[i] = 0.0f;
            this.cascadeMatrices[i].identity();
            this.renderedCascadeMatrices[i].identity();
            this.cascadeTexelWorldSizes[i] = 0.0f;
            this.cascadeDepthRanges[i] = 0.0f;
        }
    }

    public int activeCascadeCount() {
        return this.activeCascadeCount;
    }

    public Matrix4fc cascadeMatrix(int cascade) {
        return this.cascadeMatrices[cascade];
    }

    public boolean shouldUpdateCascade(int cascade) {
        return cascade >= 0 && cascade < this.activeCascadeCount && this.cascadeUpdates[cascade];
    }

    public boolean shouldUpdateEntityCascade(int cascade) {
        return cascade >= 0 && cascade < this.activeCascadeCount && this.entityCascadeUpdates[cascade];
    }

    public float cascadeEnd(int cascade) {
        return cascade >= 0 && cascade < this.activeCascadeCount ? this.cascadeEnds[cascade] : 0.0f;
    }

    public Vector3f lightDirection(Vector3f destination) {
        return destination.set((Vector3fc)this.lightDirection);
    }

    public Vector3f cameraForward(Vector3f destination) {
        return destination.set((Vector3fc)this.cameraForward);
    }

    public float shadowDistance() {
        return this.activeCascadeCount <= 0 ? 0.0f : this.cascadeEnds[this.activeCascadeCount - 1];
    }

    public float entityShadowDistance() {
        if (this.activeCascadeCount <= 0) {
            return 0.0f;
        }
        return this.cascadeEnds[Math.min(1, this.activeCascadeCount) - 1];
    }

    public float entityCascadeEnd(int cascade) {
        return cascade >= 0 && cascade < Math.min(1, this.activeCascadeCount) ? this.cascadeEnds[cascade] : 0.0f;
    }

    public RenderTarget target(int cascade) {
        return cascade >= 0 && cascade < 4 ? this.targets[cascade] : null;
    }

    public RenderTarget entityTarget(int cascade) {
        return cascade >= 0 && cascade < 4 ? this.entityTargets[cascade] : null;
    }

    public RenderTarget activeTarget() {
        if (localTarget != null) {
            return localTarget;
        }
        return ACTIVE_ENTITY_PASS.get() != false ? this.entityTarget(DirectionalShadowRenderer.activeCascade()) : this.target(DirectionalShadowRenderer.activeCascade());
    }

    public boolean sectionIntersectsCascade(int cascade, int originX, int originY, int originZ) {
        if (cascade < 0 || cascade >= this.activeCascadeCount) {
            return false;
        }
        Matrix4f matrix = this.cascadeMatrices[cascade];
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (int x = 0; x <= 16; x += 16) {
            for (int y = 0; y <= 16; y += 16) {
                for (int z = 0; z <= 16; z += 16) {
                    float relativeX = (float)((double)(originX + x) - this.cameraX);
                    float relativeY = (float)((double)(originY + y) - this.cameraY);
                    float relativeZ = (float)((double)(originZ + z) - this.cameraZ);
                    float clipX = matrix.m00() * relativeX + matrix.m10() * relativeY + matrix.m20() * relativeZ + matrix.m30();
                    float clipY = matrix.m01() * relativeX + matrix.m11() * relativeY + matrix.m21() * relativeZ + matrix.m31();
                    float clipZ = matrix.m02() * relativeX + matrix.m12() * relativeY + matrix.m22() * relativeZ + matrix.m32();
                    float clipW = matrix.m03() * relativeX + matrix.m13() * relativeY + matrix.m23() * relativeZ + matrix.m33();
                    if (Math.abs(clipW) < 1.0E-5f) continue;
                    float invW = 1.0f / clipW;
                    float ndcX = clipX * invW;
                    float ndcY = clipY * invW;
                    float ndcZ = clipZ * invW;
                    minX = Math.min(minX, ndcX);
                    minY = Math.min(minY, ndcY);
                    minZ = Math.min(minZ, ndcZ);
                    maxX = Math.max(maxX, ndcX);
                    maxY = Math.max(maxY, ndcY);
                    maxZ = Math.max(maxZ, ndcZ);
                }
            }
        }
        float margin = cascade == 0 ? 0.18f : 0.12f;
        return maxX >= -1.0f - margin && minX <= 1.0f + margin && maxY >= -1.0f - margin && minY <= 1.0f + margin && maxZ >= -0.08f && minZ <= 1.08f;
    }

    public void uploadCascade(CommandEncoder encoder, int cascade) {
        this.cascadeUpload.clear();
        this.cascadeMatrices[cascade].get(this.cascadeUpload);
        this.cascadeUpload.position(64);
        DirectionalShadowRenderer.putVec4(this.lightDirection.x, this.lightDirection.y, this.lightDirection.z, 0.0f, this.cascadeUpload);
        this.cascadeUpload.position(80);
        this.inverseViewRotation.get(this.cascadeUpload);
        this.cascadeUpload.rewind();
        this.cascadeSlice = encoder.transientMemory().uploadGpu(this.cascadeUpload, (long)RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), 128);
    }

    public GpuBufferSlice cascadeSlice() {
        return localUniforms != null ? localUniforms : this.cascadeSlice;
    }

    public void uploadShadowData(CommandEncoder encoder) {
        int i;
        this.shadowUpload.clear();
        for (i = 0; i < 4; ++i) {
            this.cascadeMatrices[i].get(this.shadowUpload);
            this.shadowUpload.position((i + 1) * 64);
        }
        for (i = 0; i < 4; ++i) {
            float depthRange = i < this.activeCascadeCount ? this.cascadeDepthRanges[i] : 0.0f;
            DirectionalShadowRenderer.putVec4(this.cascadeTexelWorldSizes[i], i == 0 ? 0.0f : this.cascadeEnds[i - 1], this.cascadeEnds[i], depthRange, this.shadowUpload);
        }
        DirectionalShadowRenderer.putVec4(this.lightDirection.x, this.lightDirection.y, this.lightDirection.z, 0.0f, this.shadowUpload);
        float filterSamples = switch (ShadowService.quality()) {
            default -> throw new MatchException(null, null);
            case ShaderQualityPreset.LOW -> 1.0f;
            case ShaderQualityPreset.MEDIUM -> 4.0f;
            case ShaderQualityPreset.HIGH -> 9.0f;
            case ShaderQualityPreset.ULTRA -> 16.0f;
            case ShaderQualityPreset.OFF -> 1.0f;
        };
        DirectionalShadowRenderer.putVec4(0.92f * this.celestialShadowFade, 0.0f, 0.3f, filterSamples, this.shadowUpload);
        this.inverseViewRotation.get(this.shadowUpload);
        this.shadowUpload.rewind();
        this.shadowDataSlice = encoder.transientMemory().uploadGpu(this.shadowUpload, (long)RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), 128);
    }

    public GpuBufferSlice shadowDataSlice() {
        return this.shadowDataSlice;
    }

    public boolean resourcesReady() {
        if (this.shadowDataSlice == null) {
            return false;
        }
        for (RenderTarget target : this.targets) {
            if (target != null && target.getDepthTextureView() != null && target.getColorTextureView() != null) continue;
            return false;
        }
        for (int cascade = 0; cascade < 2; ++cascade) {
            RenderTarget target = this.entityTargets[cascade];
            if (target != null && target.getDepthTextureView() != null && target.getColorTextureView() != null) continue;
            return false;
        }
        return true;
    }

    public void clearCascade(CommandEncoder encoder, int cascade) {
        RenderTarget target = this.target(cascade);
        if (target != null && target.getColorTexture() != null && target.getDepthTexture() != null) {
            encoder.clearColorAndDepthTextures(target.getColorTexture(), (Vector4fc)CLEAR, target.getDepthTexture(), 1.0);
        }
    }

    public void clearEntityCascade(CommandEncoder encoder, int cascade) {
        RenderTarget target = this.entityTarget(cascade);
        if (target != null && target.getColorTexture() != null && target.getDepthTexture() != null) {
            encoder.clearColorAndDepthTextures(target.getColorTexture(), (Vector4fc)CLEAR, target.getDepthTexture(), 1.0);
        }
    }

    private boolean ensureResources(int[] sizes, ShaderQualityPreset quality, int maxShadowSize) {
        boolean sameSizes = this.targets[0] != null;
        for (int i = 0; i < 4; ++i) {
            sameSizes &= this.targetSizes[i] == sizes[i];
            if (i >= 2) continue;
            sameSizes &= this.entityTargetSizes[i] == Math.min(maxShadowSize, ShadowService.entities() ? DirectionalShadowRenderer.entityTargetSize(quality, sizes, i) : 1);
        }
        if (sameSizes) {
            return false;
        }
        RenderTarget[] nextTerrain = new RenderTarget[4];
        RenderTarget[] nextEntities = new RenderTarget[4];
        int[] nextEntitySizes = new int[4];
        try {
            for (int i = 0; i < 4; ++i) {
                int entitySize;
                RenderTargetDescriptor descriptor = new RenderTargetDescriptor(sizes[i], sizes[i], new RenderTargetDescriptor.TextureProperties((Vector4fc)CLEAR, GpuFormat.R8_UNORM), RenderTargetDescriptor.TextureProperties.DEFAULT_DEPTH);
                nextTerrain[i] = descriptor.allocate();
                descriptor.prepare(nextTerrain[i]);
                if (i >= 2) continue;
                nextEntitySizes[i] = entitySize = Math.min(maxShadowSize, ShadowService.entities() ? DirectionalShadowRenderer.entityTargetSize(quality, sizes, i) : 1);
                RenderTargetDescriptor entityDescriptor = new RenderTargetDescriptor(entitySize, entitySize, new RenderTargetDescriptor.TextureProperties((Vector4fc)CLEAR, GpuFormat.R8_UNORM), RenderTargetDescriptor.TextureProperties.DEFAULT_DEPTH);
                nextEntities[i] = entityDescriptor.allocate();
                entityDescriptor.prepare(nextEntities[i]);
            }
        }
        catch (RuntimeException failure) {
            DirectionalShadowRenderer.retireTargets(nextTerrain, nextEntities);
            throw failure;
        }
        DirectionalShadowRenderer.retireTargets((RenderTarget[])this.targets.clone(), (RenderTarget[])this.entityTargets.clone());
        System.arraycopy(nextTerrain, 0, this.targets, 0, 4);
        System.arraycopy(nextEntities, 0, this.entityTargets, 0, 4);
        System.arraycopy(sizes, 0, this.targetSizes, 0, 4);
        System.arraycopy(nextEntitySizes, 0, this.entityTargetSizes, 0, 4);
        return true;
    }

    private static void retireTargets(RenderTarget[] terrain, RenderTarget[] entities) {
        RenderSystem.queueFencedTask(() -> {
            for (RenderTarget target : terrain) {
                if (target == null) continue;
                target.destroyBuffers();
            }
            for (RenderTarget target : entities) {
                if (target == null) continue;
                target.destroyBuffers();
            }
        });
    }

    public static void retireUnused() {
        if (instance == null || ShadowService.entities() || NativePackRuntime.shadowQuality() > 0) {
            return;
        }
        DirectionalShadowRenderer old = instance;
        instance = null;
        RenderSystem.queueFencedTask(() -> old.destroyTargets());
    }

    private boolean shouldUpdateCascade(int cascade, boolean force) {
        if (force || !this.cascadeInitialized[cascade] || this.renderedTerrainRevision[cascade] != SodiumShadowTerrainRenderer.terrainRevision()) {
            return true;
        }
        int interval = CASCADE_UPDATE_INTERVALS[cascade];
        if (this.frameSerial - this.renderedFrameSerial[cascade] >= (long)interval) {
            return true;
        }
        double dx = this.cameraX - this.renderedCameraX[cascade];
        double dy = this.cameraY - this.renderedCameraY[cascade];
        double dz = this.cameraZ - this.renderedCameraZ[cascade];
        double movementLimit = CASCADE_MOVEMENT_LIMITS[cascade];
        if (dx * dx + dy * dy + dz * dz >= movementLimit * movementLimit) {
            return true;
        }
        return this.renderedLightDirections[cascade].dot((Vector3fc)this.lightDirection) < 0.9998f || this.renderedCameraForwards[cascade].dot((Vector3fc)this.cameraForward) < 0.9659f;
    }

    private void fitCascadeMatrix(int cascade, Matrix4f inverseProjection, float start, float end, Matrix4f destination) {
        float shadowDepth;
        float texelSize;
        Vector3f fitLight = this.lightDirection;
        if (this.cascadeInitialized[cascade] && this.renderedLightDirections[cascade].distanceSquared((Vector3fc)fitLight) < 1.0E-6f) {
            fitLight = this.renderedLightDirections[cascade];
        } else {
            this.renderedLightDirections[cascade].set((Vector3fc)fitLight);
        }
        this.buildFrustumSlice(inverseProjection, start, end);
        Vector3f center = new Vector3f();
        for (Vector3f corner : this.frustumCorners) {
            center.add((Vector3fc)corner);
        }
        center.div((float)this.frustumCorners.length);
        float radius = 0.0f;
        for (Vector3f corner : this.frustumCorners) {
            radius = Math.max(radius, center.distance((Vector3fc)corner));
        }
        radius += Math.max(2.0f, (end - start) * 0.03f);
        radius = (float)Math.ceil(radius + 0.001f);
        Vector3f up = Math.abs(fitLight.y) > 0.88f ? new Vector3f(0.0f, 0.0f, 1.0f) : new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f lightRight = new Vector3f((Vector3fc)up).cross((Vector3fc)fitLight).normalize();
        Vector3f lightUp = new Vector3f((Vector3fc)fitLight).cross((Vector3fc)lightRight).normalize();
        float centerX = lightRight.dot((Vector3fc)center);
        float centerY = lightUp.dot((Vector3fc)center);
        this.cascadeTexelWorldSizes[cascade] = texelSize = radius * 2.0f / (float)Math.max(1, this.targetSizes[cascade]);
        double originX = (double)lightRight.x * this.cameraX + (double)lightRight.y * this.cameraY + (double)lightRight.z * this.cameraZ;
        double originY = (double)lightUp.x * this.cameraX + (double)lightUp.y * this.cameraY + (double)lightUp.z * this.cameraZ;
        centerX = DirectionalShadowRenderer.snapWorldTexel(centerX, originX, texelSize);
        centerY = DirectionalShadowRenderer.snapWorldTexel(centerY, originY, texelSize);
        float depthPadding = Math.max(32.0f, Math.min(128.0f, end * 0.35f));
        float lightwardPadding = cascade < 2 ? Math.max(depthPadding, this.lastCoverage) : depthPadding;
        float lightwardReach = radius + lightwardPadding;
        float oppositeReach = radius + depthPadding;
        this.cascadeDepthRanges[cascade] = shadowDepth = lightwardReach + oppositeReach;
        Vector3f stableCenter = new Vector3f((Vector3fc)center).add((Vector3fc)new Vector3f((Vector3fc)lightRight).mul(centerX - lightRight.dot((Vector3fc)center))).add((Vector3fc)new Vector3f((Vector3fc)lightUp).mul(centerY - lightUp.dot((Vector3fc)center)));
        Matrix4f lightView = DirectionalShadowRenderer.stableLightView(stableCenter, fitLight, lightUp, lightwardReach);
        destination.identity().ortho(-radius, radius, -radius, radius, 0.1f, shadowDepth, true).mul((Matrix4fc)lightView);
    }

    static Matrix4f stableLightView(Vector3f center, Vector3f direction, Vector3f up, float reach) {
        Vector3f eye = new Vector3f((Vector3fc)direction).mul(reach).add((Vector3fc)center);
        return new Matrix4f().lookAlong((Vector3fc)new Vector3f((Vector3fc)direction).negate(), (Vector3fc)up).translate(-eye.x, -eye.y, -eye.z);
    }

    static float snapWorldTexel(float relative, double origin, float texelSize) {
        return (float)(Math.floor((origin + (double)relative) / (double)texelSize + 0.5) * (double)texelSize - origin);
    }

    private void buildFrustumSlice(Matrix4f inverseProjection, float start, float end) {
        int index = 0;
        for (float distance : new float[]{start, end}) {
            for (int y = -1; y <= 1; y += 2) {
                for (int x = -1; x <= 1; x += 2) {
                    Vector4f view = inverseProjection.transform(new Vector4f((float)x, (float)y, 1.0f, 1.0f));
                    view.div(view.w);
                    Vector3f ray = new Vector3f(view.x, view.y, view.z).normalize().mul(distance);
                    this.inverseViewRotation.transformPosition(ray);
                    this.frustumCorners[index++].set((Vector3fc)ray);
                }
            }
        }
    }

    private void destroyTargets() {
        for (int i = 0; i < 4; ++i) {
            if (this.targets[i] != null) {
                this.targets[i].destroyBuffers();
                this.targets[i] = null;
            }
            if (this.entityTargets[i] != null) {
                this.entityTargets[i].destroyBuffers();
                this.entityTargets[i] = null;
            }
            this.targetSizes[i] = 0;
            this.entityTargetSizes[i] = 0;
            this.cascadeTexelWorldSizes[i] = 0.0f;
            this.cascadeDepthRanges[i] = 0.0f;
        }
    }

    private static float[] splitDistances(float coverage, int count) {
        float[] result = new float[4];
        float near = 8.0f;
        for (int i = 0; i < count; ++i) {
            float t = (float)(i + 1) / (float)count;
            float logarithmic = near * (float)Math.pow(coverage / near, t);
            float uniform = near + (coverage - near) * t;
            result[i] = uniform * 0.35f + logarithmic * 0.65f;
        }
        return result;
    }

    static int[] targetSizes(ShaderQualityPreset quality, int maxSize) {
        int[] nArray;
        switch (quality) {
            default: {
                throw new MatchException(null, null);
            }
            case LOW: {
                int[] nArray2 = new int[4];
                nArray2[0] = 1536;
                nArray2[1] = 1;
                nArray2[2] = 1;
                nArray = nArray2;
                nArray2[3] = 1;
                break;
            }
            case MEDIUM: {
                int[] nArray3 = new int[4];
                nArray3[0] = 2048;
                nArray3[1] = 1536;
                nArray3[2] = 1024;
                nArray = nArray3;
                nArray3[3] = 1;
                break;
            }
            case HIGH: {
                int[] nArray4 = new int[4];
                nArray4[0] = 3072;
                nArray4[1] = 2048;
                nArray4[2] = 1536;
                nArray = nArray4;
                nArray4[3] = 1024;
                break;
            }
            case ULTRA: {
                int[] nArray5 = new int[4];
                nArray5[0] = 6144;
                nArray5[1] = 2048;
                nArray5[2] = 2048;
                nArray = nArray5;
                nArray5[3] = 1024;
                break;
            }
            case OFF: {
                int[] nArray6 = new int[4];
                nArray6[0] = 1;
                nArray6[1] = 1;
                nArray6[2] = 1;
                nArray = nArray6;
                nArray6[3] = 1;
            }
        }
        int[] sizes = nArray;
        for (int i = 0; i < sizes.length; ++i) {
            sizes[i] = Math.min(sizes[i], Math.max(1, maxSize));
        }
        return sizes;
    }

    static int entityTargetSize(ShaderQualityPreset quality, int[] terrainSizes, int cascade) {
        if (cascade >= 1 || terrainSizes[cascade] == 1) {
            return 1;
        }
        return switch (quality) {
            default -> throw new MatchException(null, null);
            case ShaderQualityPreset.LOW -> Math.max(512, terrainSizes[cascade] / 2);
            case ShaderQualityPreset.MEDIUM -> {
                if (cascade == 0) {
                    yield 1536;
                }
                yield 768;
            }
            case ShaderQualityPreset.HIGH -> {
                if (cascade == 0) {
                    yield 3072;
                }
                yield 1024;
            }
            case ShaderQualityPreset.ULTRA -> {
                if (cascade == 0) {
                    yield 6144;
                }
                yield 2048;
            }
            case ShaderQualityPreset.OFF -> 512;
        };
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = Math.max(0.0f, Math.min(1.0f, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0f - 2.0f * t);
    }

    private static void putVec4(float x, float y, float z, float w, ByteBuffer buffer) {
        buffer.putFloat(x);
        buffer.putFloat(y);
        buffer.putFloat(z);
        buffer.putFloat(w);
    }

    public static void close() {
        if (instance == null) {
            return;
        }
        instance.destroyTargets();
        instance = null;
    }
}

