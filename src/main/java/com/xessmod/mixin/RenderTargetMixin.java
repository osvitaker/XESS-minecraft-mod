package com.xessmod.mixin;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.xessmod.XeSSState;

@Mixin(RenderTarget.class)
public class RenderTargetMixin {
    @Inject(method = "blitToScreen(II)V", at = @At("HEAD"), cancellable = true)
    private void onBlitToScreen(int width, int height, CallbackInfo ci) {
        if ((Object) this == XeSSState.xessTarget) {
            ci.cancel();
        }
    }
    
    @Inject(method = "blitToScreen(IIZ)V", at = @At("HEAD"), cancellable = true)
    private void onBlitToScreenBlend(int width, int height, boolean disableBlend, CallbackInfo ci) {
        if ((Object) this == XeSSState.xessTarget) {
            ci.cancel();
        }
    }
}
