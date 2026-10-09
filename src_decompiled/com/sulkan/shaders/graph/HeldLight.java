/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.minecraft.client.player.LocalPlayer
 *  net.minecraft.world.entity.HumanoidArm
 *  net.minecraft.world.item.BlockItem
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.item.Items
 *  net.minecraft.world.phys.Vec3
 *  org.joml.Matrix4f
 *  org.joml.Matrix4fc
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 */
package com.sulkan.shaders.graph;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class HeldLight {
    public static final float RADIUS = 12.0f;
    public static final float NEAR = 0.05f;
    static final int BYTES = 416;
    private final Matrix4f[] matrices = new Matrix4f[6];
    private static final Matrix4f[] FACE_BASES = HeldLight.createFaceBases();
    private Vec3 position = Vec3.ZERO;
    private int emission;
    private boolean cool;

    public HeldLight() {
        for (int i = 0; i < 6; ++i) {
            this.matrices[i] = new Matrix4f();
        }
    }

    public boolean active() {
        return this.emission > 0;
    }

    public Vec3 position() {
        return this.position;
    }

    public void prepareMatrices(Vec3 camera) {
        for (int i = 0; i < 6; ++i) {
            HeldLight.faceMatrix(i, this.position.subtract(camera), this.matrices[i]);
        }
    }

    public Matrix4f matrix(int face) {
        return this.matrices[face];
    }

    private static Matrix4f[] createFaceBases() {
        Vector3f[] directions = new Vector3f[]{new Vector3f(1.0f, 0.0f, 0.0f), new Vector3f(-1.0f, 0.0f, 0.0f), new Vector3f(0.0f, 1.0f, 0.0f), new Vector3f(0.0f, -1.0f, 0.0f), new Vector3f(0.0f, 0.0f, 1.0f), new Vector3f(0.0f, 0.0f, -1.0f)};
        Matrix4f[] result = new Matrix4f[6];
        for (int face = 0; face < 6; ++face) {
            result[face] = new Matrix4f().perspective((float)Math.toRadians(90.5), 1.0f, 0.05f, 12.0f, true).lookAlong((Vector3fc)directions[face], (Vector3fc)(face == 2 || face == 3 ? new Vector3f(0.0f, 0.0f, 1.0f) : new Vector3f(0.0f, 1.0f, 0.0f)));
        }
        return result;
    }

    public static Matrix4f faceMatrix(int face, Vec3 origin) {
        return HeldLight.faceMatrix(face, origin, new Matrix4f());
    }

    public static Matrix4f faceMatrix(int face, Vec3 origin, Matrix4f destination) {
        return destination.set((Matrix4fc)FACE_BASES[face]).translate(-((float)origin.x), -((float)origin.y), -((float)origin.z));
    }

    static int emission(ItemStack stack) {
        BlockItem block;
        int light;
        if (stack.isEmpty()) {
            return 0;
        }
        Item item = stack.getItem();
        if (item instanceof BlockItem && (light = (block = (BlockItem)item).getBlock().defaultBlockState().getLightEmission()) > 0) {
            return light;
        }
        if (stack.is((Object)Items.LAVA_BUCKET)) {
            return 15;
        }
        if (stack.is((Object)Items.BLAZE_ROD) || stack.is((Object)Items.BLAZE_POWDER)) {
            return 10;
        }
        if (stack.is((Object)Items.GLOW_INK_SAC) || stack.is((Object)Items.GLOW_BERRIES)) {
            return 8;
        }
        return 0;
    }

    void update(ClientLevel level, float partialTick, boolean enabled) {
        LocalPlayer player;
        this.emission = 0;
        LocalPlayer localPlayer = player = level == null || !enabled ? null : Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        ItemStack selected = HeldLight.emission(main) >= HeldLight.emission(off) ? main : off;
        this.emission = HeldLight.emission(selected);
        if (this.emission == 0) {
            return;
        }
        this.cool = selected.is((Object)Items.SOUL_TORCH) || selected.is((Object)Items.SOUL_LANTERN) || selected.is((Object)Items.SOUL_CAMPFIRE);
        float yaw = (float)Math.toRadians(player.getViewYRot(partialTick));
        float side = (selected == main ? 1 : -1) * (player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
        this.position = player.getEyePosition(partialTick).add(-Math.cos(yaw) * (double)side * 0.45 - Math.sin(yaw) * 0.2, -0.35, -Math.sin(yaw) * (double)side * 0.45 + Math.cos(yaw) * 0.2);
    }

    void write(ByteBuffer bytes, Vec3 camera) {
        bytes.putFloat((float)(this.position.x - camera.x)).putFloat((float)(this.position.y - camera.y)).putFloat((float)(this.position.z - camera.z)).putFloat(this.emission == 0 ? 0.0f : 12.0f);
        float strength = (float)this.emission / 15.0f;
        bytes.putFloat(strength * (this.cool ? 0.25f : 1.35f)).putFloat(strength * (this.cool ? 0.85f : 0.76f)).putFloat(strength * (this.cool ? 1.3f : 0.34f)).putFloat(0.0f);
        Vec3 relative = this.position.subtract(camera);
        for (int face = 0; face < 6; ++face) {
            HeldLight.faceMatrix(face, relative, this.matrices[face]);
            this.matrices[face].get(bytes.position(), bytes);
            bytes.position(bytes.position() + 64);
        }
    }
}

