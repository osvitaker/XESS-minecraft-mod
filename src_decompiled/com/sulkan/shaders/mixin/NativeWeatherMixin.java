/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  com.mojang.renderpearl.api.commands.RenderPass
 *  com.mojang.renderpearl.api.textures.GpuTextureView
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.renderer.WeatherEffectRenderer
 *  net.minecraft.client.renderer.state.level.WeatherRenderState
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package com.sulkan.shaders.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.graph.SceneRenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={WeatherEffectRenderer.class})
public abstract class NativeWeatherMixin {
    @Unique
    private boolean sulkan$renderingWeather;

    @Inject(method={"render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$weatherLayer(WeatherRenderState state, RenderPass original, CallbackInfo ci) {
        GpuTextureView weather = NativePackRuntime.weatherView();
        if (weather == null || this.sulkan$renderingWeather) {
            return;
        }
        ci.cancel();
        SceneRenderPass.outside(() -> {
            GpuTextureView depth = Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Sulkan weather", weather, Optional.empty(), depth, OptionalDouble.empty());){
                this.sulkan$renderingWeather = true;
                ((WeatherEffectRenderer)this).render(state, pass);
            }
            finally {
                this.sulkan$renderingWeather = false;
            }
        });
    }
}

