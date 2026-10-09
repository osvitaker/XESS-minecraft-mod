package com.xessmod.mixin;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.xessmod.XeSSState;

@Mixin(value = GameRenderer.class, priority = 500)
public class GameRendererMixin {
    @Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
    private void xess$mainRenderTarget(CallbackInfoReturnable<RenderTarget> cir) {
        if (XeSSState.xessTarget != null && XeSSState.isRendering3D && XeSSState.renderWidth < XeSSState.displayWidth) {
            cir.setReturnValue(XeSSState.xessTarget);
        }
    }
    
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void xess$beforeRenderLevel(net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() != null) {
            XeSSState.displayWidth = mc.getWindow().getWidth();
            XeSSState.displayHeight = mc.getWindow().getHeight();
        }
        
        if (XeSSState.executeThisFrame && XeSSState.renderWidth < XeSSState.displayWidth) {
            RenderTarget main = mc.gameRenderer.mainRenderTarget();
            if (XeSSState.xessTarget == null || XeSSState.xessTarget.width != XeSSState.renderWidth || XeSSState.xessTarget.height != XeSSState.renderHeight) {
                if (XeSSState.xessTarget != null) {
                    XeSSState.xessTarget.destroyBuffers();
                }
                XeSSState.xessTarget = new TextureTarget(
                    "xessTarget",
                    XeSSState.renderWidth, 
                    XeSSState.renderHeight, 
                    main.getColorTexture().getFormat(), 
                    main.getDepthTexture().getFormat()
                );
            }
            XeSSState.isRendering3D = true;
        }
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void xess$afterRenderLevel(net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
        XeSSState.isRendering3D = false;
    }
}


