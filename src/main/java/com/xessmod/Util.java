package com.xessmod;

import java.lang.reflect.Field;
import java.util.Map;
import com.sulkan.shaders.graph.GraphRenderer;

public class Util {
    public static void printKeys(GraphRenderer renderer) {
        try {
            Field f = GraphRenderer.class.getDeclaredField("images");
            f.setAccessible(true);
            Map<String, Object[]> map = (Map<String, Object[]>) f.get(renderer);
            System.out.println("XeSS Available Images: " + map.keySet());
        } catch (Exception e) {}
    }
}
