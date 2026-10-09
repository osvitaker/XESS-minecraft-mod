/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.buffers.GpuBuffer
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.textures.GpuSampler
 *  net.caffeinemc.mods.sodium.client.SodiumClientMod
 *  net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer
 *  net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices
 *  net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderer
 *  net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex
 *  net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager
 *  net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager
 *  net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList
 *  net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable
 *  net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass
 *  net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform
 *  net.caffeinemc.mods.sodium.client.util.FogParameters
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 */
package com.sulkan.shaders.render.shadow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.sulkan.shaders.mixin.sodium.RenderSectionManagerAccessor;
import com.sulkan.shaders.mixin.sodium.SodiumWorldRendererAccessor;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.render.shadow.ShadowChunkState;
import com.sulkan.shaders.render.shadow.ShadowRegionState;
import com.sulkan.shaders.render.shadow.SodiumShadowTerrainPasses;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class SodiumShadowTerrainRenderer {
    private static final int CASCADE_COUNT = 4;
    private static final double[] PLAN_MOVEMENT_LIMITS = new double[]{4.0, 8.0, 16.0, 32.0};
    private static final float PLAN_DIRECTION_DOT = 0.9925f;
    private static final CascadePlan[] CACHED_PLANS = new CascadePlan[4];
    private static long terrainRevision;
    private static TerrainRenderPass[] preparingPasses;
    private static TerrainRenderPass[] drawingPasses;

    public static TerrainRenderPass[] preparingPasses() {
        return preparingPasses;
    }

    public static int shadowPassIndex(TerrainRenderPass pass) {
        if (drawingPasses != null) {
            for (int i = 0; i < drawingPasses.length; ++i) {
                if (drawingPasses[i] != pass) continue;
                return i;
            }
        }
        return -1;
    }

    private SodiumShadowTerrainRenderer() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void renderCascade(SodiumWorldRenderer renderer, DirectionalShadowRenderer shadows, int cascade, ChunkRenderMatrices matrices, double cameraX, double cameraY, double cameraZ, GpuSampler sampler) {
        SodiumWorldRendererAccessor rendererAccess = (SodiumWorldRendererAccessor)renderer;
        RenderSectionManager sectionManager = rendererAccess.sulkan$renderSectionManager();
        if (sectionManager == null) {
            return;
        }
        Collection regions = ((RenderSectionManagerAccessor)sectionManager).sulkan$regions().getLoadedRegions();
        CascadePlan plan = SodiumShadowTerrainRenderer.planFor(regions, shadows, cascade, cameraX, cameraY, cameraZ);
        if (plan.lists.isEmpty()) {
            return;
        }
        UniformBufferManager uniforms = rendererAccess.sulkan$uniformBufferManager();
        uniforms.update(matrices, FogParameters.NONE);
        boolean blockFaceCulling = SodiumClientMod.options().performance.useBlockFaceCulling;
        SodiumClientMod.options().performance.useBlockFaceCulling = false;
        try {
            TerrainRenderPass[] passes = SodiumShadowTerrainPasses.terrainPasses(cascade, shadows.activeCascadeCount());
            if (cascade == 0) {
                for (TerrainRenderPass pass : passes) {
                    SodiumShadowTerrainRenderer.renderPass(sectionManager.getChunkRenderer(), matrices, plan.renderLists, pass, cameraX, cameraY, cameraZ, sampler, uniforms.getUniformBuffer(), uniforms.getSectionTimeInfo());
                }
            } else {
                SodiumShadowTerrainRenderer.renderPasses(sectionManager.getChunkRenderer(), matrices, plan.renderLists, passes, cameraX, cameraY, cameraZ, sampler, uniforms.getUniformBuffer(), uniforms.getSectionTimeInfo());
            }
        }
        finally {
            SodiumClientMod.options().performance.useBlockFaceCulling = blockFaceCulling;
        }
    }

    public static void markTerrainDirty() {
        ++terrainRevision;
    }

    public static long terrainRevision() {
        return terrainRevision;
    }

    public static void close() {
        for (int cascade = 0; cascade < CACHED_PLANS.length; ++cascade) {
            SodiumShadowTerrainRenderer.clearPlanBatches(CACHED_PLANS[cascade], cascade);
            SodiumShadowTerrainRenderer.CACHED_PLANS[cascade] = null;
        }
        ++terrainRevision;
    }

    private static CascadePlan planFor(Iterable<RenderRegion> regions, DirectionalShadowRenderer shadows, int cascade, double cameraX, double cameraY, double cameraZ) {
        CascadePlan cached = CACHED_PLANS[cascade];
        Vector3f lightDirection = shadows.lightDirection(new Vector3f());
        Vector3f cameraForward = shadows.cameraForward(new Vector3f());
        if (cached != null && cached.matches(terrainRevision, cameraX, cameraY, cameraZ, lightDirection, cameraForward, shadows.cascadeEnd(cascade), PLAN_MOVEMENT_LIMITS[cascade])) {
            return cached;
        }
        boolean spatiallyReusable = cached != null && cached.spatiallyMatches(cameraX, cameraY, cameraZ, lightDirection, cameraForward, shadows.cascadeEnd(cascade), PLAN_MOVEMENT_LIMITS[cascade]);
        PlanContents contents = SodiumShadowTerrainRenderer.buildRenderLists(regions, shadows, cascade, cached, spatiallyReusable);
        CascadePlan next = new CascadePlan(contents.lists, new ShadowRenderLists(contents.lists), contents.regions, terrainRevision, cameraX, cameraY, cameraZ, lightDirection, cameraForward, shadows.cascadeEnd(cascade));
        SodiumShadowTerrainRenderer.clearChangedPlanBatches(cached, next, cascade);
        SodiumShadowTerrainRenderer.CACHED_PLANS[cascade] = next;
        return next;
    }

    static void renderPass(ChunkRenderer renderer, ChunkRenderMatrices matrices, ChunkRenderListIterable renderLists, TerrainRenderPass pass, double cameraX, double cameraY, double cameraZ, GpuSampler sampler, GpuBufferSlice uniformBuffer, GpuBuffer sectionTimeInfo) {
        SodiumShadowTerrainRenderer.renderPasses(renderer, matrices, renderLists, new TerrainRenderPass[]{pass}, cameraX, cameraY, cameraZ, sampler, uniformBuffer, sectionTimeInfo);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void renderPasses(ChunkRenderer renderer, ChunkRenderMatrices matrices, ChunkRenderListIterable renderLists, TerrainRenderPass[] passes, double cameraX, double cameraY, double cameraZ, GpuSampler sampler, GpuBufferSlice uniformBuffer, GpuBuffer sectionTimeInfo) {
        boolean[] flags = ((ShadowChunkState)renderer).sulkan$drawFlags();
        boolean[] savedFlags = (boolean[])flags.clone();
        try {
            preparingPasses = passes;
            drawingPasses = passes;
            renderer.prepare(renderLists, new CameraTransform(cameraX, cameraY, cameraZ), false);
            preparingPasses = null;
            RenderTarget target = DirectionalShadowRenderer.get().activeTarget();
            try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Sulkan shadow terrain", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());){
                for (TerrainRenderPass pass : passes) {
                    renderer.render(matrices, renderLists, pass, new CameraTransform(cameraX, cameraY, cameraZ), FogParameters.NONE, false, renderPass, sampler, uniformBuffer, sectionTimeInfo, null);
                }
            }
        }
        finally {
            preparingPasses = null;
            drawingPasses = null;
            System.arraycopy(savedFlags, 0, flags, 0, flags.length);
        }
    }

    private static PlanContents buildRenderLists(Iterable<RenderRegion> regions, DirectionalShadowRenderer shadows, int cascade, CascadePlan previous, boolean spatiallyReusable) {
        ArrayList<ChunkRenderList> result = new ArrayList<ChunkRenderList>();
        IdentityHashMap<RenderRegion, RegionPlan> nextRegions = new IdentityHashMap<RenderRegion, RegionPlan>();
        for (RenderRegion region : regions) {
            long revision = ((ShadowRegionState)region).sulkan$shadowRevision();
            RegionPlan priorRegion = previous == null ? null : previous.regions.get(region);
            RegionPlan nextRegion = spatiallyReusable && priorRegion != null && priorRegion.revision == revision ? priorRegion : SodiumShadowTerrainRenderer.buildRegionPlan(region, shadows, cascade, revision);
            nextRegions.put(region, nextRegion);
            if (nextRegion.sections.isEmpty()) continue;
            result.add(nextRegion.list);
        }
        return new PlanContents(List.copyOf(result), nextRegions);
    }

    private static RegionPlan buildRegionPlan(RenderRegion region, DirectionalShadowRenderer shadows, int cascade, long revision) {
        ChunkRenderList list = new ChunkRenderList(region);
        BitSet sections = new BitSet(256);
        list.reset(0);
        for (int index = 0; index < 256; ++index) {
            int sectionZ;
            int sectionY;
            int sectionX;
            int flags = region.getSectionFlags(index);
            if ((flags & 1) == 0 || !shadows.sectionIntersectsCascade(cascade, (sectionX = region.getChunkX() + LocalSectionIndex.unpackX((int)index)) << 4, (sectionY = region.getChunkY() + LocalSectionIndex.unpackY((int)index)) << 4, (sectionZ = region.getChunkZ() + LocalSectionIndex.unpackZ((int)index)) << 4)) continue;
            list.add(index);
            sections.set(index);
        }
        return new RegionPlan(list, sections, revision);
    }

    private static void clearChangedPlanBatches(CascadePlan previous, CascadePlan next, int cascade) {
        if (previous == null) {
            return;
        }
        for (Map.Entry<RenderRegion, RegionPlan> entry : previous.regions.entrySet()) {
            RegionPlan replacement = next.regions.get(entry.getKey());
            RegionPlan prior = entry.getValue();
            if (replacement != null && prior.revision == replacement.revision && prior.sections.equals(replacement.sections)) continue;
            SodiumShadowTerrainRenderer.clearRegionBatches(entry.getKey(), cascade);
        }
        for (Map.Entry<RenderRegion, RegionPlan> entry : next.regions.entrySet()) {
            if (previous.regions.containsKey(entry.getKey()) || entry.getValue().sections.isEmpty()) continue;
            SodiumShadowTerrainRenderer.clearRegionBatches(entry.getKey(), cascade);
        }
    }

    private static void clearRegionBatches(RenderRegion region, int cascade) {
        region.clearCachedBatchFor(SodiumShadowTerrainPasses.solid(cascade));
        region.clearCachedBatchFor(SodiumShadowTerrainPasses.cutout(cascade));
        region.clearCachedBatchFor(SodiumShadowTerrainPasses.combined(cascade));
    }

    private static void clearPlanBatches(CascadePlan plan, int cascade) {
        if (plan == null) {
            return;
        }
        for (ChunkRenderList list : plan.lists) {
            RenderRegion region = list.getRegion();
            SodiumShadowTerrainRenderer.clearRegionBatches(region, cascade);
        }
    }

    private record CascadePlan(List<ChunkRenderList> lists, ShadowRenderLists renderLists, Map<RenderRegion, RegionPlan> regions, long revision, double cameraX, double cameraY, double cameraZ, Vector3f lightDirection, Vector3f cameraForward, float cascadeEnd) {
        private boolean matches(long currentRevision, double currentCameraX, double currentCameraY, double currentCameraZ, Vector3f currentLightDirection, Vector3f currentCameraForward, float currentCascadeEnd, double movementLimit) {
            return this.revision == currentRevision && this.spatiallyMatches(currentCameraX, currentCameraY, currentCameraZ, currentLightDirection, currentCameraForward, currentCascadeEnd, movementLimit);
        }

        private boolean spatiallyMatches(double currentCameraX, double currentCameraY, double currentCameraZ, Vector3f currentLightDirection, Vector3f currentCameraForward, float currentCascadeEnd, double movementLimit) {
            double dx = currentCameraX - this.cameraX;
            double dy = currentCameraY - this.cameraY;
            double dz = currentCameraZ - this.cameraZ;
            return dx * dx + dy * dy + dz * dz <= movementLimit * movementLimit && this.lightDirection.dot((Vector3fc)currentLightDirection) >= 0.9925f && this.cameraForward.dot((Vector3fc)currentCameraForward) >= 0.9925f && Math.abs(this.cascadeEnd - currentCascadeEnd) < 0.5f;
        }
    }

    private record ShadowRenderLists(List<ChunkRenderList> lists) implements ChunkRenderListIterable
    {
        public Iterator<ChunkRenderList> iterator(boolean reverse) {
            if (!reverse) {
                return this.lists.iterator();
            }
            final ListIterator<ChunkRenderList> iterator = this.lists.listIterator(this.lists.size());
            return new Iterator<ChunkRenderList>(this){
                {
                    Objects.requireNonNull(this$0);
                }

                @Override
                public boolean hasNext() {
                    return iterator.hasPrevious();
                }

                @Override
                public ChunkRenderList next() {
                    return (ChunkRenderList)iterator.previous();
                }
            };
        }
    }

    private record PlanContents(List<ChunkRenderList> lists, Map<RenderRegion, RegionPlan> regions) {
    }

    private record RegionPlan(ChunkRenderList list, BitSet sections, long revision) {
    }
}

