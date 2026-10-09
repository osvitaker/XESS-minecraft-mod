package com.xessmod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.sulkan.shaders.graph.GraphRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.lang.foreign.*;
import com.xessmod.XeSSStructs;
import com.xessmod.XeSSNative;
import com.xessmod.XeSSState;

@Mixin(GraphRenderer.class)
public class SulkanRendererMixin {

    private static int frameCount = 0;



    private Object getInternalView(Map<String, Object[]> imagesMap, String name) {
        try {
            if (imagesMap.containsKey(name)) {
                Object[] arr = imagesMap.get(name);
                Field vField = arr[0].getClass().getDeclaredField("view");
                vField.setAccessible(true);
                return vField.get(arr[0]);
            }
        } catch(Exception e){}
        return null;
    }





    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V", remap = false), remap = false)
    private void onRenderSubmit(com.mojang.blaze3d.pipeline.RenderTarget main, CameraRenderState camera, Matrix4fc view, Object world, CallbackInfo ci) {
        frameCount++;

        if (XeSSState.xessReady) {
            int configQuality = com.xessmod.config.XeSSConfig.get().getQualityInt();
            if (configQuality != XeSSState.currentQuality || XeSSState.displayWidth != XeSSState.initWidth || XeSSState.displayHeight != XeSSState.initHeight) {
                System.out.println("XeSS Quality or Window Size changed! Reinitializing..."); XeSSNative.destroyContext();
                XeSSState.xessReady = false;
                frameCount = 1;
                XeSSState.currentQuality = configQuality;
            }
        }

        if (frameCount % 60 == 0) {
            System.out.println("XeSS Debug: frame=" + frameCount + ", quality=" + XeSSState.currentQuality + ", display=" + XeSSState.displayWidth + "x" + XeSSState.displayHeight + ", render=" + XeSSState.renderWidth + "x" + XeSSState.renderHeight);
        }

        // Frame 1: Print diagnostics
        if (frameCount == 1) {
            try {
                Object colorView = main.getColorTextureView();
                Object depthView = main.getDepthTextureView();
                Field imagesField = GraphRenderer.class.getDeclaredField("images");
                imagesField.setAccessible(true);
                Map<String, Object[]> imagesMap = (Map<String, Object[]>) imagesField.get(this);

                System.out.println("---- XESS: SULKAN TEXTURE KEYS ----");
                for (String key : imagesMap.keySet()) {
                    System.out.println("  key: " + key);
                }
                System.out.println("---- XESS TEXTURE INFO END ----");
            } catch(Throwable t) {
                t.printStackTrace();
            }
        }

        // Frame 5: Call xessVKInit
        if (frameCount == 5 && !XeSSState.xessReady && XeSSNative.contextHandle != 0) {
            int currentConfigQuality = com.xessmod.config.XeSSConfig.get().getQualityInt();
            if (currentConfigQuality == -1) {
                XeSSState.renderWidth = XeSSState.displayWidth;
                XeSSState.renderHeight = XeSSState.displayHeight;
                XeSSState.initWidth = XeSSState.displayWidth;
                XeSSState.initHeight = XeSSState.displayHeight;
                XeSSState.currentQuality = -1;
                System.out.println("XeSS: OFF mode detected. Render resolution reset to native.");
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment initParams = arena.allocate(XeSSStructs.XESS_VK_INIT_PARAMS_T);
                initParams.fill((byte) 0);
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("outputResolution"), MemoryLayout.PathElement.groupElement("x")), XeSSState.displayWidth);
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("outputResolution"), MemoryLayout.PathElement.groupElement("y")), XeSSState.displayHeight);
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("qualitySetting")), com.xessmod.config.XeSSConfig.get().getQualityInt());
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("initFlags")), 0);
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("creationNodeMask")), 1);
                initParams.set(ValueLayout.JAVA_INT, XeSSStructs.XESS_VK_INIT_PARAMS_T.byteOffset(MemoryLayout.PathElement.groupElement("visibleNodeMask")), 1);

                System.out.println("XeSS: Calling xessVKInit...");
                int res = (int) XeSSNative.xessVKInit.invokeExact(XeSSNative.contextHandle, initParams);
                System.out.println("XeSS: xessVKInit result: " + res);
                if (res == 0) {
                    XeSSState.currentQuality = com.xessmod.config.XeSSConfig.get().getQualityInt();
                    
                    // Manually calculate optimal resolution based on known XeSS scale factors
                    int q = XeSSState.currentQuality;
                    double scale = 1.0;
                    if (q == 100) scale = 3.0;
                    else if (q == 101) scale = 2.0;
                    else if (q == 102) scale = 1.7;
                    else if (q == 103) scale = 1.5;
                    else if (q == 104) scale = 1.3;
                    else if (q == 105) scale = 1.15;
                    
                    XeSSState.renderWidth = (int) (XeSSState.displayWidth / scale);
                    XeSSState.renderHeight = (int) (XeSSState.displayHeight / scale);
                    System.out.println("XeSS: Optimal input resolution calculated: " + XeSSState.renderWidth + "x" + XeSSState.renderHeight);

                    XeSSState.initWidth = XeSSState.displayWidth;
                    XeSSState.initHeight = XeSSState.displayHeight;
                    XeSSState.xessReady = true;
                    System.out.println("XeSS: READY! Execute will start on next frames.");
                }
            } catch(Throwable t) {
                System.out.println("XeSS: xessVKInit FAILED:");
                t.printStackTrace();
            }
        }

        // Frame 10+: Execute XeSS every frame
        if (frameCount >= 10 && XeSSState.xessReady) {
            try {
                Field imagesField = GraphRenderer.class.getDeclaredField("images");
                imagesField.setAccessible(true);
                Map<String, Object[]> imagesMap = (Map<String, Object[]>) imagesField.get(this);

                XeSSState.inputColorView = getInternalView(imagesMap, "display");
                XeSSState.velocityView = getInternalView(imagesMap, "surface.data");
                Field sceneCaptureField = GraphRenderer.class.getDeclaredField("sceneCapture");
                sceneCaptureField.setAccessible(true);
                Object sceneCapture = sceneCaptureField.get(this);
                java.lang.reflect.Method viewMethod = sceneCapture.getClass().getDeclaredMethod("view", String.class);
                viewMethod.setAccessible(true);
                XeSSState.depthView = viewMethod.invoke(sceneCapture, "$depth");
                
                XeSSState.outputColorView = main.getColorTextureView();
                XeSSState.executeThisFrame = true;
            } catch(Throwable t) {
                if (frameCount <= 15) {
                    System.out.println("XeSS: Texture extraction exception on frame " + frameCount);
                    t.printStackTrace();
                }
                XeSSState.executeThisFrame = false;
            }
        }
    }

    @Inject(method = "canPresentDirectly", at = @At("HEAD"), cancellable = true, remap = false)
    private static void onCanPresentDirectly(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}



