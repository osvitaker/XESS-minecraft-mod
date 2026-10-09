/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderTarget
 *  com.mojang.blaze3d.platform.NativeImage
 *  com.mojang.logging.LogUtils
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.Screenshot
 *  net.minecraft.client.server.IntegratedServer
 *  net.minecraft.commands.CommandSourceStack
 */
package com.sulkan.shaders.graph;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.render.shadow.DirectionalShadowRenderer;
import com.sulkan.shaders.runtime.ShaderRuntime;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSourceStack;

final class NativeShadowSmoke {
    private static int phase;
    private static int ticks;
    private static boolean pending;
    private static boolean finished;

    NativeShadowSmoke() {
    }

    static void tick(Minecraft client) {
        if (finished || pending || client.level == null || client.gui.overlay() != null || ShaderRuntime.resourceReloading()) {
            return;
        }
        try {
            if (NativePackRuntime.failure() != null) {
                throw new IllegalStateException(NativePackRuntime.failure());
            }
            if (++ticks > 1200) {
                throw new IllegalStateException("Shadow smoke timed out in phase " + phase);
            }
            if (phase == 0 && NativePackRuntime.renderedFrames() >= 120L) {
                IntegratedServer server = client.getSingleplayerServer();
                if (server == null || !server.getWorldData().getLevelName().equals("Sulkan QA")) {
                    throw new IllegalStateException("Requires disposable Sulkan QA world");
                }
                pending = true;
                server.execute(() -> {
                    try {
                        CommandSourceStack source = server.createCommandSourceStack();
                        for (String command : new String[]{"weather clear", "time set 3000", "gamerule minecraft:advance_time false", "fill 176 94 614 208 108 648 minecraft:air", "fill 176 94 614 208 95 648 minecraft:smooth_quartz", "fill 187 96 626 187 99 626 minecraft:oak_log", "fill 185 100 624 189 101 628 minecraft:oak_leaves[persistent=true]", "fill 195 96 623 196 101 624 minecraft:stone", "fill 190 100 632 195 100 635 minecraft:stone", "gamemode spectator @p", "tp @p 204 103 643 135 25"}) {
                            server.getCommands().performPrefixedCommand(source, command);
                        }
                        client.execute(() -> {
                            pending = false;
                            try {
                                NativeShadowSmoke.select(2, 1);
                            }
                            catch (Exception error) {
                                NativeShadowSmoke.fail(client, error);
                            }
                        });
                    }
                    catch (Throwable error) {
                        client.execute(() -> NativeShadowSmoke.fail(client, error));
                    }
                });
            } else if (phase == 1 && ticks >= 200) {
                NativeShadowSmoke.checkMaps(3);
                NativeShadowSmoke.capture(client, "on", () -> NativeShadowSmoke.select(0, 2));
            } else if (phase == 2 && NativePackRuntime.renderedFrames() >= 180L) {
                if (NativePackRuntime.shadowQuality() != 0) {
                    throw new IllegalStateException("Shadows not disabled");
                }
                NativeShadowSmoke.capture(client, "off", () -> NativeShadowSmoke.select(1, 3));
            } else if (phase == 3 && NativePackRuntime.renderedFrames() >= 180L) {
                NativeShadowSmoke.checkMaps(1);
                NativeShadowSmoke.select(3, 4);
            } else if (phase == 4 && NativePackRuntime.renderedFrames() >= 180L) {
                NativeShadowSmoke.checkMaps(4);
                pending = true;
                ShaderRuntime.applyConfig(client, ShaderRuntime.config(), true).whenComplete((ignored, error) -> {
                    if (error != null) {
                        NativeShadowSmoke.fail(client, error);
                    } else {
                        pending = false;
                        phase = 5;
                        ticks = 0;
                    }
                });
            } else if (phase == 5 && NativePackRuntime.renderedFrames() >= 180L) {
                NativeShadowSmoke.checkMaps(4);
                finished = true;
                LogUtils.getLogger().info("SULKAN_NATIVE_SHADOW_SMOKE_PASS medium/off/low/high/reload");
                client.stop();
            }
        }
        catch (Throwable error2) {
            NativeShadowSmoke.fail(client, error2);
        }
    }

    private static void checkMaps(int count) {
        DirectionalShadowRenderer shadows = DirectionalShadowRenderer.get();
        if (!shadows.resourcesReady() || shadows.activeCascadeCount() != count) {
            throw new IllegalStateException("Incorrect cascade allocation");
        }
        if (shadows.entityTarget(0).getDepthTexture().getWidth(0) != 1 || shadows.shouldUpdateEntityCascade(0)) {
            throw new IllegalStateException("Native terrain unexpectedly enables entity shadows");
        }
        if ((double)Math.abs(shadows.shadowDistance() - 128.0f) > 0.1) {
            throw new IllegalStateException("Incorrect shadow coverage");
        }
        LogUtils.getLogger().info("SULKAN_NATIVE_SHADOW_MAPS_PASS cascades={} distance={}", (Object)count, (Object)Float.valueOf(shadows.shadowDistance()));
    }

    private static void select(int quality, int next) throws Exception {
        NativePackRuntime.applyOptions(ShaderRuntime.config().selectedPackId(), Map.of("SHADOW_QUALITY", Double.valueOf(quality)));
        phase = next;
        ticks = 0;
    }

    private static void capture(Minecraft client, String suffix, CheckedAction next) {
        pending = true;
        Screenshot.takeScreenshot((RenderTarget)client.gameRenderer.mainRenderTarget(), image -> {
            try (NativeImage twrVar0$ = image;){
                image.writeToFile(Path.of("../build/reports/smoke/sulkan-shadow-fixture-" + suffix + ".png", new String[0]));
                pending = false;
                next.run();
            }
            catch (Throwable error) {
                NativeShadowSmoke.fail(client, error);
            }
        });
    }

    private static void fail(Minecraft client, Throwable error) {
        finished = true;
        LogUtils.getLogger().error("SULKAN_NATIVE_SHADOW_SMOKE_FAIL", error);
        client.stop();
    }

    @FunctionalInterface
    private static interface CheckedAction {
        public void run() throws Exception;
    }
}

