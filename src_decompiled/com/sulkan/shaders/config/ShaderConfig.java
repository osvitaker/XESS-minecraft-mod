/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.Gson
 *  com.google.gson.GsonBuilder
 *  com.mojang.logging.LogUtils
 *  net.fabricmc.loader.api.FabricLoader
 *  org.slf4j.Logger
 */
package com.sulkan.shaders.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

public final class ShaderConfig {
    public static final String BUILTIN_PACK_ID = "__builtin__";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE_NAME = "sulkan-shaders.json";
    private boolean enabled = true;
    private String selectedPackId = "__builtin__";

    public ShaderConfig() {
    }

    public ShaderConfig(boolean enabled, String selectedPackId) {
        this.enabled = enabled;
        this.selectedPackId = selectedPackId == null || selectedPackId.isBlank() ? BUILTIN_PACK_ID : selectedPackId;
    }

    public boolean enabled() {
        return this.enabled;
    }

    public String selectedPackId() {
        return this.selectedPackId;
    }

    public ShaderConfig withSelection(boolean enabled, String id) {
        return new ShaderConfig(enabled, id);
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public static ShaderConfig load() {
        Path configPath = ShaderConfig.configPath();
        if (!Files.isRegularFile(configPath, new LinkOption[0])) {
            return new ShaderConfig();
        }
        try (BufferedReader reader = Files.newBufferedReader(configPath);){
            ShaderConfig loaded = (ShaderConfig)GSON.fromJson((Reader)reader, ShaderConfig.class);
            if (loaded == null) return new ShaderConfig();
            ShaderConfig shaderConfig = new ShaderConfig(loaded.enabled, loaded.selectedPackId);
            return shaderConfig;
        }
        catch (Exception exception) {
            LOGGER.error("Failed to load Sulkan shader settings from {}", (Object)configPath, (Object)exception);
        }
        return new ShaderConfig();
    }

    public void save() {
        Path configPath = ShaderConfig.configPath();
        try {
            Files.createDirectories(configPath.getParent(), new FileAttribute[0]);
            try (BufferedWriter writer = Files.newBufferedWriter(configPath, new OpenOption[0]);){
                GSON.toJson((Object)this, (Appendable)writer);
            }
        }
        catch (IOException exception) {
            LOGGER.error("Failed to save Sulkan shader settings to {}", (Object)configPath, (Object)exception);
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getGameDir().resolve("config").resolve(CONFIG_FILE_NAME);
    }
}

