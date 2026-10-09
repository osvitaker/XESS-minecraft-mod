package com.xessmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder", remap = false)
public class CommandEncoderMixin {
    @Inject(method = "beginRenderPass", at = @At("HEAD"), remap = false)
    private void onBeginRenderPass(String name, Object renderPass, Object consumer, CallbackInfo ci) {
        System.out.println("XeSS Debug: beginRenderPass called with name = " + name);
    }
}
