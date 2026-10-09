/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass
 *  net.minecraft.client.renderer.chunk.ChunkSectionLayer
 */
package com.sulkan.shaders.render.shadow;

import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

public final class SodiumShadowTerrainPasses {
    private static final int CASCADE_COUNT = 4;
    private static final TerrainRenderPass[] SOLID = new TerrainRenderPass[4];
    private static final TerrainRenderPass[] CUTOUT = new TerrainRenderPass[4];
    private static final TerrainRenderPass[] COMBINED = new TerrainRenderPass[4];
    public static final TerrainRenderPass LOCAL_SOLID = new TerrainRenderPass(ChunkSectionLayer.SOLID, false, false);
    public static final TerrainRenderPass LOCAL_CUTOUT = new TerrainRenderPass(ChunkSectionLayer.CUTOUT, false, true);
    private static final TerrainRenderPass[] EMPTY = new TerrainRenderPass[0];

    private SodiumShadowTerrainPasses() {
    }

    public static TerrainRenderPass solid(int cascade) {
        return SOLID[cascade];
    }

    public static TerrainRenderPass cutout(int cascade) {
        return CUTOUT[cascade];
    }

    public static TerrainRenderPass combined(int cascade) {
        return COMBINED[cascade];
    }

    public static boolean isCombined(TerrainRenderPass pass) {
        for (TerrainRenderPass combined : COMBINED) {
            if (pass != combined) continue;
            return true;
        }
        return false;
    }

    public static TerrainRenderPass[] terrainPasses(int cascade, int activeCascadeCount) {
        TerrainRenderPass[] terrainRenderPassArray;
        if (cascade > 0 && cascade == activeCascadeCount - 1) {
            TerrainRenderPass[] terrainRenderPassArray2 = new TerrainRenderPass[1];
            terrainRenderPassArray = terrainRenderPassArray2;
            terrainRenderPassArray2[0] = COMBINED[cascade];
        } else {
            TerrainRenderPass[] terrainRenderPassArray3 = new TerrainRenderPass[2];
            terrainRenderPassArray3[0] = SOLID[cascade];
            terrainRenderPassArray = terrainRenderPassArray3;
            terrainRenderPassArray3[1] = CUTOUT[cascade];
        }
        return terrainRenderPassArray;
    }

    public static TerrainRenderPass source(TerrainRenderPass pass) {
        if (pass == LOCAL_SOLID) {
            return DefaultTerrainRenderPasses.SOLID;
        }
        if (pass == LOCAL_CUTOUT) {
            return DefaultTerrainRenderPasses.CUTOUT;
        }
        for (int cascade = 0; cascade < 4; ++cascade) {
            if (pass == SOLID[cascade] || pass == COMBINED[cascade]) {
                return DefaultTerrainRenderPasses.SOLID;
            }
            if (pass != CUTOUT[cascade]) continue;
            return DefaultTerrainRenderPasses.CUTOUT;
        }
        return pass;
    }

    public static TerrainRenderPass[] passesFor(TerrainRenderPass source) {
        if (source == DefaultTerrainRenderPasses.SOLID) {
            return new TerrainRenderPass[]{SOLID[0], SOLID[1], SOLID[2], SOLID[3], LOCAL_SOLID, COMBINED[0], COMBINED[1], COMBINED[2], COMBINED[3]};
        }
        if (source == DefaultTerrainRenderPasses.CUTOUT) {
            return new TerrainRenderPass[]{CUTOUT[0], CUTOUT[1], CUTOUT[2], CUTOUT[3], LOCAL_CUTOUT, COMBINED[0], COMBINED[1], COMBINED[2], COMBINED[3]};
        }
        return EMPTY;
    }

    static {
        for (int cascade = 0; cascade < 4; ++cascade) {
            SodiumShadowTerrainPasses.SOLID[cascade] = new TerrainRenderPass(ChunkSectionLayer.SOLID, false, false);
            SodiumShadowTerrainPasses.CUTOUT[cascade] = new TerrainRenderPass(ChunkSectionLayer.CUTOUT, false, true);
            SodiumShadowTerrainPasses.COMBINED[cascade] = new TerrainRenderPass(ChunkSectionLayer.SOLID, false, false);
        }
    }
}

