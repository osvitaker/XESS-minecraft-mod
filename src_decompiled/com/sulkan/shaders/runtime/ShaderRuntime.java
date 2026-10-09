/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.logging.LogUtils
 *  net.minecraft.client.Minecraft
 *  org.slf4j.Logger
 */
package com.sulkan.shaders.runtime;

import com.mojang.logging.LogUtils;
import com.sulkan.shaders.config.ShaderConfig;
import com.sulkan.shaders.graph.GraphRenderer;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.pack.LegacyPackMigration;
import com.sulkan.shaders.pack.ShaderPackScanner;
import com.sulkan.shaders.render.shadow.DirectionalShadowPipelines;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.render.shadow.SodiumShadowTerrainRenderer;
import com.sulkan.shaders.render.shadow.SodiumTerrainShadowPipelines;
import com.sulkan.shaders.runtime.BackendStatus;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

public final class ShaderRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static ShaderConfig config = new ShaderConfig();
    private static List<ShaderPackScanner.AvailableShaderPack> packs = List.of();
    private static volatile boolean resourceReloading;

    private ShaderRuntime() {
    }

    public static void init() {
        config = ShaderConfig.load();
        ShaderPackScanner.ensureShaderPackDirectory();
        packs = ShaderPackScanner.listAvailablePacks();
        if (!ShaderPackScanner.isKnownPackId(config.selectedPackId(), packs)) {
            config = config.withSelection(config.enabled(), "__builtin__");
            config.save();
        }
    }

    public static void bootstrap(Minecraft minecraft) {
        ShaderRuntime.applyConfig(minecraft, config, true).whenComplete((ignored, failure) -> {
            if (failure != null) {
                LOGGER.error("Failed to load the selected Sulkan shader pack", failure);
            }
        });
        if (!BackendStatus.vulkanActive()) {
            LOGGER.warn("Sulkan shaders paused: Minecraft is using a non-Vulkan backend. See Video Settings to select Vulkan and restart; unsupported devices can continue with OpenGL.");
        }
        LOGGER.info("Sulkan Shaders bootstrap complete: enabled={}, selectedPack={}, externalPacks={}", new Object[]{config.enabled(), config.selectedPackId(), packs.size()});
    }

    public static ShaderConfig config() {
        return config;
    }

    public static List<ShaderPackScanner.AvailableShaderPack> packs() {
        return packs;
    }

    public static boolean shadersEnabled() {
        return config.enabled() && BackendStatus.vulkanActive();
    }

    public static boolean resourceReloading() {
        return resourceReloading;
    }

    public static void reloadPacks() {
        packs = ShaderPackScanner.listAvailablePacks();
    }

    public static CompletableFuture<Void> applySelection(Minecraft minecraft, boolean enabled, String selectedPackId) {
        ShaderRuntime.reloadPacks();
        String normalizedPackId = ShaderRuntime.normalizePackId(selectedPackId);
        return ShaderRuntime.applyConfig(minecraft, config.withSelection(enabled, normalizedPackId), true);
    }

    public static CompletableFuture<Void> applyConfig(Minecraft minecraft, ShaderConfig nextConfig, boolean forcePackRebuild) {
        if (resourceReloading) {
            return CompletableFuture.failedFuture(new IllegalStateException("A shader reload is already in progress"));
        }
        ShaderConfig previousConfig = config;
        GraphRenderer candidate = null;
        try {
            GraphRenderer prepared = candidate = NativePackRuntime.prepare(nextConfig);
            return ShaderRuntime.applyConfigInternal(minecraft, nextConfig, forcePackRebuild).whenComplete((ignored, failure) -> {
                if (failure == null) {
                    NativePackRuntime.activate(prepared, nextConfig.selectedPackId());
                } else {
                    if (prepared != null) {
                        prepared.close();
                    }
                    config = previousConfig;
                    config.save();
                }
            });
        }
        catch (Exception failure2) {
            if (candidate != null) {
                candidate.close();
            }
            resourceReloading = false;
            config = previousConfig;
            LOGGER.error("Failed to apply Sulkan shader settings", (Throwable)failure2);
            return CompletableFuture.failedFuture(failure2);
        }
    }

    private static CompletableFuture<Void> applyConfigInternal(Minecraft minecraft, ShaderConfig nextConfig, boolean forcePackRebuild) {
        config = nextConfig;
        boolean reloadRequired = LegacyPackMigration.detach(minecraft);
        boolean bl = forcePackRebuild && ShaderRuntime.shadersEnabled();
        config.save();
        minecraft.options.save();
        if (!(reloadRequired |= bl)) {
            ShaderRuntime.invalidateTerrainRenderer(minecraft);
            return CompletableFuture.completedFuture(null);
        }
        resourceReloading = true;
        ShaderRuntime.closeReloadableResources();
        return minecraft.reloadResourcePacks().handleAsync((ignored, throwable) -> {
            try {
                ShaderRuntime.invalidateTerrainRenderer(minecraft);
                if (throwable != null) {
                    throw new CompletionException((Throwable)throwable);
                }
                Void void_ = null;
                return void_;
            }
            finally {
                resourceReloading = false;
            }
        }, (Executor)minecraft);
    }

    public static void close() {
        NativePackRuntime.close();
        DirectionalShadowPipelines.close();
        DirectionalShadowRenderer.close();
        SodiumShadowTerrainRenderer.close();
        SodiumTerrainShadowPipelines.close();
        packs = List.of();
    }

    private static void closeReloadableResources() {
        DirectionalShadowPipelines.close();
        DirectionalShadowRenderer.close();
        SodiumShadowTerrainRenderer.close();
        SodiumTerrainShadowPipelines.close();
    }

    private static void invalidateTerrainRenderer(Minecraft minecraft) {
        NativePackRuntime.requestGeometryRebuild();
    }

    private static String normalizePackId(String selectedPackId) {
        if (selectedPackId == null || selectedPackId.isBlank() || "__builtin__".equals(selectedPackId)) {
            return "__builtin__";
        }
        return ShaderRuntime.findPack(selectedPackId) == null ? "__builtin__" : selectedPackId;
    }

    private static ShaderPackScanner.AvailableShaderPack findPack(String selectedPackId) {
        for (ShaderPackScanner.AvailableShaderPack pack : packs) {
            if (!pack.id().equals(selectedPackId)) continue;
            return pack;
        }
        return null;
    }
}

