/*
 * Decompiled with CFR 0.152.
 */
package com.sulkan.shaders.graph;

import com.sulkan.shaders.graph.PackGraph;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record GraphAllocations(Map<String, Integer> resourceSlots, List<PackGraph.Resource> slots) {
    public static GraphAllocations plan(PackGraph graph) {
        List<PackGraph.Pass> passes = graph.schedule();
        HashMap<String, Integer> lastRead = new HashMap<String, Integer>();
        for (int i = 0; i < passes.size(); ++i) {
            for (String output : passes.get(i).writes()) {
                lastRead.putIfAbsent(output, i);
            }
            for (String input : passes.get(i).reads().values()) {
                if (input.startsWith("$") || PackGraph.previous(input)) continue;
                lastRead.put(input, i);
            }
        }
        lastRead.put(graph.present(), passes.size());
        LinkedHashMap<String, Integer> assignments = new LinkedHashMap<String, Integer>();
        ArrayList<PackGraph.Resource> slots = new ArrayList<PackGraph.Resource>();
        ArrayList<Integer> ends = new ArrayList<Integer>();
        for (String scene : graph.sceneTargets()) {
            assignments.put(scene, slots.size());
            slots.add(graph.resources().get(scene));
            ends.add(Integer.MAX_VALUE);
        }
        for (int i = 0; i < passes.size(); ++i) {
            for (String output : passes.get(i).writes()) {
                PackGraph.Resource resource = graph.resources().get(output);
                int slot = -1;
                if (!resource.history()) {
                    for (int s = 0; s < slots.size(); ++s) {
                        if (!((PackGraph.Resource)slots.get(s)).equals(resource) || (Integer)ends.get(s) >= i) continue;
                        slot = s;
                        break;
                    }
                }
                if (slot < 0) {
                    slot = slots.size();
                    slots.add(resource);
                    ends.add(-1);
                }
                ends.set(slot, resource.history() ? Integer.MAX_VALUE : (Integer)lastRead.get(output));
                assignments.put(output, slot);
            }
        }
        return new GraphAllocations(Collections.unmodifiableMap(assignments), List.copyOf(slots));
    }
}

