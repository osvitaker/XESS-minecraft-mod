/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 */
package com.sulkan.shaders.pack;

import java.util.List;
import net.minecraft.client.Minecraft;

public final class LegacyPackMigration {
    private static final String OLD_ID = "file/sulkan_shaderpack_active";

    private LegacyPackMigration() {
    }

    static List<String> withoutLegacy(List<String> ids) {
        return ids.stream().filter(id -> !OLD_ID.equals(id)).toList();
    }

    public static boolean detach(Minecraft minecraft) {
        boolean changed;
        List<String> selected = LegacyPackMigration.withoutLegacy(minecraft.options.resourcePacks);
        List<String> incompatible = LegacyPackMigration.withoutLegacy(minecraft.options.incompatibleResourcePacks);
        List<String> repository = List.copyOf(minecraft.getResourcePackRepository().getSelectedIds());
        boolean bl = changed = !selected.equals(minecraft.options.resourcePacks) || !incompatible.equals(minecraft.options.incompatibleResourcePacks) || !repository.equals(LegacyPackMigration.withoutLegacy(repository));
        if (changed) {
            minecraft.options.resourcePacks.clear();
            minecraft.options.resourcePacks.addAll(selected);
            minecraft.options.incompatibleResourcePacks.clear();
            minecraft.options.incompatibleResourcePacks.addAll(incompatible);
            minecraft.getResourcePackRepository().setSelected(LegacyPackMigration.withoutLegacy(repository));
        }
        return changed;
    }
}

