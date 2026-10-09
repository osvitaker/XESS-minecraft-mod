/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  org.lwjgl.PointerBuffer
 *  org.lwjgl.system.MemoryStack
 *  org.lwjgl.util.vma.Vma
 *  org.lwjgl.util.vma.VmaAllocationCreateInfo
 *  org.lwjgl.vulkan.VK10
 *  org.lwjgl.vulkan.VkBufferCreateInfo
 *  org.lwjgl.vulkan.VkCommandBuffer
 *  org.lwjgl.vulkan.VkPhysicalDevice
 *  org.lwjgl.vulkan.VkPhysicalDeviceProperties
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.sulkan.shaders.graph.ComputeProgram;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.mixin.GraphDeviceAccessor;
import java.io.IOException;
import java.nio.LongBuffer;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

final class GraphBuffers
implements AutoCloseable {
    private final VulkanDevice device;
    private final Map<String, Buffer[]> buffers = new LinkedHashMap<String, Buffer[]>();
    private int parity;

    GraphBuffers(PackGraph graph) throws IOException {
        this.device = (VulkanDevice)((GraphDeviceAccessor)RenderSystem.getDevice()).sulkan$backend();
        LinkedHashSet used = new LinkedHashSet();
        graph.schedule().forEach(pass -> pass.buffers().values().forEach(binding -> used.add(PackGraph.current(binding.resource()))));
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.calloc((MemoryStack)stack);
            VK10.vkGetPhysicalDeviceProperties((VkPhysicalDevice)this.device.vkDevice().getPhysicalDevice(), (VkPhysicalDeviceProperties)properties);
            for (String name : used) {
                PackGraph.Buffer definition = graph.buffers().get(name);
                if (definition.bytes() > Integer.toUnsignedLong(properties.limits().maxStorageBufferRange()) || definition.bytes() > RenderSystem.getDevice().getDeviceInfo().limits().maxMemoryAllocationSize()) {
                    throw new IOException("Storage buffer exceeds GPU limit: " + name);
                }
                Buffer[] pair = new Buffer[definition.history() ? 2 : 1];
                this.buffers.put(name, pair);
                for (int i = 0; i < pair.length; ++i) {
                    LongBuffer handle = stack.mallocLong(1);
                    PointerBuffer allocation = stack.mallocPointer(1);
                    int result = Vma.vmaCreateBuffer((long)this.device.vma(), (VkBufferCreateInfo)VkBufferCreateInfo.calloc((MemoryStack)stack).sType$Default().size(definition.bytes()).usage(34).sharingMode(0), (VmaAllocationCreateInfo)VmaAllocationCreateInfo.calloc((MemoryStack)stack).usage(8), (LongBuffer)handle, (PointerBuffer)allocation, null);
                    if (result != 0) {
                        throw new IOException("Cannot allocate storage buffer " + name + ": Vulkan " + result);
                    }
                    pair[i] = new Buffer(handle.get(0), allocation.get(0), definition.bytes());
                }
            }
        }
        catch (Exception failure) {
            this.close();
            throw new IOException("Storage buffers: " + failure.getMessage(), failure);
        }
    }

    Buffer resolve(String name) {
        Buffer[] pair;
        return pair[(pair = this.buffers.get(PackGraph.current(name))).length == 1 ? 0 : (PackGraph.previous(name) ? this.parity ^ 1 : this.parity)];
    }

    void beginFrame(int parity, boolean reset) {
        this.parity = parity;
        if (this.buffers.isEmpty()) {
            return;
        }
        VulkanCommandEncoder encoder = this.device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkCommandBuffer commands = encoder.allocateAndBeginTransientCommandBuffer();
            ComputeProgram.barrier(commands, stack, 65536, 4096, 98304, 4096);
            Iterator<Buffer[]> iterator = this.buffers.values().iterator();
            while (iterator.hasNext()) {
                Buffer[] pair;
                Buffer current = pair[(pair = iterator.next()).length == 1 ? 0 : parity];
                VK10.vkCmdFillBuffer((VkCommandBuffer)commands, (long)current.handle, (long)0L, (long)current.bytes, (int)0);
                if (!reset || pair.length != 2) continue;
                VK10.vkCmdFillBuffer((VkCommandBuffer)commands, (long)pair[parity ^ 1].handle, (long)0L, (long)pair[parity ^ 1].bytes, (int)0);
            }
            ComputeProgram.barrier(commands, stack, 4096, 2048, 4096, 96);
            if (VK10.vkEndCommandBuffer((VkCommandBuffer)commands) != 0) {
                throw new IllegalStateException("Cannot finish buffer clear commands");
            }
            encoder.execute(commands);
        }
    }

    @Override
    public void close() {
        for (Buffer[] pair : this.buffers.values()) {
            for (Buffer buffer : pair) {
                if (buffer == null) continue;
                Vma.vmaDestroyBuffer((long)this.device.vma(), (long)buffer.handle, (long)buffer.allocation);
            }
        }
        this.buffers.clear();
    }

    record Buffer(long handle, long allocation, long bytes) {
    }
}

