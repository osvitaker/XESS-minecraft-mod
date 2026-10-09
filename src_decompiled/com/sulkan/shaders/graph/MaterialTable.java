/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.Identifier
 *  net.minecraft.world.level.block.Block
 *  net.minecraft.world.level.block.state.BlockState
 *  net.minecraft.world.level.block.state.properties.Property
 */
package com.sulkan.shaders.graph;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class MaterialTable {
    private final Map<BlockState, Integer> ids;
    boolean vegetationWind;

    private MaterialTable(Map<BlockState, Integer> ids) {
        this.ids = Collections.unmodifiableMap(ids);
    }

    public boolean enabled() {
        return !this.ids.isEmpty();
    }

    public int id(BlockState state) {
        return this.ids.getOrDefault(state, 0);
    }

    static MaterialTable compile(Map<String, Integer> definitions) {
        IdentityHashMap<BlockState, Integer> ids = new IdentityHashMap<BlockState, Integer>();
        IdentityHashMap specificity = new IdentityHashMap();
        definitions.forEach((selector, id) -> {
            int bracket = selector.indexOf(91);
            Identifier key = Identifier.parse((String)(bracket < 0 ? selector : selector.substring(0, bracket)));
            if (!BuiltInRegistries.BLOCK.containsKey(key)) {
                throw new IllegalArgumentException("Unknown material block " + String.valueOf(key));
            }
            Block block = (Block)BuiltInRegistries.BLOCK.getValue(key);
            LinkedHashMap<Property, Comparable> conditions = new LinkedHashMap<Property, Comparable>();
            if (bracket >= 0) {
                for (String term : selector.substring(bracket + 1, selector.length() - 1).split(",")) {
                    String[] pair = term.split("=", -1);
                    if (pair.length != 2) {
                        throw new IllegalArgumentException("Invalid material state selector " + selector);
                    }
                    Property property = block.getStateDefinition().getProperty(pair[0]);
                    if (property == null) {
                        throw new IllegalArgumentException("Unknown material property " + term);
                    }
                    Comparable value = (Comparable)property.getValue(pair[1]).orElseThrow(() -> new IllegalArgumentException("Unknown material property value " + term));
                    if (conditions.put(property, value) == null) continue;
                    throw new IllegalArgumentException("Duplicate material property " + term);
                }
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                int old;
                if (conditions.entrySet().stream().anyMatch(e -> !state.getValue((Property)e.getKey()).equals(e.getValue()))) continue;
                int rank = conditions.size();
                if (rank == (old = specificity.getOrDefault(state, -1).intValue()) && !Objects.equals(ids.get(state), id)) {
                    throw new IllegalArgumentException("Ambiguous material mapping for " + String.valueOf(state));
                }
                if (rank < old) continue;
                ids.put(state, (Integer)id);
                specificity.put(state, rank);
            }
        });
        return new MaterialTable(ids);
    }
}

