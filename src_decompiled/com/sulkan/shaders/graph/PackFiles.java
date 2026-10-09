/*
 * Decompiled with CFR 0.152.
 */
package com.sulkan.shaders.graph;

import com.sulkan.shaders.graph.GraphFrame;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public final class PackFiles {
    private static final int MAX_FILE = 0x800000;
    private static final long MAX_PACK = 0x8000000L;
    private final Map<String, byte[]> files;

    private PackFiles(Map<String, byte[]> files) {
        this.files = Map.copyOf(files);
    }

    public static PackFiles read(Path path) throws IOException {
        LinkedHashMap<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
        long total = 0L;
        if (Files.isDirectory(path, new LinkOption[0])) {
            Path root = path.toRealPath(new LinkOption[0]);
            try (Stream<Path> paths = Files.walk(root, new FileVisitOption[0]);){
                for (Path file : paths.filter(x$0 -> Files.isRegularFile(x$0, new LinkOption[0])).toList()) {
                    if (!file.toRealPath(new LinkOption[0]).startsWith(root)) {
                        throw new IOException("Pack symlink escapes its folder");
                    }
                    InputStream stream = Files.newInputStream(file, new OpenOption[0]);
                    try {
                        byte[] bytes = stream.readNBytes(0x800001);
                        total = PackFiles.add(entries, root.relativize(file).toString().replace('\\', '/'), bytes, total);
                    }
                    finally {
                        if (stream == null) continue;
                        stream.close();
                    }
                }
            }
        }
        try (ZipFile zip = new ZipFile(path.toFile());){
            Enumeration<? extends ZipEntry> items = zip.entries();
            while (items.hasMoreElements()) {
                ZipEntry entry = items.nextElement();
                if (entry.isDirectory()) continue;
                InputStream stream = zip.getInputStream(entry);
                try {
                    total = PackFiles.add(entries, entry.getName(), stream.readNBytes(0x800001), total);
                }
                finally {
                    if (stream == null) continue;
                    stream.close();
                }
            }
        }
        return PackFiles.rooted(entries);
    }

    public static PackFiles bundled() throws IOException {
        InputStream resource = PackFiles.class.getResourceAsStream("/sulkan-bundled/Sulkan-Realistic.zip");
        if (resource == null) {
            throw new IOException("Sulkan Realistic is missing from this installation. Reinstall the Sulkan JAR.");
        }
        LinkedHashMap<String, byte[]> entries = new LinkedHashMap<String, byte[]>();
        long total = 0L;
        try (ZipInputStream zip = new ZipInputStream(resource);){
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                total = PackFiles.add(entries, entry.getName(), zip.readNBytes(0x800001), total);
            }
        }
        return PackFiles.rooted(entries);
    }

    private static PackFiles rooted(Map<String, byte[]> entries) throws IOException {
        List<String> manifests = entries.keySet().stream().filter(n -> n.equals("sulkan.json") || n.endsWith("/sulkan.json")).toList();
        if (manifests.size() != 1) {
            throw new IOException("Native pack needs exactly one sulkan.json");
        }
        String prefix = manifests.getFirst().substring(0, manifests.getFirst().length() - "sulkan.json".length());
        LinkedHashMap<String, byte[]> rooted = new LinkedHashMap<String, byte[]>();
        entries.forEach((name, bytes) -> {
            if (name.startsWith(prefix)) {
                rooted.put(name.substring(prefix.length()), (byte[])bytes);
            }
        });
        return new PackFiles(rooted);
    }

    private static long add(Map<String, byte[]> files, String name, byte[] bytes, long total) throws IOException {
        if (!PackFiles.safe(name)) {
            throw new IOException("Invalid pack path: " + name);
        }
        if (bytes.length > 0x800000 || total + (long)bytes.length > 0x8000000L || files.size() >= 16384) {
            throw new IOException("Pack exceeds loader size limits");
        }
        if (files.putIfAbsent(name, bytes) != null) {
            throw new IOException("Duplicate pack entry: " + name);
        }
        return total + (long)bytes.length;
    }

    public static boolean safe(String name) {
        return name != null && !name.isBlank() && !name.startsWith("/") && !name.contains("\\") && !name.contains(":") && Arrays.stream(name.split("/", -1)).noneMatch(p -> p.isEmpty() || p.equals(".") || p.equals(".."));
    }

    public String text(String name) throws IOException {
        if ("sulkan/frame.glsl".equals(name)) {
            return GraphFrame.declaration();
        }
        if ("sulkan/shadows.glsl".equals(name) || "sulkan/shadow-filter.glsl".equals(name)) {
            String resource = name.equals("sulkan/shadows.glsl") ? "/assets/sulkan/shaders/include/native_shadows.glsl" : "/assets/sulkan/shaders/include/directional_shadow.glsl";
            try (InputStream stream = PackFiles.class.getResourceAsStream(resource);){
                if (stream == null) {
                    throw new IOException("Missing loader include " + resource);
                }
                String string = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                return string;
            }
        }
        if (!PackFiles.safe(name) || !this.files.containsKey(name)) {
            throw new IOException("Missing pack file: " + name);
        }
        return new String(this.files.get(name), StandardCharsets.UTF_8);
    }

    public byte[] binary(String name) throws IOException {
        if (!PackFiles.safe(name) || !this.files.containsKey(name)) {
            throw new IOException("Missing pack file: " + name);
        }
        return (byte[])this.files.get(name).clone();
    }

    public String shader(String name, Map<String, Double> defines) throws IOException {
        String source = this.expand(name, new ArrayDeque<String>(), new HashMap<String, Integer>());
        int end = source.indexOf(10);
        if (!source.startsWith("#version ") || end < 0) {
            throw new IOException(name + ": shader must start with #version");
        }
        StringBuilder header = new StringBuilder();
        defines.forEach((key, value) -> {
            if (!key.matches("[A-Z][A-Z0-9_]*") || !Double.isFinite(value)) {
                throw new IllegalArgumentException("Invalid shader define " + key);
            }
            String literal = value == Math.rint(value) && Math.abs(value) <= 2.147483647E9 ? Long.toString(value.longValue()) : value.toString();
            header.append("#define _SULKAN_ENABLED_").append((String)key).append(value > 0.0 ? " 1\n" : " 0\n");
            header.append("#define ").append((String)key).append(' ').append(literal).append('\n');
        });
        return source.substring(0, end + 1) + String.valueOf(header) + "#line 2 0\n" + source.substring(end + 1);
    }

    private String expand(String name, Deque<String> stack, Map<String, Integer> ids) throws IOException {
        if (stack.contains(name) || stack.size() >= 32) {
            throw new IOException("Include cycle/depth: " + String.valueOf(stack) + " -> " + name);
        }
        stack.addLast(name);
        int id = ids.computeIfAbsent(name, ignored -> ids.size());
        StringBuilder result = new StringBuilder();
        String[] lines = this.text(name).split("\n", -1);
        for (int line = 0; line < lines.length; ++line) {
            String trimmed = lines[line].trim();
            if (trimmed.startsWith("#include")) {
                Matcher matcher = Pattern.compile("#include\\s+\"([^\"]+)\"\\s*(?://.*)?").matcher(trimmed);
                if (!matcher.matches()) {
                    throw new IOException(name + ":" + (line + 1) + ": expected a quoted pack-root include");
                }
                String included = matcher.group(1);
                int includeId = ids.computeIfAbsent(included, ignored -> ids.size());
                result.append("#line 1 ").append(includeId).append('\n').append(this.expand(included, stack, ids));
                result.append("#line ").append(line + 2).append(' ').append(id).append('\n');
            } else {
                result.append(lines[line]).append('\n');
            }
            if (result.length() <= 0x800000) continue;
            throw new IOException("Expanded shader too large: " + name);
        }
        stack.removeLast();
        return result.toString();
    }
}

