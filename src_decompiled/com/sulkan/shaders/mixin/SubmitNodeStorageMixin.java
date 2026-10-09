/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.vertex.PoseStack
 *  net.minecraft.client.renderer.SubmitNodeStorage
 *  net.minecraft.client.renderer.entity.state.EntityRenderState$ShadowPiece
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sulkan.shaders.render.shadow.ShadowService;
import com.sulkan.shaders.runtime.ShaderRuntime;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={SubmitNodeStorage.class})
public abstract class SubmitNodeStorageMixin {
    @Inject(method={"submitShadow"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$disableVanillaBlobShadows(PoseStack poseStack, float shadowRadius, List<EntityRenderState.ShadowPiece> shadowPieces, CallbackInfo ci) {
        if (!ShaderRuntime.resourceReloading() && ShadowService.entities()) {
            ci.cancel();
        }
    }
}

