package com.xessmod;

import java.lang.foreign.*;

public class XeSSStructs {
    public static final MemoryLayout XESS_2D_T = MemoryLayout.structLayout(
        ValueLayout.JAVA_INT.withName("x"),
        ValueLayout.JAVA_INT.withName("y")
    ).withName("xess_2d_t");

    public static final MemoryLayout XESS_VK_INIT_PARAMS_T = MemoryLayout.structLayout(
        XESS_2D_T.withName("outputResolution"),        // xess_2d_t (8 bytes)
        ValueLayout.JAVA_INT.withName("qualitySetting"), // xess_quality_settings_t (4 bytes)
        ValueLayout.JAVA_INT.withName("initFlags"),      // uint32_t (4 bytes)
        ValueLayout.JAVA_INT.withName("creationNodeMask"), // uint32_t (4 bytes)
        ValueLayout.JAVA_INT.withName("visibleNodeMask"),  // uint32_t (4 bytes)
        ValueLayout.JAVA_LONG.withName("tempBufferHeap"),  // VkDeviceMemory (8 bytes)
        ValueLayout.JAVA_LONG.withName("bufferHeapOffset"), // uint64_t (8 bytes)
        ValueLayout.JAVA_LONG.withName("tempTextureHeap"), // VkDeviceMemory (8 bytes)
        ValueLayout.JAVA_LONG.withName("textureHeapOffset"), // uint64_t (8 bytes)
        ValueLayout.JAVA_LONG.withName("pipelineCache")    // VkPipelineCache (8 bytes)
    ).withName("xess_vk_init_params_t");

    public static final MemoryLayout XESS_VK_IMAGE_VIEW_INFO = MemoryLayout.structLayout(
        ValueLayout.JAVA_LONG.withName("imageView"),
        ValueLayout.JAVA_LONG.withName("image"),
        MemoryLayout.structLayout(
            ValueLayout.JAVA_INT.withName("aspectMask"),
            ValueLayout.JAVA_INT.withName("baseMipLevel"),
            ValueLayout.JAVA_INT.withName("levelCount"),
            ValueLayout.JAVA_INT.withName("baseArrayLayer"),
            ValueLayout.JAVA_INT.withName("layerCount")
        ).withName("subresourceRange"),
        ValueLayout.JAVA_INT.withName("format"),
        ValueLayout.JAVA_INT.withName("width"),
        ValueLayout.JAVA_INT.withName("height")
    ).withName("xess_vk_image_view_info");

    public static final MemoryLayout XESS_VK_EXECUTE_PARAMS_T = MemoryLayout.structLayout(
        XESS_VK_IMAGE_VIEW_INFO.withName("colorTexture"),
        XESS_VK_IMAGE_VIEW_INFO.withName("velocityTexture"),
        XESS_VK_IMAGE_VIEW_INFO.withName("depthTexture"),
        XESS_VK_IMAGE_VIEW_INFO.withName("exposureScaleTexture"),
        XESS_VK_IMAGE_VIEW_INFO.withName("responsivePixelMaskTexture"),
        XESS_VK_IMAGE_VIEW_INFO.withName("outputTexture"),
        ValueLayout.JAVA_FLOAT.withName("jitterOffsetX"),
        ValueLayout.JAVA_FLOAT.withName("jitterOffsetY"),
        ValueLayout.JAVA_FLOAT.withName("exposureScale"),
        ValueLayout.JAVA_INT.withName("resetHistory"),
        ValueLayout.JAVA_INT.withName("inputWidth"),
        ValueLayout.JAVA_INT.withName("inputHeight"),
        XESS_2D_T.withName("inputColorBase"),
        XESS_2D_T.withName("inputMotionVectorBase"),
        XESS_2D_T.withName("inputDepthBase"),
        XESS_2D_T.withName("inputResponsiveMaskBase"),
        XESS_2D_T.withName("reserved0"),
        XESS_2D_T.withName("outputColorBase")
    ).withName("xess_vk_execute_params_t");
}
