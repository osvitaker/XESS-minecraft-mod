/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.commands.RenderPassDescriptor
 *  com.mojang.renderpearl.frontend.FrontendCommandEncoder
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.ModifyVariable
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package com.sulkan.shaders.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.graph.SceneRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={FrontendCommandEncoder.class})
public abstract class NativeSceneAttachmentsMixin {
    @ModifyVariable(method={"createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;"}, at={@At(value="HEAD")}, argsOnly=true)
    private RenderPassDescriptor sulkan$sceneTargets(RenderPassDescriptor descriptor) {
        return NativePackRuntime.sceneAttachments(descriptor);
    }

    @Inject(method={"createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;"}, at={@At(value="RETURN")}, cancellable=true)
    private void sulkan$splitScenePass(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> cir) {
        cir.setReturnValue((Object)SceneRenderPass.wrap((RenderPass)cir.getReturnValue(), descriptor));
    }
}

