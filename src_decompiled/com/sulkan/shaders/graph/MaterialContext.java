/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.block.state.BlockState
 */
package com.sulkan.shaders.graph;

import net.minecraft.world.level.block.state.BlockState;

public final class MaterialContext {
    private static final ThreadLocal<BlockState> STATE = new ThreadLocal();

    private MaterialContext() {
    }

    public static void enter(BlockState state) {
        STATE.set(state);
    }

    public static void leave() {
        STATE.remove();
    }

    static BlockState state() {
        return STATE.get();
    }
}

