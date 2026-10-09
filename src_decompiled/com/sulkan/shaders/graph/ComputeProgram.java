/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.GpuFormat
 *  com.mojang.renderpearl.api.buffers.GpuBufferSlice
 *  com.mojang.renderpearl.api.textures.GpuSampler
 *  com.mojang.renderpearl.api.textures.GpuTexture
 *  com.mojang.renderpearl.api.textures.GpuTextureView
 *  com.mojang.renderpearl.backend.api.GpuDeviceBackend
 *  com.mojang.renderpearl.backend.vulkan.VulkanConst
 *  com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer
 *  com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler
 *  org.lwjgl.system.MemoryStack
 *  org.lwjgl.vulkan.VK10
 *  org.lwjgl.vulkan.VkClearColorValue
 *  org.lwjgl.vulkan.VkCommandBuffer
 *  org.lwjgl.vulkan.VkComputePipelineCreateInfo
 *  org.lwjgl.vulkan.VkComputePipelineCreateInfo$Buffer
 *  org.lwjgl.vulkan.VkDescriptorBufferInfo
 *  org.lwjgl.vulkan.VkDescriptorImageInfo
 *  org.lwjgl.vulkan.VkDescriptorPoolCreateInfo
 *  org.lwjgl.vulkan.VkDescriptorPoolSize
 *  org.lwjgl.vulkan.VkDescriptorPoolSize$Buffer
 *  org.lwjgl.vulkan.VkDescriptorSetAllocateInfo
 *  org.lwjgl.vulkan.VkDescriptorSetLayoutBinding
 *  org.lwjgl.vulkan.VkDescriptorSetLayoutBinding$Buffer
 *  org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo
 *  org.lwjgl.vulkan.VkDevice
 *  org.lwjgl.vulkan.VkFormatProperties
 *  org.lwjgl.vulkan.VkImageSubresourceRange
 *  org.lwjgl.vulkan.VkImageSubresourceRange$Buffer
 *  org.lwjgl.vulkan.VkMemoryBarrier
 *  org.lwjgl.vulkan.VkMemoryBarrier$Buffer
 *  org.lwjgl.vulkan.VkPhysicalDevice
 *  org.lwjgl.vulkan.VkPhysicalDeviceLimits
 *  org.lwjgl.vulkan.VkPhysicalDeviceProperties
 *  org.lwjgl.vulkan.VkPipelineLayoutCreateInfo
 *  org.lwjgl.vulkan.VkQueueFamilyProperties
 *  org.lwjgl.vulkan.VkQueueFamilyProperties$Buffer
 *  org.lwjgl.vulkan.VkShaderModuleCreateInfo
 *  org.lwjgl.vulkan.VkWriteDescriptorSet
 *  org.lwjgl.vulkan.VkWriteDescriptorSet$Buffer
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.sulkan.shaders.graph.GraphBuffers;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import com.sulkan.shaders.mixin.GraphDeviceAccessor;
import com.sulkan.shaders.runtime.NativeShaderCompiler;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.function.Function;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkClearColorValue;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkComputePipelineCreateInfo;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkFormatProperties;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.lwjgl.vulkan.VkMemoryBarrier;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceLimits;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkQueueFamilyProperties;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

