/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice
 *  com.mojang.renderpearl.api.commands.CommandEncoder
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.minecraft.client.renderer.fog.FogData
 *  net.minecraft.client.renderer.state.level.CameraRenderState
 *  net.minecraft.client.renderer.state.level.LevelRenderState
 *  net.minecraft.client.renderer.state.level.SkyRenderState
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.phys.Vec3
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Vector3f
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.sulkan.shaders.graph.HeldLight;
import com.sulkan.shaders.render.sky.CustomCelestials;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

final class GraphFrame {
    static final String MEMBERS = "mat4 Projection; mat4 View; mat4 InverseProjection; mat4 InverseView;\nmat4 PreviousProjection; mat4 PreviousView;\nvec4 CameraDeltaAndHistoryValid; vec4 TimeDeltaFrame; vec4 ViewSizeAndInverse;\nvec4 WorldTimeWeatherDimension; vec4 SunDirectionAndRainBrightness; vec4 MoonDirectionAndPhase;\nvec4 CameraPositionHighAndFogType; vec4 CameraPositionLowAndFarPlane;\nvec4 FogColorAndStart; vec4 FogDistances; vec4 SkyColorAndStarBrightness;\nvec4 CloudOffsetAndGameTime;\nmat4 InverseHandProjection; vec4 HandProjectionValid;\n      vec4 HeldLightPositionRadius; vec4 HeldLightColor;\n      mat4 HeldLightViewProjection[6];\n";
    private final Matrix4f previousProjection = new Matrix4f();
    private final Matrix4f previousView = new Matrix4f();
    private final ByteBuffer bytes = ByteBuffer.allocateDirect(1072).order(ByteOrder.nativeOrder());
    private final float[] environment = new float[36];
    private float partialTick;
    final HeldLight heldLight = new HeldLight();
    boolean heldLighting;
    private Matrix4f worldProjection;
    private Matrix4f inverseHandProjection;
    private int cloudTextureWidth = 256;
    private Object world;
    private double x;
    private double y;
    private double z;
    private long lastTime;
    private long start = System.nanoTime();
    private int frame;
    private boolean valid;
    private boolean frameReset;

    GraphFrame() {
    }

    static String declaration() {
        return "layout(std140) uniform SulkanFrame {\nmat4 Projection; mat4 View; mat4 InverseProjection; mat4 InverseView;\nmat4 PreviousProjection; mat4 PreviousView;\nvec4 CameraDeltaAndHistoryValid; vec4 TimeDeltaFrame; vec4 ViewSizeAndInverse;\nvec4 WorldTimeWeatherDimension; vec4 SunDirectionAndRainBrightness; vec4 MoonDirectionAndPhase;\nvec4 CameraPositionHighAndFogType; vec4 CameraPositionLowAndFarPlane;\nvec4 FogColorAndStart; vec4 FogDistances; vec4 SkyColorAndStarBrightness;\nvec4 CloudOffsetAndGameTime;\nmat4 InverseHandProjection; vec4 HandProjectionValid;\n      vec4 HeldLightPositionRadius; vec4 HeldLightColor;\n      mat4 HeldLightViewProjection[6];\n};\n";
    }

    static boolean cameraReady(CameraRenderState camera, Matrix4fc view) {
        return camera != null && camera.pos != null && camera.projectionMatrix != null && GraphFrame.matrixReady((Matrix4fc)camera.projectionMatrix) && (view == null || GraphFrame.matrixReady(view));
    }

    private static boolean matrixReady(Matrix4fc matrix) {
        return matrix.isFinite() && Math.abs(matrix.determinant()) >= 1.0E-12f;
    }

    void handProjection(Matrix4fc projection) {
        this.inverseHandProjection = projection != null && GraphFrame.matrixReady(projection) ? new Matrix4f(projection).invert() : null;
    }

    Matrix4fc inverseHandProjection() {
        return this.inverseHandProjection;
    }

    void projection(Matrix4fc projection) {
        this.inverseHandProjection = null;
        this.worldProjection = projection == null ? null : new Matrix4f(projection);
    }

