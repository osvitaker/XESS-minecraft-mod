/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={Minecraft.class})
public abstract class NativeFrameBoundaryMixin {
    @Inject(method={"renderFrame"}, at={@At(value="HEAD")})
    private void sulkan$rebuildAtFrameBoundary(CallbackInfo ci) {
        NativePackRuntime.flushGeometryRebuild();
        DirectionalShadowRenderer.retireUnused();
    }
}

