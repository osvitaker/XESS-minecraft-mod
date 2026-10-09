/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.logging.LogUtils
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.server.IntegratedServer
 *  net.minecraft.commands.CommandSourceStack
 */
package com.sulkan.shaders.graph;

import com.mojang.logging.LogUtils;
import com.sulkan.shaders.config.ShaderConfig;
import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.runtime.ShaderRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSourceStack;

final class PackSwitchSmoke {
    private static int phase;
    private static int ticks;
    private static boolean loading;
    private static boolean finished;

    PackSwitchSmoke() {
    }

    static void tick(Minecraft client) {
        if (finished || loading || client.level == null || client.gui.overlay() != null || ShaderRuntime.resourceReloading()) {
            return;
        }
        if (phase == 0 && ++ticks == 1 && client.getSingleplayerServer() != null && client.getSingleplayerServer().getWorldData().getLevelName().equals("Sulkan QA")) {
            IntegratedServer server = client.getSingleplayerServer();
            server.execute(() -> {
                CommandSourceStack source = server.createCommandSourceStack();
                server.getCommands().performPrefixedCommand(source, "tp @p 204 103 643 135 15");
                server.getCommands().performPrefixedCommand(source, "time set 6000");
                server.getCommands().performPrefixedCommand(source, "weather clear");
            });
        }
        if (NativePackRuntime.failure() != null && phase != 5 && phase != 6) {
            PackSwitchSmoke.fail(client, new IllegalStateException(NativePackRuntime.failure()));
            return;
        }
        switch (phase) {
            case 0: {
                if (ticks < 60) break;
                PackSwitchSmoke.select(client, new ShaderConfig(true, "sulkan-realistic"), 1);
                break;
            }
            case 1: {
                if (!PackSwitchSmoke.rendered()) break;
                PackSwitchSmoke.log("first selection");
                PackSwitchSmoke.select(client, new ShaderConfig(false, "__builtin__"), 2);
                break;
            }
            case 2: {
                if (ticks < 60) break;
                PackSwitchSmoke.select(client, new ShaderConfig(true, "sulkan-realistic"), 3);
                break;
            }
            case 3: {
                if (!PackSwitchSmoke.rendered()) break;
                PackSwitchSmoke.log("reselection after disabling");
                PackSwitchSmoke.select(client, new ShaderConfig(true, "sulkan-invalid"), 5);
                break;
            }
            case 5: {
                if (NativePackRuntime.failure() != null) {
                    phase = 6;
                    ticks = 0;
                    break;
                }
                if (ticks <= 300) break;
                PackSwitchSmoke.fail(client, new IllegalStateException("Invalid scene input did not trigger rejection"));
                break;
            }
            case 6: {
                if (ticks < 60) break;
                PackSwitchSmoke.log("invalid shader recovered without crashing");
                PackSwitchSmoke.select(client, new ShaderConfig(true, "sulkan-realistic"), 7);
                break;
            }
            case 7: {
                if (!PackSwitchSmoke.rendered()) break;
                PackSwitchSmoke.log("selection after recovery");
                finished = true;
                LogUtils.getLogger().info("SULKAN_PACK_SWITCH_SMOKE_PASS");
                client.stop();
            }
        }
        if (ticks > 1200) {
            PackSwitchSmoke.fail(client, new IllegalStateException("Timed out in switch phase " + phase));
        }
    }

    private static boolean rendered() {
        return NativePackRuntime.renderedFrames() >= 180L && NativePackRuntime.sceneReplacementCount() >= 3L;
    }

    private static void log(String step) {
        LogUtils.getLogger().info("SULKAN_PACK_SWITCH_STEP {}", (Object)step);
    }

    private static void select(Minecraft client, ShaderConfig config, int next) {
        loading = true;
        phase = next;
        ticks = 0;
        ShaderRuntime.applyConfig(client, config, true).whenComplete((ignored, failure) -> {
            loading = false;
            if (failure != null) {
                PackSwitchSmoke.fail(client, failure);
            }
        });
    }

    private static void fail(Minecraft client, Throwable failure) {
        finished = true;
        LogUtils.getLogger().error("SULKAN_PACK_SWITCH_SMOKE_FAIL", failure);
        client.stop();
    }
}

