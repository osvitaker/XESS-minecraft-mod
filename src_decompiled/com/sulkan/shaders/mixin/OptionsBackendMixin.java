/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Options
 *  net.minecraft.client.PreferredGraphicsApi
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={Options.class})
public abstract class OptionsBackendMixin {
    @Inject(method={"<init>"}, at={@At(value="RETURN")})
    private void sulkan$preferVulkanOnCleanStartup(CallbackInfo ci) {
        Options options = (Options)this;
        if (options.startedCleanly && options.preferredGraphicsBackend().get() == PreferredGraphicsApi.DEFAULT) {
            options.preferredGraphicsBackend().set((Object)PreferredGraphicsApi.VULKAN);
        }
    }
}

