/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.textures.GpuTexture
 *  com.mojang.renderpearl.backend.vulkan.VulkanConst
 *  org.lwjgl.system.MemoryStack
 *  org.lwjgl.vulkan.VK10
 *  org.lwjgl.vulkan.VkCommandBuffer
 *  org.lwjgl.vulkan.VkFormatProperties
 *  org.lwjgl.vulkan.VkImageBlit
 *  org.lwjgl.vulkan.VkImageBlit$Buffer
 *  org.lwjgl.vulkan.VkPhysicalDevice
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.sulkan.shaders.graph.ComputeProgram;
import com.sulkan.shaders.mixin.GraphDeviceAccessor;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkPhysicalDevice;

final class GraphMipmaps {
    GraphMipmaps() {
    }

    static int filter(GpuFormat format) {
        VulkanDevice device = (VulkanDevice)((GraphDeviceAccessor)RenderSystem.getDevice()).sulkan$backend();
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkFormatProperties properties = VkFormatProperties.calloc((MemoryStack)stack);
            VK10.vkGetPhysicalDeviceFormatProperties((VkPhysicalDevice)device.vkDevice().getPhysicalDevice(), (int)VulkanConst.toVk((GpuFormat)format), (VkFormatProperties)properties);
            int features = properties.optimalTilingFeatures();
            int required = 3072;
            if ((features & required) != required) {
                throw new IllegalArgumentException("GPU cannot generate mipmaps for " + String.valueOf(format));
            }
            int n = (features & 0x1000) != 0 ? 1 : 0;
            return n;
        }
    }

    static void generate(GpuTexture texture, int filter) {
        if (texture.getMipLevels() <= 1) {
            return;
        }
        VulkanDevice device = (VulkanDevice)((GraphDeviceAccessor)RenderSystem.getDevice()).sulkan$backend();
        VulkanCommandEncoder encoder = device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkCommandBuffer commands = encoder.allocateAndBeginTransientCommandBuffer();
            ComputeProgram.barrier(commands, stack, 65536, 4096, 65536, 6144);
            int w = texture.getWidth(0);
            int h = texture.getHeight(0);
            int d = texture.getDepthOrLayers();
            long image = ((VulkanGpuTexture)texture).vkImage();
            VkImageBlit.Buffer region = VkImageBlit.calloc((int)1, (MemoryStack)stack);
            for (int mip = 1; mip < texture.getMipLevels(); ++mip) {
                int nextW = Math.max(1, w / 2);
                int nextH = Math.max(1, h / 2);
                int nextD = Math.max(1, d / 2);
                region.srcSubresource().aspectMask(1).mipLevel(mip - 1).baseArrayLayer(0).layerCount(1);
                region.dstSubresource().aspectMask(1).mipLevel(mip).baseArrayLayer(0).layerCount(1);
                region.srcOffsets(1).set(w, h, d);
                region.dstOffsets(1).set(nextW, nextH, nextD);
                VK10.vkCmdBlitImage((VkCommandBuffer)commands, (long)image, (int)1, (long)image, (int)1, (VkImageBlit.Buffer)region, (int)filter);
                ComputeProgram.barrier(commands, stack, 4096, 4096, 4096, 6144);
                w = nextW;
                h = nextH;
                d = nextD;
            }
            ComputeProgram.barrier(commands, stack, 4096, 65536, 4096, 98304);
            if (VK10.vkEndCommandBuffer((VkCommandBuffer)commands) != 0) {
                throw new IllegalStateException("Cannot finish mip generation commands");
            }
            encoder.execute(commands);
        }
    }
}

