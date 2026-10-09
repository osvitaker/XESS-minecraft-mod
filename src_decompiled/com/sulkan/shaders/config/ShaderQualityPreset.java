/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.network.chat.Component
 */
package com.sulkan.shaders.config;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum ShaderQualityPreset {
    OFF("off", 0),
    LOW("low", 1),
    MEDIUM("medium", 2),
    HIGH("high", 3),
    ULTRA("ultra", 4);

    private final String serializedName;
    private final int tier;

    private ShaderQualityPreset(String serializedName, int tier) {
        this.serializedName = serializedName;
        this.tier = tier;
    }

    public String serializedName() {
        return this.serializedName;
    }

    public int tier() {
        return this.tier;
    }

    public boolean enabled() {
        return this != OFF;
    }

    public Component displayName() {
        return Component.literal((String)(switch (this.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> "Off";
            case 1 -> "Low";
            case 2 -> "Medium";
            case 3 -> "High";
            case 4 -> "Ultra";
        }));
    }

    public static ShaderQualityPreset fromSerializedName(String serializedName) {
        if (serializedName == null || serializedName.isBlank()) {
            return MEDIUM;
        }
        String normalized = serializedName.toLowerCase(Locale.ROOT);
        for (ShaderQualityPreset preset : ShaderQualityPreset.values()) {
            if (!preset.serializedName.equals(normalized)) continue;
            return preset;
        }
        return MEDIUM;
    }
}

