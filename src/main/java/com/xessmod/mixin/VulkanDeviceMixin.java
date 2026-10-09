package com.xessmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanPhysicalDevice;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.checkpoints.CheckpointExtension;
import org.lwjgl.vulkan.VkPhysicalDevice;
import com.xessmod.XeSSState;

@Mixin(VulkanDevice.class)
public class VulkanDeviceMixin {
    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void onInit(com.mojang.renderpearl.backend.vulkan.VulkanInstance arg1, VulkanPhysicalDevice physDev, FeatureSet arg3, org.lwjgl.vulkan.VkDevice arg4, long arg5, CheckpointExtension arg6, CallbackInfo ci) {
        try {
            java.lang.reflect.Method m = physDev.getClass().getDeclaredMethod("vkPhysicalDevice");
            m.setAccessible(true);
            XeSSState.capturedPhysicalDevice = (VkPhysicalDevice) m.invoke(physDev);
            System.out.println("XeSS: VkPhysicalDevice capturado exitosamente en el constructor!");
        } catch(Exception e) {
            e.printStackTrace();
        }
    }
}
