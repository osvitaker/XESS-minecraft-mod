package com.xessmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import com.xessmod.XeSSNative;
import com.xessmod.XeSSState;

import java.lang.foreign.*;

@Mixin(VulkanCommandEncoder.class)
public class VulkanCommandEncoderMixin {
    private static boolean xessInitialized = false;

    @Inject(method = "submit", at = @At("HEAD"), remap = false)
    private void onSubmit(CallbackInfo ci) {
        try {
            if (!xessInitialized) {
                Field deviceField = VulkanCommandEncoder.class.getDeclaredField("device");
                deviceField.setAccessible(true);
                Object vDevice = deviceField.get(this);
                
                Method vkDeviceM = vDevice.getClass().getDeclaredMethod("vkDevice");
                vkDeviceM.setAccessible(true);
                VkDevice vkDev = (VkDevice) vkDeviceM.invoke(vDevice);
                
                Method instanceM = vDevice.getClass().getDeclaredMethod("instance");
                instanceM.setAccessible(true);
                Object vInstance = instanceM.invoke(vDevice);
                Method vkInstanceM = vInstance.getClass().getDeclaredMethod("vkInstance");
                vkInstanceM.setAccessible(true);
                org.lwjgl.vulkan.VkInstance vkInst = (org.lwjgl.vulkan.VkInstance) vkInstanceM.invoke(vInstance);
                
                if (XeSSState.capturedPhysicalDevice != null && XeSSNative.contextHandle == 0) {
                    XeSSNative.initVulkanContext(vkInst.address(), XeSSState.capturedPhysicalDevice.address(), vkDev.address());
                }
                xessInitialized = true;
            } else if (XeSSNative.contextHandle == 0 && XeSSState.capturedPhysicalDevice != null) {
                // We destroyed the context to re-initialize it
                Field deviceField = VulkanCommandEncoder.class.getDeclaredField("device");
                deviceField.setAccessible(true);
                Object vDevice = deviceField.get(this);
                Method vkDeviceM = vDevice.getClass().getDeclaredMethod("vkDevice");
                vkDeviceM.setAccessible(true);
                VkDevice vkDev = (VkDevice) vkDeviceM.invoke(vDevice);
                Method instanceM = vDevice.getClass().getDeclaredMethod("instance");
                instanceM.setAccessible(true);
                Object vInstance = instanceM.invoke(vDevice);
                Method vkInstanceM = vInstance.getClass().getDeclaredMethod("vkInstance");
                vkInstanceM.setAccessible(true);
                org.lwjgl.vulkan.VkInstance vkInst = (org.lwjgl.vulkan.VkInstance) vkInstanceM.invoke(vInstance);
                XeSSNative.initVulkanContext(vkInst.address(), XeSSState.capturedPhysicalDevice.address(), vkDev.address());
            }

            Method m = VulkanCommandEncoder.class.getDeclaredMethod("commandBuffer");
            m.setAccessible(true);
            VkCommandBuffer cb = (VkCommandBuffer) m.invoke(this);
            XeSSState.currentCommandBufferHandle = cb.address();
            
            if (XeSSState.executeThisFrame && XeSSState.xessReady) {
                try (Arena arena = Arena.ofConfined()) {
                    MemorySegment executeParams = arena.allocate(com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T);
                    executeParams.fill((byte) 0);

                    // Get the true output view (mainTarget)
                    Object outputView = null;
                    if (XeSSState.renderWidth < XeSSState.displayWidth) {
                        XeSSState.isRendering3D = false; // Disable interceptor temporarily
                        com.mojang.blaze3d.pipeline.RenderTarget trueMain = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget();
                        outputView = trueMain.getColorTextureView();
                        XeSSState.isRendering3D = true; // Re-enable
                    } else {
                        outputView = XeSSState.outputColorView;
                    }

                    if (outputView == null) {
                        System.out.println("XeSS Debug: Output view is null");
                        return;
                    }

                    // Fill texture descriptors with correct VkFormats and aspect masks
                    XeSSState.fillImageViewInfo(executeParams.asSlice(com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("colorTexture"))), XeSSState.inputColorView, 1); // VK_IMAGE_ASPECT_COLOR_BIT
                    XeSSState.fillImageViewInfo(executeParams.asSlice(com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("velocityTexture"))), XeSSState.velocityView, 1); // COLOR
                    XeSSState.fillImageViewInfo(executeParams.asSlice(com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("depthTexture"))), XeSSState.depthView, 2); // VK_IMAGE_ASPECT_DEPTH_BIT
                    XeSSState.fillImageViewInfo(executeParams.asSlice(com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("outputTexture"))), outputView, 1); // COLOR

                    executeParams.set(ValueLayout.JAVA_FLOAT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("jitterOffsetX")), 0.0f);
                    executeParams.set(ValueLayout.JAVA_FLOAT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("jitterOffsetY")), 0.0f);
                    executeParams.set(ValueLayout.JAVA_FLOAT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("exposureScale")), 1.0f);
                    executeParams.set(ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("resetHistory")), 0);
                    executeParams.set(ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("inputWidth")), XeSSState.renderWidth);
                    executeParams.set(ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_EXECUTE_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("inputHeight")), XeSSState.renderHeight);

                    int execRes = (int) XeSSNative.xessVKExecute.invokeExact(XeSSNative.contextHandle, XeSSState.currentCommandBufferHandle, executeParams);
                    if (execRes != 0) {
                        System.out.println("XeSS: Execute error in submit: " + execRes);
                    }
                } catch(Throwable t) {
                    System.out.println("XeSS: Execute exception in submit");
                    t.printStackTrace();
                }
                XeSSState.executeThisFrame = false;
            }
            
        } catch(Exception e) {
            if (!xessInitialized) {
                e.printStackTrace();
                xessInitialized = true;
            }
        }
    }
}