    Matrix4fc projection(CameraRenderState camera) {
        return this.worldProjection != null ? this.worldProjection : camera.projectionMatrix;
    }

    void cloudTextureWidth(int width) {
        this.cloudTextureWidth = width;
    }

    static float cloudOffset(long ticks, float partialTick) {
        return GraphFrame.cloudOffset(ticks, partialTick, 256);
    }

    static float cloudOffset(long ticks, float partialTick, int width) {
        return ((float)(ticks % ((long)width * 400L)) + partialTick) * 0.030000001f;
    }

    void environment(LevelRenderState state, ClientLevel level, float partialTick) {
        Arrays.fill(this.environment, 0.0f);
        this.partialTick = partialTick;
        this.heldLight.update(level, partialTick, this.heldLighting);
        if (level != null) {
            this.environment[0] = (float)Math.floorMod(level.getDefaultClockTime(), 24000L) + partialTick;
            this.environment[1] = level.getRainLevel(partialTick);
            this.environment[2] = level.getThunderLevel(partialTick);
            float f = level.dimension().equals(Level.NETHER) ? -1.0f : (level.dimension().equals(Level.END) ? 1.0f : (this.environment[3] = level.dimension().equals(Level.OVERWORLD) ? 0.0f : 2.0f));
        }
        if (state != null) {
            this.environment[32] = GraphFrame.cloudOffset(state.gameTime, partialTick, this.cloudTextureWidth);
            this.environment[33] = state.cloudHeight;
        }
        if (state != null && state.skyRenderState != null) {
            SkyRenderState sky = state.skyRenderState;
            Vector3f direction = new Vector3f();
            CustomCelestials.setCelestialDirection(sky.sunAngle, direction);
            this.environment[4] = direction.x;
            this.environment[5] = direction.y;
            this.environment[6] = direction.z;
            this.environment[7] = sky.rainBrightness;
            CustomCelestials.setCelestialDirection(sky.moonAngle, direction);
            this.environment[8] = direction.x;
            this.environment[9] = direction.y;
            this.environment[10] = direction.z;
            float f = this.environment[11] = sky.moonPhase == null ? 0.0f : (float)sky.moonPhase.index();
            if (sky.skyColor != null) {
                this.environment[28] = sky.skyColor.x();
                this.environment[29] = sky.skyColor.y();
                this.environment[30] = sky.skyColor.z();
            }
            this.environment[31] = sky.starBrightness;
        }
    }

    void reset() {
        this.valid = false;
        this.frame = 0;
        this.start = System.nanoTime();
    }

    boolean discontinuity(CameraRenderState camera, Object currentWorld, Matrix4fc view) {
        return !this.valid || this.world != currentWorld || camera == null || camera.pos == null || this.projectionChanged(this.projection(camera)) || view != null && view.m02() * this.previousView.m02() + view.m12() * this.previousView.m12() + view.m22() * this.previousView.m22() < 0.5f || Math.pow(camera.pos.x - this.x, 2.0) + Math.pow(camera.pos.y - this.y, 2.0) + Math.pow(camera.pos.z - this.z, 2.0) > 256.0 || System.nanoTime() - this.lastTime > 1000000000L;
    }

