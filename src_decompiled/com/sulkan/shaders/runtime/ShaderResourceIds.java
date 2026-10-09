/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.Identifier
 */
package com.sulkan.shaders.runtime;

import net.minecraft.resources.Identifier;

public final class ShaderResourceIds {
    private static final String NAMESPACE = "sulkan";

    private ShaderResourceIds() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath((String)NAMESPACE, (String)path);
    }

    public static Identifier coreShader(String name) {
        return ShaderResourceIds.id("core/" + name);
    }
}

