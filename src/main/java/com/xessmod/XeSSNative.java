package com.xessmod;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

public class XeSSNative {
    private static MethodHandle xessVKCreateContext;
    public static MethodHandle xessVKInit;
    public static MethodHandle xessGetOptimalInputResolution;
    public static MethodHandle xessSetJitterScale;
    public static MethodHandle xessVKExecute;
    private static MethodHandle xessDestroyContext;

    public static long contextHandle = 0;
    private static boolean initialized = false;

    public static void initBindings() {
        if (initialized) return;
        try {
            SymbolLookup lookup = SymbolLookup.loaderLookup();
            Linker linker = Linker.nativeLinker();

            xessVKCreateContext = linker.downcallHandle(
                lookup.find("xessVKCreateContext").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS)
            );
            xessVKInit = linker.downcallHandle(
                lookup.find("xessVKInit").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS)
            );
            xessGetOptimalInputResolution = linker.downcallHandle(
                lookup.find("xessGetOptimalInputResolution").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS)
            );
            xessSetJitterScale = linker.downcallHandle(
                lookup.find("xessSetJitterScale").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT)
            );
            xessVKExecute = linker.downcallHandle(
                lookup.find("xessVKExecute").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS)
            );
            xessDestroyContext = linker.downcallHandle(
                lookup.find("xessDestroyContext").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG)
            );
            initialized = true;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void destroyContext() {
        if (contextHandle != 0 && xessDestroyContext != null) {
            try {
                int unused = (int) xessDestroyContext.invokeExact(contextHandle);
                contextHandle = 0;
            } catch(Throwable t) {
                t.printStackTrace();
            }
        }
    }

    public static int initVulkanContext(long vkInstance, long vkPhysicalDevice, long vkDevice) {
        initBindings();
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment pContext = arena.allocate(ValueLayout.JAVA_LONG);
            int result = (int) xessVKCreateContext.invokeExact(vkInstance, vkPhysicalDevice, vkDevice, pContext);
            if (result == 0) {
                contextHandle = pContext.get(ValueLayout.JAVA_LONG, 0);
            }
            return result;
        } catch (Throwable t) {
            t.printStackTrace();
            return -1;
        }
    }
}