    GpuBufferSlice upload(CommandEncoder encoder, CameraRenderState camera, Matrix4fc view, int width, int height, boolean reset) {
        Matrix4f model;
        this.frameReset = reset;
        Matrix4f projection = camera == null || camera.projectionMatrix == null ? new Matrix4f() : new Matrix4f(this.projection(camera));
        Matrix4f matrix4f = model = view == null ? new Matrix4f() : new Matrix4f(view);
        if (!GraphFrame.matrixReady((Matrix4fc)projection) || !GraphFrame.matrixReady((Matrix4fc)model)) {
            throw new IllegalArgumentException("Invalid frame matrices");
        }
        projection.get(0, this.bytes);
        model.get(64, this.bytes);
        new Matrix4f((Matrix4fc)projection).invert().get(128, this.bytes);
        new Matrix4f((Matrix4fc)model).invert().get(192, this.bytes);
        (reset ? projection : this.previousProjection).get(256, this.bytes);
        (reset ? model : this.previousView).get(320, this.bytes);
        this.bytes.position(384);
        this.bytes.putFloat(reset || camera == null ? 0.0f : (float)(camera.pos.x - this.x));
        this.bytes.putFloat(reset || camera == null ? 0.0f : (float)(camera.pos.y - this.y));
        this.bytes.putFloat(reset || camera == null ? 0.0f : (float)(camera.pos.z - this.z));
        this.bytes.putFloat(reset ? 0.0f : 1.0f);
        long now = System.nanoTime();
        this.bytes.putFloat((float)(now - this.start) * 1.0E-9f).putFloat(reset ? 0.0f : (float)(now - this.lastTime) * 1.0E-9f).putFloat(reset ? 0.0f : (float)this.frame).putFloat(this.partialTick);
        this.bytes.putFloat(width).putFloat(height).putFloat(1.0f / (float)width).putFloat(1.0f / (float)height);
        if (camera != null) {
            float f;
            if (camera.pos != null) {
                this.environment[12] = (float)camera.pos.x;
                this.environment[13] = (float)camera.pos.y;
                this.environment[14] = (float)camera.pos.z;
                this.environment[16] = (float)(camera.pos.x - (double)this.environment[12]);
                this.environment[17] = (float)(camera.pos.y - (double)this.environment[13]);
                this.environment[18] = (float)(camera.pos.z - (double)this.environment[14]);
            }
            if (camera.fogType == null) {
                f = 0.0f;
            } else {
                switch (camera.fogType) {
                    case WATER: {
                        f = 1.0f;
                        break;
                    }
                    case LAVA: {
                        f = 2.0f;
                        break;
                    }
                    case POWDER_SNOW: {
                        f = 3.0f;
                        break;
                    }
                    default: {
                        f = 0.0f;
                    }
                }
            }
            this.environment[15] = f;
            this.environment[19] = camera.depthFar;
            if (camera.fogData != null) {
                FogData fog = camera.fogData;
                if (fog.color != null) {
                    this.environment[20] = fog.color.x;
                    this.environment[21] = fog.color.y;
                    this.environment[22] = fog.color.z;
                }
                this.environment[23] = fog.environmentalStart;
                this.environment[24] = fog.environmentalEnd;
                this.environment[25] = fog.renderDistanceStart;
                this.environment[26] = fog.renderDistanceEnd;
                this.environment[27] = fog.skyEnd;
            }
        }
        for (float value : this.environment) {
            this.bytes.putFloat(value);
        }
        (this.inverseHandProjection == null ? new Matrix4f() : this.inverseHandProjection).get(576, this.bytes);
        this.bytes.position(640);
        this.bytes.putFloat(this.inverseHandProjection == null ? 0.0f : 1.0f).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);
        this.heldLight.write(this.bytes, camera == null || camera.pos == null ? Vec3.ZERO : camera.pos);
        this.bytes.flip();
        return encoder.transientMemory().uploadGpu(this.bytes, (long)RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment(), 128);
    }

    void commit(CameraRenderState camera, Matrix4fc view, Object currentWorld) {
        if (camera != null && camera.projectionMatrix != null) {
            this.previousProjection.set(this.projection(camera));
        } else {
            this.previousProjection.identity();
        }
        if (view != null) {
            this.previousView.set(view);
        } else {
            this.previousView.identity();
        }
        if (camera != null && camera.pos != null) {
            this.x = camera.pos.x;
            this.y = camera.pos.y;
            this.z = camera.pos.z;
        }
        this.world = currentWorld;
        this.valid = true;
        this.frame = this.frameReset ? 1 : this.frame + 1;
        this.lastTime = System.nanoTime();
    }

    private boolean projectionChanged(Matrix4fc projection) {
        return projection != null && (Math.abs(projection.m00() - this.previousProjection.m00()) > Math.max(0.001f, Math.abs(this.previousProjection.m00()) * 0.05f) || Math.abs(projection.m11() - this.previousProjection.m11()) > Math.max(0.001f, Math.abs(this.previousProjection.m11()) * 0.05f));
    }
}

