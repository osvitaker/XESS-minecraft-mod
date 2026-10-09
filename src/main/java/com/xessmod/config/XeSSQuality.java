package com.xessmod.config;

public enum XeSSQuality {
    NATIVE_AA("Native Anti-Aliasing", 1.0f),
    ULTRA_QUALITY_PLUS("Ultra Quality Plus", 1.3f),
    ULTRA_QUALITY("Ultra Quality", 1.5f),
    QUALITY("Quality", 1.7f),
    BALANCED("Balanced", 2.0f),
    PERFORMANCE("Performance", 2.3f),
    ULTRA_PERFORMANCE("Ultra Performance", 3.0f),
    OFF("Off", 0.0f);

    private final String displayName;
    private final float scaleFactor;

    XeSSQuality(String displayName, float scaleFactor) {
        this.displayName = displayName;
        this.scaleFactor = scaleFactor;
    }

    public String getDisplayName() { return displayName; }
    public float getScaleFactor() { return scaleFactor; }
}
