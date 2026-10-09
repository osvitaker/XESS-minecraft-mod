package com.xessmod;

import org.lwjgl.vulkan.VkPhysicalDevice;

public class XeSSState {
    public static VkPhysicalDevice capturedPhysicalDevice;
    public static long currentCommandBufferHandle = 0;
    
    public static int displayWidth = 1920;
    public static int displayHeight = 1080;
    public static int renderWidth = 1920;
    public static int renderHeight = 1080;
    public static boolean resolutionNeedsUpdate = true;
    public static boolean xessReady = false;
    public static int currentQuality = -1;
    public static int initWidth = 1920;
    public static int initHeight = 1080;
    
    // Texture views for execution
    public static Object inputColorView = null;
    public static Object outputColorView = null;
    public static Object velocityView = null;
    public static Object depthView = null;
    public static boolean executeThisFrame = false;
    public static com.mojang.blaze3d.pipeline.RenderTarget xessTarget = null;
    public static boolean isRendering3D = false;

    // Map GpuFormat name to VkFormat enum value
    private static int gpuFormatToVkFormat(String formatName) {
        return switch (formatName) {
            case "RGBA8_UNORM" -> 37;       // VK_FORMAT_R8G8B8A8_UNORM
            case "RGBA8_SRGB" -> 43;        // VK_FORMAT_R8G8B8A8_SRGB
            case "BGRA8_UNORM" -> 44;       // VK_FORMAT_B8G8R8A8_UNORM
            case "RGBA16_FLOAT" -> 97;      // VK_FORMAT_R16G16B16A16_SFLOAT
            case "RG16_FLOAT" -> 83;        // VK_FORMAT_R16G16_SFLOAT
            case "RG32_UINT" -> 105;        // VK_FORMAT_R32G32_UINT
            case "RG32_FLOAT" -> 103;       // VK_FORMAT_R32G32_SFLOAT
            case "R32_FLOAT" -> 100;        // VK_FORMAT_R32_SFLOAT
            case "D32_FLOAT" -> 126;        // VK_FORMAT_D32_SFLOAT
            case "D24_UNORM_S8_UINT" -> 129;// VK_FORMAT_D24_UNORM_S8_UINT
            case "R16_FLOAT" -> 76;         // VK_FORMAT_R16_SFLOAT
            case "R8_UNORM" -> 9;           // VK_FORMAT_R8_UNORM
            default -> 37;                  // fallback to R8G8B8A8_UNORM
        };
    }

    public static void fillImageViewInfo(java.lang.foreign.MemorySegment struct, Object viewObj, int aspectMask) throws Exception {
        if (viewObj == null) {
            struct.fill((byte) 0);
            return;
        }
        java.lang.reflect.Method texMethod = viewObj.getClass().getMethod("texture");
        texMethod.setAccessible(true);
        Object textureObj = texMethod.invoke(viewObj);

        long vkImage = (Long) textureObj.getClass().getMethod("vkImage").invoke(textureObj);
        long vkImageView = (Long) viewObj.getClass().getMethod("vkImageView").invoke(viewObj);
        int width = (int) textureObj.getClass().getMethod("getWidth", int.class).invoke(textureObj, 0);
        int height = (int) textureObj.getClass().getMethod("getHeight", int.class).invoke(textureObj, 0);
        String formatName = ((Enum) textureObj.getClass().getMethod("getFormat").invoke(textureObj)).name();
        int vkFormat = gpuFormatToVkFormat(formatName);

        struct.set(java.lang.foreign.ValueLayout.JAVA_LONG, com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("imageView")), vkImageView);
        struct.set(java.lang.foreign.ValueLayout.JAVA_LONG, com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("image")), vkImage);
        struct.set(java.lang.foreign.ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("format")), vkFormat);
        struct.set(java.lang.foreign.ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("width")), width);
        struct.set(java.lang.foreign.ValueLayout.JAVA_INT, com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("height")), height);

        // subresourceRange
        java.lang.foreign.MemorySegment subresource = struct.asSlice(com.xessmod.XeSSStructs.XESS_VK_IMAGE_VIEW_INFO.byteOffset(java.lang.foreign.MemoryLayout.PathElement.groupElement("subresourceRange")));
        subresource.set(java.lang.foreign.ValueLayout.JAVA_INT, 0, aspectMask); // aspectMask (1=COLOR, 2=DEPTH)
        subresource.set(java.lang.foreign.ValueLayout.JAVA_INT, 4, 0);  // baseMipLevel
        subresource.set(java.lang.foreign.ValueLayout.JAVA_INT, 8, 1);  // levelCount
        subresource.set(java.lang.foreign.ValueLayout.JAVA_INT, 12, 0); // baseArrayLayer
        subresource.set(java.lang.foreign.ValueLayout.JAVA_INT, 16, 1); // layerCount
    }
}
