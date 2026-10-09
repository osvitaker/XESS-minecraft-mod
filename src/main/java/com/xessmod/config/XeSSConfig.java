package com.xessmod.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class XeSSConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = new File(FabricLoader.getInstance().getConfigDir().toFile(), "xessmod.json");
    private static XeSSConfig INSTANCE;

    public XeSSQuality quality = XeSSQuality.NATIVE_AA;
    public boolean enabled = true;
    public float sharpness = 0.5f;

    public static XeSSConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public static XeSSConfig load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                INSTANCE = GSON.fromJson(reader, XeSSConfig.class);
                return INSTANCE;
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        INSTANCE = new XeSSConfig();
        INSTANCE.save();
        return INSTANCE;
    }

    public void save() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(this, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public int getQualityInt() {
        if (quality == null) return 106; // Native AA
        switch (quality) {
            case ULTRA_PERFORMANCE: return 100;
            case PERFORMANCE: return 101;
            case BALANCED: return 102;
            case QUALITY: return 103;
            case ULTRA_QUALITY: return 104;
            case ULTRA_QUALITY_PLUS: return 105;
            case NATIVE_AA: return 106;
            case OFF: return -1;
            default: return 106;
        }
    }
}
