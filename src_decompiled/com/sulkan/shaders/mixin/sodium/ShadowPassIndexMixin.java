/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses
 *  net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package com.sulkan.shaders.mixin.sodium;

import com.sulkan.shaders.render.shadow.SodiumShadowTerrainRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={DefaultTerrainRenderPasses.class}, remap=false)
public abstract class ShadowPassIndexMixin {
    @Inject(method={"getPassIndex"}, at={@At(value="HEAD")}, cancellable=true)
    private static void sulkan$shadowPassIndex(TerrainRenderPass pass, CallbackInfoReturnable<Integer> ci) {
        int index = SodiumShadowTerrainRenderer.shadowPassIndex(pass);
        if (index >= 0) {
            ci.setReturnValue((Object)index);
        }
    }
}

