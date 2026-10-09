/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.renderpearl.api.pipeline.ShaderType
 *  com.mojang.renderpearl.frontend.shaders.SPIRVModule
 *  com.mojang.renderpearl.util.ShaderCompileException
 *  org.lwjgl.system.MemoryUtil
 *  org.lwjgl.util.shaderc.Shaderc
 */
package com.sulkan.shaders.runtime;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.frontend.shaders.SPIRVModule;
import com.mojang.renderpearl.util.ShaderCompileException;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;

public final class NativeShaderCompiler
implements AutoCloseable {
    private static final int VULKAN_1_2 = 0x402000;
    private static final String ENTITY_GEOMETRY_SHADER = "entity_shadow_";
    private static final String SODIUM_TERRAIN_SHADER = "sodium_terrain_";
    private final long compiler = Shaderc.shaderc_compiler_initialize();
    private final long options;
    private boolean closed;

    public NativeShaderCompiler() {
        if (this.compiler == 0L) {
            throw new IllegalStateException("Unable to initialize Sulkan's native shader compiler");
        }
        this.options = Shaderc.shaderc_compile_options_initialize();
        if (this.options == 0L) {
            Shaderc.shaderc_compiler_release((long)this.compiler);
            throw new IllegalStateException("Unable to allocate Sulkan's shader compiler options");
        }
        Shaderc.shaderc_compile_options_set_target_env((long)this.options, (int)0, (int)0x402000);
        Shaderc.shaderc_compile_options_set_auto_bind_uniforms((long)this.options, (boolean)true);
        Shaderc.shaderc_compile_options_set_auto_map_locations((long)this.options, (boolean)true);
        Shaderc.shaderc_compile_options_set_generate_debug_info((long)this.options);
        Shaderc.shaderc_compile_options_set_preserve_bindings((long)this.options, (boolean)true);
        Shaderc.shaderc_compile_options_set_optimization_level((long)this.options, (int)2);
    }

    public SPIRVModule compile(String name, String source, ShaderType type) throws ShaderCompileException {
        if (this.closed) {
            throw new IllegalStateException("Shader compiler is closed");
        }
        int optimizationLevel = NativeShaderCompiler.requiresStableGeometryInterface(name) ? 0 : 2;
        Shaderc.shaderc_compile_options_set_optimization_level((long)this.options, (int)optimizationLevel);
        int kind = type == ShaderType.FRAGMENT ? 1 : 0;
        long result = Shaderc.shaderc_compile_into_spv((long)this.compiler, (CharSequence)source, (int)kind, (CharSequence)name, (CharSequence)"main", (long)this.options);
        if (result == 0L) {
            throw new ShaderCompileException("Shader compiler could not allocate a result for " + name);
        }
        try {
            int status = Shaderc.shaderc_result_get_compilation_status((long)result);
            if (status != 0) {
                throw new ShaderCompileException(Shaderc.shaderc_result_get_error_message((long)result));
            }
            ByteBuffer spirv = Shaderc.shaderc_result_get_bytes((long)result);
            if (spirv == null || spirv.remaining() == 0) {
                throw new ShaderCompileException("Shader compiler produced no SPIR-V for " + name);
            }
            ByteBuffer copy = MemoryUtil.memCalloc((int)spirv.remaining());
            MemoryUtil.memCopy((ByteBuffer)spirv, (ByteBuffer)copy);
            try {
                SPIRVModule sPIRVModule = new SPIRVModule(copy, type);
                return sPIRVModule;
            }
            catch (Throwable failure) {
                MemoryUtil.memFree((ByteBuffer)copy);
                throw failure;
            }
        }
        finally {
            Shaderc.shaderc_result_release((long)result);
        }
    }

    private static boolean requiresStableGeometryInterface(String name) {
        return name.contains(ENTITY_GEOMETRY_SHADER) || name.contains(SODIUM_TERRAIN_SHADER) || name.contains("native_geometry");
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public ComputeModule compileCompute(String name, String source) throws ShaderCompileException {
        if (this.closed) {
            throw new IllegalStateException("Shader compiler is closed");
        }
        Shaderc.shaderc_compile_options_set_optimization_level((long)this.options, (int)2);
        long result = Shaderc.shaderc_compile_into_spv((long)this.compiler, (CharSequence)source, (int)2, (CharSequence)name, (CharSequence)"main", (long)this.options);
        if (result == 0L) {
            throw new ShaderCompileException("Could not allocate compute compilation result");
        }
        try {
            if (Shaderc.shaderc_result_get_compilation_status((long)result) != 0) {
                throw new ShaderCompileException(Shaderc.shaderc_result_get_error_message((long)result));
            }
            ByteBuffer sourceBytes = Shaderc.shaderc_result_get_bytes((long)result);
            if (sourceBytes == null || !sourceBytes.hasRemaining()) {
                throw new ShaderCompileException("Empty compute module");
            }
            ByteBuffer copy = MemoryUtil.memAlloc((int)sourceBytes.remaining());
            copy.put(sourceBytes.duplicate()).flip();
            ComputeModule computeModule = new ComputeModule(copy);
            return computeModule;
        }
        finally {
            Shaderc.shaderc_result_release((long)result);
        }
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        Shaderc.shaderc_compile_options_release((long)this.options);
        Shaderc.shaderc_compiler_release((long)this.compiler);
    }

    public static final class ComputeModule
    implements AutoCloseable {
        private ByteBuffer code;

        private ComputeModule(ByteBuffer code) {
            this.code = code;
        }

        public ByteBuffer code() {
            if (this.code == null) {
                throw new IllegalStateException("Module is closed");
            }
            return this.code;
        }

        @Override
        public void close() {
            if (this.code != null) {
                MemoryUtil.memFree((ByteBuffer)this.code);
                this.code = null;
            }
        }
    }
}

