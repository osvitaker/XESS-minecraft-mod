/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.loader.api.FabricLoader
 */
package com.sulkan.shaders.pack;

import com.sulkan.shaders.graph.NativePackRuntime;
import com.sulkan.shaders.graph.PackFiles;
import com.sulkan.shaders.graph.PackGraph;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

public final class ShaderPackScanner {
    private static final String SHADER_DIRECTORY_NAME = "shaders";

    private ShaderPackScanner() {
    }

    public static Path shaderPackDirectory() {
        return FabricLoader.getInstance().getGameDir().resolve(SHADER_DIRECTORY_NAME);
    }

    public static void ensureShaderPackDirectory() {
        try {
            Files.createDirectories(ShaderPackScanner.shaderPackDirectory(), new FileAttribute[0]);
        }
        catch (IOException exception) {
            throw new IllegalStateException("Failed to create Sulkan shader pack directory", exception);
        }
    }

    public static List<AvailableShaderPack> listAvailablePacks() {
        return ShaderPackScanner.scan().supportedPacks();
    }

    public static ScanResult scan() {
        ShaderPackScanner.ensureShaderPackDirectory();
        return ShaderPackScanner.scanDirectory(ShaderPackScanner.shaderPackDirectory());
    }

    static ScanResult scanDirectory(Path directory) {
        ArrayList supported = new ArrayList();
        ArrayList<UnsupportedShaderPack> unsupported = new ArrayList<UnsupportedShaderPack>();
        try (Stream<Path> stream = Files.list(directory);){
            stream.sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER)).forEach(path -> ShaderPackScanner.classify(path, supported, unsupported));
        }
        catch (IOException exception) {
            unsupported.add(new UnsupportedShaderPack(directory.toString(), "unreadable-folder", directory));
        }
        return new ScanResult(List.copyOf(supported), List.copyOf(unsupported));
    }

    public static boolean isKnownPackId(String packId, List<AvailableShaderPack> packs) {
        if ("__builtin__".equals(packId)) {
            return true;
        }
        for (AvailableShaderPack pack : packs) {
            if (!pack.id().equals(packId)) continue;
            return true;
        }
        return false;
    }

    private static void classify(Path path, List<AvailableShaderPack> supported, List<UnsupportedShaderPack> unsupported) {
        String fileName = path.getFileName().toString();
        if (!ShaderPackScanner.isCandidatePack(path)) {
            unsupported.add(new UnsupportedShaderPack(fileName, "not-a-shader-pack", path));
            return;
        }
        if (ShaderPackScanner.containsSupportedShaders(path)) {
            supported.add(ShaderPackScanner.toAvailablePack(path));
        } else {
            unsupported.add(new UnsupportedShaderPack(fileName, "not-sulkan-compatible", path));
        }
    }

    private static boolean isCandidatePack(Path path) {
        if (Files.isDirectory(path, new LinkOption[0])) {
            return true;
        }
        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return Files.isRegularFile(path, new LinkOption[0]) && fileName.endsWith(".zip");
    }

    private static AvailableShaderPack toAvailablePack(Path path) {
        String fileName = path.getFileName().toString();
        String displayName = fileName.endsWith(".zip") ? fileName.substring(0, fileName.length() - 4) : fileName;
        return new AvailableShaderPack(fileName, displayName, path, Files.isDirectory(path, new LinkOption[0]));
    }

    private static boolean containsSupportedShaders(Path path) {
        try {
            if (NativePackRuntime.isNative(path)) {
                PackFiles files = PackFiles.read(path);
                PackGraph.parse(files.text("sulkan.json"));
                return true;
            }
            return false;
        }
        catch (IOException | IllegalArgumentException exception) {
            return false;
        }
    }

    public record ScanResult(List<AvailableShaderPack> supportedPacks, List<UnsupportedShaderPack> unsupportedPacks) {
    }

    public record UnsupportedShaderPack(String displayName, String reason, Path path) {
    }

    public record AvailableShaderPack(String id, String displayName, Path path, boolean directory) {
    }
}