final class ComputeProgram
implements AutoCloseable {
    private final VulkanDevice device;
    private final PackGraph.Pass pass;
    private long setLayout;
    private long layout;
    private long pipeline;
    private final Deque<Descriptors> availableDescriptors = new ArrayDeque<Descriptors>();
    private boolean closed;
    private final int[] groupLimits = new int[3];

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    ComputeProgram(PackGraph graph, PackGraph.Pass pass, PackFiles files) throws IOException {
        this.pass = pass;
        GpuDeviceBackend gpuDeviceBackend = ((GraphDeviceAccessor)RenderSystem.getDevice()).sulkan$backend();
        if (!(gpuDeviceBackend instanceof VulkanDevice)) {
            throw new IOException("Compute requires the Vulkan backend");
        }
        VulkanDevice vulkan = (VulkanDevice)gpuDeviceBackend;
        this.device = vulkan;
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.calloc((MemoryStack)stack);
            VK10.vkGetPhysicalDeviceProperties((VkPhysicalDevice)this.device.vkDevice().getPhysicalDevice(), (VkPhysicalDeviceProperties)properties);
            VkPhysicalDeviceLimits limits = properties.limits();
            long invocations = 1L;
            for (int axis = 0; axis < 3; ++axis) {
                int local = pass.localSize().get(axis);
                invocations *= (long)local;
                if (local > limits.maxComputeWorkGroupSize(axis)) {
                    throw new IOException("Compute local size exceeds device limit in " + pass.name());
                }
                this.groupLimits[axis] = limits.maxComputeWorkGroupCount(axis);
            }
            if (invocations > (long)limits.maxComputeWorkGroupInvocations()) {
                throw new IOException("Compute workgroup is too large for this GPU: " + pass.name());
            }
            IntBuffer familyCount = stack.ints(0);
            VK10.vkGetPhysicalDeviceQueueFamilyProperties((VkPhysicalDevice)this.device.vkDevice().getPhysicalDevice(), (IntBuffer)familyCount, null);
            VkQueueFamilyProperties.Buffer families = VkQueueFamilyProperties.calloc((int)familyCount.get(0), (MemoryStack)stack);
            VK10.vkGetPhysicalDeviceQueueFamilyProperties((VkPhysicalDevice)this.device.vkDevice().getPhysicalDevice(), (IntBuffer)familyCount, (VkQueueFamilyProperties.Buffer)families);
            if ((((VkQueueFamilyProperties)families.get(this.device.graphicsQueue().queueFamilyIndex())).queueFlags() & 2) == 0) {
                throw new IOException("Minecraft's graphics queue does not support compute");
            }
            for (String output : pass.writes()) {
                GpuFormat format = graph.resources().get(output).format();
                ComputeProgram.formatName(format);
                PackGraph.Resource resource = graph.resources().get(output);
                if (resource.depth() > 1 && (resource.fixedWidth() > limits.maxImageDimension3D() || resource.fixedHeight() > limits.maxImageDimension3D() || resource.depth() > limits.maxImageDimension3D())) {
                    throw new IOException("Volume exceeds device 3D texture limit: " + output);
                }
                VkFormatProperties support = VkFormatProperties.calloc((MemoryStack)stack);
                VK10.vkGetPhysicalDeviceFormatProperties((VkPhysicalDevice)this.device.vkDevice().getPhysicalDevice(), (int)VulkanConst.toVk((GpuFormat)format), (VkFormatProperties)support);
                if ((support.optimalTilingFeatures() & 2) != 0) continue;
                throw new IOException("GPU cannot write storage format " + String.valueOf(format));
            }
            if (pass.buffers().size() > limits.maxPerStageDescriptorStorageBuffers() || pass.buffers().size() > limits.maxDescriptorSetStorageBuffers() || pass.reads().size() > limits.maxPerStageDescriptorSamplers() || pass.reads().size() > limits.maxPerStageDescriptorSampledImages() || pass.writes().size() > limits.maxPerStageDescriptorStorageImages()) {
                throw new IOException("Pass exceeds GPU descriptor limits: " + pass.name());
            }
            int count = 1 + pass.reads().size() + pass.writes().size() + pass.buffers().size();
            VkDescriptorSetLayoutBinding.Buffer bindings = VkDescriptorSetLayoutBinding.calloc((int)count, (MemoryStack)stack);
            for (int i = 0; i < count; ++i) {
                ((VkDescriptorSetLayoutBinding)bindings.get(i)).binding(i).descriptorType(this.type(i)).descriptorCount(1).stageFlags(32);
            }
            LongBuffer handle = stack.mallocLong(1);
            ComputeProgram.check(VK10.vkCreateDescriptorSetLayout((VkDevice)this.device.vkDevice(), (VkDescriptorSetLayoutCreateInfo)VkDescriptorSetLayoutCreateInfo.calloc((MemoryStack)stack).sType$Default().pBindings(bindings), null, (LongBuffer)handle));
            this.setLayout = handle.get(0);
            ComputeProgram.check(VK10.vkCreatePipelineLayout((VkDevice)this.device.vkDevice(), (VkPipelineLayoutCreateInfo)VkPipelineLayoutCreateInfo.calloc((MemoryStack)stack).sType$Default().pSetLayouts(stack.longs(this.setLayout)), null, (LongBuffer)handle));
            this.layout = handle.get(0);
            try (NativeShaderCompiler compiler = new NativeShaderCompiler();
                 NativeShaderCompiler.ComputeModule code = compiler.compileCompute(pass.name(), ComputeProgram.source(graph, pass, files.shader(pass.compute(), graph.options())));){
                ComputeProgram.check(VK10.vkCreateShaderModule((VkDevice)this.device.vkDevice(), (VkShaderModuleCreateInfo)VkShaderModuleCreateInfo.calloc((MemoryStack)stack).sType$Default().pCode(code.code()), null, (LongBuffer)handle));
                long module = handle.get(0);
                try {
                    VkComputePipelineCreateInfo.Buffer info = VkComputePipelineCreateInfo.calloc((int)1, (MemoryStack)stack).sType$Default().layout(this.layout);
                    info.stage().sType$Default().stage(32).module(module).pName(stack.UTF8((CharSequence)"main"));
                    ComputeProgram.check(VK10.vkCreateComputePipelines((VkDevice)this.device.vkDevice(), (long)0L, (VkComputePipelineCreateInfo.Buffer)info, null, (LongBuffer)handle));
                    this.pipeline = handle.get(0);
                }
                finally {
                    VK10.vkDestroyShaderModule((VkDevice)this.device.vkDevice(), (long)module, null);
                }
            }
        }
        catch (Exception failure) {
            this.close();
            throw new IOException("Compute pass " + pass.name() + ": " + failure.getMessage(), failure);
        }
    }

    static String source(PackGraph graph, PackGraph.Pass pass, String source) {
        StringBuilder declarations = new StringBuilder("\nlayout(local_size_x=" + String.valueOf(pass.localSize().get(0)) + ",local_size_y=" + String.valueOf(pass.localSize().get(1)) + ",local_size_z=" + String.valueOf(pass.localSize().get(2)) + ") in;\n");
        declarations.append("layout(std140,set=0,binding=0) uniform SulkanFrame {\n").append("mat4 Projection; mat4 View; mat4 InverseProjection; mat4 InverseView;\nmat4 PreviousProjection; mat4 PreviousView;\nvec4 CameraDeltaAndHistoryValid; vec4 TimeDeltaFrame; vec4 ViewSizeAndInverse;\nvec4 WorldTimeWeatherDimension; vec4 SunDirectionAndRainBrightness; vec4 MoonDirectionAndPhase;\nvec4 CameraPositionHighAndFogType; vec4 CameraPositionLowAndFarPlane;\nvec4 FogColorAndStart; vec4 FogDistances; vec4 SkyColorAndStarBrightness;\nvec4 CloudOffsetAndGameTime;\nmat4 InverseHandProjection; vec4 HandProjectionValid;\n      vec4 HeldLightPositionRadius; vec4 HeldLightColor;\n      mat4 HeldLightViewProjection[6];\n").append("};\n");
        int binding = 1;
        for (Map.Entry<String, String> entry : pass.reads().entrySet()) {
            GpuFormat format = entry.getValue().startsWith("$") ? GpuFormat.RGBA8_UNORM : graph.resources().get(PackGraph.current(entry.getValue())).format();
            boolean volume = !entry.getValue().startsWith("$") && graph.resources().get(PackGraph.current(entry.getValue())).depth() > 1;
            declarations.append("layout(set=0,binding=").append(binding++).append(") uniform ").append(ComputeProgram.prefix(format)).append(volume ? "sampler3D " : "sampler2D ").append(entry.getKey()).append(";\n");
        }
        for (int i = 0; i < pass.writes().size(); ++i) {
            GpuFormat format = graph.resources().get(pass.writes().get(i)).format();
            declarations.append("layout(").append(ComputeProgram.formatName(format)).append(",set=0,binding=").append(binding++).append(") writeonly uniform ").append(ComputeProgram.prefix(format)).append(graph.resources().get(pass.writes().get(i)).depth() > 1 ? "image3D Output" : "image2D Output").append(i).append(";\n");
        }
        int end = source.indexOf(10);
        for (Map.Entry<String, PackGraph.BufferBinding> entry : pass.buffers().entrySet()) {
            declarations.append("layout(std430,set=0,binding=").append(binding++).append(") ").append(entry.getValue().write() ? "" : "readonly ").append("buffer SulkanStorage_").append(entry.getKey()).append(" { uint data[]; } ").append(entry.getKey()).append(";\n");
        }
        return source.substring(0, end + 1) + String.valueOf(declarations) + source.substring(end + 1);
    }

    private static String prefix(GpuFormat format) {
        return format.name().endsWith("_UINT") ? "u" : (format.name().endsWith("_SINT") ? "i" : "");
    }

    private static String formatName(GpuFormat format) {
        return switch (format) {
            case GpuFormat.RGBA8_UNORM -> "rgba8";
            case GpuFormat.RGBA16_FLOAT -> "rgba16f";
            case GpuFormat.RGBA32_FLOAT -> "rgba32f";
            case GpuFormat.R32_FLOAT -> "r32f";
            case GpuFormat.R32_UINT -> "r32ui";
            case GpuFormat.R16_UINT -> "r16ui";
            case GpuFormat.R8_UINT -> "r8ui";
            case GpuFormat.R32_SINT -> "r32i";
            case GpuFormat.RGBA32_UINT -> "rgba32ui";
            case GpuFormat.RGBA32_SINT -> "rgba32i";
            default -> throw new IllegalArgumentException("Unsupported native storage format " + String.valueOf(format));
        };
    }

    private int type(int binding) {
        return binding == 0 ? 6 : (binding <= this.pass.reads().size() ? 1 : (binding <= this.pass.reads().size() + this.pass.writes().size() ? 3 : 7));
    }

    void dispatch(GpuBufferSlice frame, Function<String, GpuTextureView> images, Function<String, GpuSampler> samplers, GraphBuffers buffers) {
        VulkanCommandEncoder encoder = this.device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush();){
            GpuTexture first = this.pass.dispatch().isEmpty() ? images.apply(this.pass.writes().getFirst()).texture() : null;
            int x = first == null ? this.pass.dispatch().get(0).intValue() : first.getWidth(0);
            int y = first == null ? this.pass.dispatch().get(1).intValue() : first.getHeight(0);
            int z = first == null ? this.pass.dispatch().get(2).intValue() : first.getDepthOrLayers();
            int groupsX = (x + this.pass.localSize().get(0) - 1) / this.pass.localSize().get(0);
            int groupsY = (y + this.pass.localSize().get(1) - 1) / this.pass.localSize().get(1);
            int groupsZ = (z + this.pass.localSize().get(2) - 1) / this.pass.localSize().get(2);
            if (groupsX > this.groupLimits[0] || groupsY > this.groupLimits[1] || groupsZ > this.groupLimits[2]) {
                throw new IllegalArgumentException("Compute dispatch exceeds device workgroup count");
            }
            Descriptors descriptors = this.availableDescriptors.pollFirst();
            if (descriptors == null) {
                descriptors = this.allocateDescriptors(stack);
            }
            Descriptors leased = descriptors;
            encoder.queueForDestroy(() -> {
                if (this.closed) {
                    VK10.vkDestroyDescriptorPool((VkDevice)this.device.vkDevice(), (long)leased.pool, null);
                } else {
                    this.availableDescriptors.addLast(leased);
                }
            });
            long set = descriptors.set;
            int count = 1 + this.pass.reads().size() + this.pass.writes().size() + this.pass.buffers().size();
            VkWriteDescriptorSet.Buffer writes = VkWriteDescriptorSet.calloc((int)count, (MemoryStack)stack);
            for (int i = 0; i < count; ++i) {
                ((VkWriteDescriptorSet)writes.get(i)).sType$Default().dstSet(set).dstBinding(i).descriptorType(this.type(i)).descriptorCount(1);
            }
            ((VkWriteDescriptorSet)writes.get(0)).pBufferInfo(VkDescriptorBufferInfo.calloc((int)1, (MemoryStack)stack).buffer(((VulkanGpuBuffer)frame.buffer()).vkBuffer()).offset(frame.offset()).range(frame.length()));
            int index = 1;
            for (String input : this.pass.reads().values()) {
                ((VkWriteDescriptorSet)writes.get(index++)).pImageInfo(VkDescriptorImageInfo.calloc((int)1, (MemoryStack)stack).imageLayout(1).imageView(((VulkanGpuTextureView)images.apply(input)).vkImageView()).sampler(((VulkanGpuSampler)samplers.apply(input)).vkSampler()));
            }
            for (String output : this.pass.writes()) {
                ((VkWriteDescriptorSet)writes.get(index++)).pImageInfo(VkDescriptorImageInfo.calloc((int)1, (MemoryStack)stack).imageLayout(1).imageView(((VulkanGpuTextureView)images.apply(output)).vkImageView()));
            }
            for (PackGraph.BufferBinding binding : this.pass.buffers().values()) {
                GraphBuffers.Buffer buffer = buffers.resolve(binding.resource());
                ((VkWriteDescriptorSet)writes.get(index++)).pBufferInfo(VkDescriptorBufferInfo.calloc((int)1, (MemoryStack)stack).buffer(buffer.handle()).offset(0L).range(buffer.bytes()));
            }
            VK10.vkUpdateDescriptorSets((VkDevice)this.device.vkDevice(), (VkWriteDescriptorSet.Buffer)writes, null);
            VkCommandBuffer commands = encoder.allocateAndBeginTransientCommandBuffer();
            ComputeProgram.barrier(commands, stack, 65536, 2048, 65536, 96);
            VK10.vkCmdBindPipeline((VkCommandBuffer)commands, (int)1, (long)this.pipeline);
            VK10.vkCmdBindDescriptorSets((VkCommandBuffer)commands, (int)1, (long)this.layout, (int)0, (LongBuffer)stack.longs(set), null);
            VK10.vkCmdDispatch((VkCommandBuffer)commands, (int)groupsX, (int)groupsY, (int)groupsZ);
            ComputeProgram.barrier(commands, stack, 2048, 65536, 64, 98304);
            ComputeProgram.check(VK10.vkEndCommandBuffer((VkCommandBuffer)commands));
            encoder.execute(commands);
        }
    }

    private Descriptors allocateDescriptors(MemoryStack stack) {
        VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc((int)(1 + (this.pass.reads().isEmpty() ? 0 : 1) + (this.pass.writes().isEmpty() ? 0 : 1) + (this.pass.buffers().isEmpty() ? 0 : 1)), (MemoryStack)stack);
        ((VkDescriptorPoolSize)sizes.get(0)).type(6).descriptorCount(1);
        int poolIndex = 1;
        if (!this.pass.writes().isEmpty()) {
            ((VkDescriptorPoolSize)sizes.get(poolIndex++)).type(3).descriptorCount(this.pass.writes().size());
        }
        if (!this.pass.reads().isEmpty()) {
            ((VkDescriptorPoolSize)sizes.get(poolIndex++)).type(1).descriptorCount(this.pass.reads().size());
        }
        if (!this.pass.buffers().isEmpty()) {
            ((VkDescriptorPoolSize)sizes.get(poolIndex)).type(7).descriptorCount(this.pass.buffers().size());
        }
        LongBuffer handle = stack.mallocLong(1);
        ComputeProgram.check(VK10.vkCreateDescriptorPool((VkDevice)this.device.vkDevice(), (VkDescriptorPoolCreateInfo)VkDescriptorPoolCreateInfo.calloc((MemoryStack)stack).sType$Default().maxSets(1).pPoolSizes(sizes), null, (LongBuffer)handle));
        long pool = handle.get(0);
        try {
            ComputeProgram.check(VK10.vkAllocateDescriptorSets((VkDevice)this.device.vkDevice(), (VkDescriptorSetAllocateInfo)VkDescriptorSetAllocateInfo.calloc((MemoryStack)stack).sType$Default().descriptorPool(pool).pSetLayouts(stack.longs(this.setLayout)), (LongBuffer)handle));
            return new Descriptors(pool, handle.get(0));
        }
        catch (Exception failure) {
            VK10.vkDestroyDescriptorPool((VkDevice)this.device.vkDevice(), (long)pool, null);
            throw failure;
        }
    }

    static void barrier(VkCommandBuffer buffer, MemoryStack stack, int from, int to, int writes, int reads) {
        VK10.vkCmdPipelineBarrier((VkCommandBuffer)buffer, (int)from, (int)to, (int)0, (VkMemoryBarrier.Buffer)VkMemoryBarrier.calloc((int)1, (MemoryStack)stack).sType$Default().srcAccessMask(writes).dstAccessMask(reads), null, null);
    }

    static void clearVolume(GpuTexture texture) {
        VulkanDevice device = (VulkanDevice)((GraphDeviceAccessor)RenderSystem.getDevice()).sulkan$backend();
        VulkanCommandEncoder encoder = device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush();){
            VkCommandBuffer commands = encoder.allocateAndBeginTransientCommandBuffer();
            ComputeProgram.barrier(commands, stack, 65536, 4096, 65536, 4096);
            VK10.vkCmdClearColorImage((VkCommandBuffer)commands, (long)((VulkanGpuTexture)texture).vkImage(), (int)1, (VkClearColorValue)VkClearColorValue.calloc((MemoryStack)stack), (VkImageSubresourceRange.Buffer)VkImageSubresourceRange.calloc((int)1, (MemoryStack)stack).aspectMask(1).baseMipLevel(0).levelCount(texture.getMipLevels()).baseArrayLayer(0).layerCount(1));
            ComputeProgram.barrier(commands, stack, 4096, 65536, 4096, 98304);
            ComputeProgram.check(VK10.vkEndCommandBuffer((VkCommandBuffer)commands));
            encoder.execute(commands);
        }
    }

    private static void check(int result) {
        if (result != 0) {
            throw new IllegalStateException("Vulkan compute operation failed: " + result);
        }
    }

    @Override
    public void close() {
        this.closed = true;
        for (Descriptors descriptors : this.availableDescriptors) {
            VK10.vkDestroyDescriptorPool((VkDevice)this.device.vkDevice(), (long)descriptors.pool, null);
        }
        this.availableDescriptors.clear();
        if (this.pipeline != 0L) {
            VK10.vkDestroyPipeline((VkDevice)this.device.vkDevice(), (long)this.pipeline, null);
        }
        if (this.layout != 0L) {
            VK10.vkDestroyPipelineLayout((VkDevice)this.device.vkDevice(), (long)this.layout, null);
        }
        if (this.setLayout != 0L) {
            VK10.vkDestroyDescriptorSetLayout((VkDevice)this.device.vkDevice(), (long)this.setLayout, null);
        }
        this.setLayout = 0L;
        this.layout = 0L;
        this.pipeline = 0L;
    }

    private record Descriptors(long pool, long set) {
    }
}

