/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.pipeline.ShaderSource
 *  com.mojang.renderpearl.api.pipeline.ShaderType
 *  com.mojang.renderpearl.backend.api.SpvModule
 *  com.mojang.renderpearl.frontend.shaders.GlslCompiler
 *  com.mojang.renderpearl.util.ShaderCompileException
 *  net.minecraft.client.renderer.ShaderDefines
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 */
package com.sulkan.shaders.mixin;

import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.backend.api.SpvModule;
import com.mojang.renderpearl.frontend.shaders.GlslCompiler;
import com.mojang.renderpearl.util.ShaderCompileException;
import com.sulkan.shaders.graph.GraphShaderSources;
import com.sulkan.shaders.runtime.NativeShaderCompiler;
import com.sulkan.shaders.runtime.NativeShaderPreprocessor;
import net.minecraft.client.renderer.ShaderDefines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={GlslCompiler.class})
public abstract class VulkanDeviceShaderCompilerMixin {
    @Inject(method={"compileToSpv"}, at={@At(value="HEAD")}, cancellable=true)
    private void sulkan$compileNative(String name, String source, ShaderType type, ShaderDefines defines, ShaderSource sources, CallbackInfoReturnable<SpvModule> cir) throws ShaderCompileException {
        GraphShaderSources.NativeSources nativeSources;
        if (!(sources instanceof GraphShaderSources.NativeSources) || !(nativeSources = (GraphShaderSources.NativeSources)sources).isNative(type)) {
            return;
        }
        try (NativeShaderCompiler compiler = new NativeShaderCompiler();){
            cir.setReturnValue((Object)compiler.compile(name, NativeShaderPreprocessor.injectDefines(source, defines), type));
        }
    }
}

