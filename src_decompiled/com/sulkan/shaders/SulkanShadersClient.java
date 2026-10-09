/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.logging.LogUtils
 *  net.fabricmc.api.ClientModInitializer
 *  net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
 *  net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
 *  net.minecraft.client.PreferredGraphicsApi
 *  net.minecraft.client.gui.screens.ConfirmScreen
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.client.gui.screens.TitleScreen
 *  net.minecraft.network.chat.Component
 *  org.slf4j.Logger
 */
package com.sulkan.shaders;

import com.mojang.logging.LogUtils;
import com.sulkan.shaders.graph.GraphGpuSmoke;
import com.sulkan.shaders.runtime.BackendStatus;
import com.sulkan.shaders.runtime.ShaderRuntime;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

public final class SulkanShadersClient
implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private boolean backendNoticeShown;

    public void onInitializeClient() {
        ShaderRuntime.init();
        ClientLifecycleEvents.CLIENT_STARTED.register(ShaderRuntime::bootstrap);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ShaderRuntime.close());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            GraphGpuSmoke.tick(client);
            if (this.backendNoticeShown || client.gui.overlay() != null || !(client.gui.screen() instanceof TitleScreen)) {
                return;
            }
            this.backendNoticeShown = true;
            if (!BackendStatus.vulkanActive()) {
                Screen parent = client.gui.screen();
                client.setScreenAndShow((Screen)new ConfirmScreen(retry -> {
                    if (retry) {
                        client.options.preferredGraphicsBackend().set((Object)PreferredGraphicsApi.VULKAN);
                        client.options.save();
                    }
                    client.setScreenAndShow(parent);
                }, (Component)Component.translatable((String)"sulkan.backend.title"), BackendStatus.unavailableMessage(), (Component)Component.translatable((String)"sulkan.backend.retry"), (Component)Component.translatable((String)"sulkan.backend.continue")));
            }
        });
        LOGGER.info("Sulkan Shaders initialized");
    }
}

