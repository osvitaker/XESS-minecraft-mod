/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonParser
 *  com.mojang.renderpearl.api.GpuFormat
 */
package com.sulkan.shaders.graph;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.renderpearl.api.GpuFormat;
import com.sulkan.shaders.graph.GraphAllocations;
import com.sulkan.shaders.graph.GraphSceneCapture;
import com.sulkan.shaders.graph.PackFiles;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public record PackGraph(String name, Map<String, Resource> resources, List<Pass> passes, String present, Map<String, Double> options, Map<String, Option> optionDefinitions, List<SceneProgram> scenePrograms, Map<String, Texture> textures, List<String> sceneTargets, Map<String, Buffer> buffers, Map<String, Integer> materials, boolean shadows, Environment environment, long budgetBytes) {
    public int shadowQuality() {
        return this.shadows ? this.options.getOrDefault("SHADOW_QUALITY", 2.0).intValue() : 0;
    }

    public int shadowDistance() {
        return this.options.getOrDefault("SHADOW_DISTANCE", 128.0).intValue();
    }

    public static PackGraph parse(String json) {
        JsonObject root = JsonParser.parseString((String)json).getAsJsonObject();
        PackGraph.required(root, "version", "name", "resources", "passes", "present");
        PackGraph.keys(root, "version", "name", "resources", "passes", "present", "options", "budgetMiB", "scenePrograms", "textures", "sceneTargets", "buffers", "materials", "shadows", "environment");
        if (PackGraph.integer(root.get("version"), "version") != 1) {
            throw new IllegalArgumentException("Unsupported native pack version");
        }
        TreeMap options = new TreeMap();
        LinkedHashMap definitions = new LinkedHashMap();
        if (root.has("options")) {
            root.getAsJsonObject("options").entrySet().forEach(e -> {
                double value;
                if (!((String)e.getKey()).matches("[A-Z][A-Z0-9_]*")) {
                    throw new IllegalArgumentException("Invalid option define " + (String)e.getKey());
                }
                JsonElement raw = (JsonElement)e.getValue();
                ArrayList<Double> values = new ArrayList<Double>();
                String label = (String)e.getKey();
                if (raw.isJsonObject()) {
                    JsonObject option = raw.getAsJsonObject();
                    PackGraph.keys(option, "label", "default", "values");
                    PackGraph.required(option, "default", "values");
                    label = option.has("label") ? option.get("label").getAsString() : label;
                    value = option.get("default").getAsDouble();
                    option.getAsJsonArray("values").forEach(v -> values.add(v.getAsDouble()));
                    if (values.isEmpty() || values.size() > 128 || !values.contains(value) || values.stream().anyMatch(v -> !Double.isFinite(v))) {
                        throw new IllegalArgumentException("Invalid choices for " + (String)e.getKey());
                    }
                } else {
                    value = raw.getAsDouble();
                    values.add(value);
                }
                if (!Double.isFinite(value)) {
                    throw new IllegalArgumentException("Non-finite option " + (String)e.getKey());
                }
                options.put((String)e.getKey(), value);
                definitions.put((String)e.getKey(), new Option(label, value, List.copyOf(values)));
            });
        }
        if (!(!root.has("shadows") || root.get("shadows").isJsonPrimitive() && root.getAsJsonPrimitive("shadows").isBoolean())) {
            throw new IllegalArgumentException("shadows must be boolean");
        }
        if (root.has("shadows") && root.get("shadows").getAsBoolean()) {
            for (String control : List.of("SHADOW_QUALITY", "SHADOW_DISTANCE")) {
                Option option = (Option)definitions.get(control);
                if (option == null || !option.values().stream().anyMatch(v -> v != Math.rint(v) || (control.equals("SHADOW_QUALITY") ? v < 0.0 || v > 4.0 : v < 32.0 || v > 256.0))) continue;
                throw new IllegalArgumentException("Invalid native shadow control " + control);
            }
        }
        LinkedHashMap resources = new LinkedHashMap();
        root.getAsJsonObject("resources").entrySet().forEach(e -> {
            double scale;
            PackGraph.identifier((String)e.getKey());
            JsonObject r = ((JsonElement)e.getValue()).getAsJsonObject();
            PackGraph.keys(r, "format", "scale", "history", "size", "mipmaps");
            PackGraph.required(r, "format");
            GpuFormat format = GpuFormat.valueOf((String)r.get("format").getAsString());
            if (!format.hasColorAspect()) {
                throw new IllegalArgumentException("Graph output must be a color format");
            }
            double d = scale = r.has("scale") ? r.get("scale").getAsDouble() : 1.0;
            if (!Double.isFinite(scale) || scale <= 0.0 || scale > 2.0) {
                throw new IllegalArgumentException("Resource scale must be in (0, 2]");
            }
            int width = 0;
            int height = 0;
            int depth = 1;
            if (r.has("size")) {
                if (r.has("scale")) {
                    throw new IllegalArgumentException("Use size or scale, not both");
                }
                JsonArray size = r.getAsJsonArray("size");
                if (size.size() != 3) {
                    throw new IllegalArgumentException("Resource size must be [width,height,depth]");
                }
                width = PackGraph.integer(size.get(0), "width");
                height = PackGraph.integer(size.get(1), "height");
                depth = PackGraph.integer(size.get(2), "depth");
                if (width < 1 || height < 1 || depth < 1 || width > 16384 || height > 16384 || depth > 2048) {
                    throw new IllegalArgumentException("Invalid resource size");
                }
            }
            resources.put((String)e.getKey(), new Resource(format, scale, r.has("history") && r.get("history").getAsBoolean(), width, height, depth, r.has("mipmaps") && r.get("mipmaps").getAsBoolean()));
        });
        LinkedHashMap buffers = new LinkedHashMap();
        if (root.has("buffers")) {
            root.getAsJsonObject("buffers").entrySet().forEach(e -> {
                PackGraph.identifier((String)e.getKey());
                JsonObject b = ((JsonElement)e.getValue()).getAsJsonObject();
                PackGraph.keys(b, "bytes", "history");
                long bytes = PackGraph.integer(b.get("bytes"), "bytes");
                if (bytes < 4L || bytes % 4L != 0L || bytes > 0x20000000L) {
                    throw new IllegalArgumentException("Buffer size must be a multiple of 4, up to 512 MiB: " + (String)e.getKey());
                }
                buffers.put((String)e.getKey(), new Buffer(bytes, b.has("history") && b.get("history").getAsBoolean()));
            });
        }
        if (buffers.size() > 64) {
            throw new IllegalArgumentException("Too many storage buffers");
        }
        ArrayList<Pass> passes = new ArrayList<Pass>();
        HashSet<Object> names = new HashSet<Object>();
        for (JsonElement item : root.getAsJsonArray("passes")) {
            JsonObject p = item.getAsJsonObject();
            PackGraph.keys(p, "name", "fragment", "compute", "localSize", "reads", "writes", "buffers", "dispatch", "readConditions", "linearReads");
            PackGraph.required(p, "name", "reads", "writes");
            String name = p.get("name").getAsString();
            PackGraph.identifier(name);
            if (!names.add(name)) {
                throw new IllegalArgumentException("Duplicate pass " + (String)name);
            }
            if (p.has("fragment") == p.has("compute")) {
                throw new IllegalArgumentException("Pass must declare exactly one of fragment or compute");
            }
            String fragment = p.has("fragment") ? p.get("fragment").getAsString() : null;
            String compute = p.has("compute") ? p.get("compute").getAsString() : null;
            if (!PackFiles.safe(fragment == null ? compute : fragment)) {
                throw new IllegalArgumentException("Invalid shader path");
            }
            ArrayList<Integer> local = new ArrayList<Integer>(List.of(Integer.valueOf(8), Integer.valueOf(8), Integer.valueOf(1)));
            if (p.has("localSize")) {
                if (compute == null) {
                    throw new IllegalArgumentException("Only compute passes have localSize");
                }
                local.clear();
                p.getAsJsonArray("localSize").forEach(e -> local.add(PackGraph.integer(e, "localSize")));
                if (local.size() != 3 || local.stream().anyMatch(v -> v < 1 || v > 1024)) {
                    throw new IllegalArgumentException("Compute localSize must be [x,y,z]");
                }
            }
            LinkedHashMap reads = new LinkedHashMap();
            p.getAsJsonObject("reads").entrySet().forEach(e -> {
                if (!((String)e.getKey()).matches("[A-Za-z_][A-Za-z0-9_]*")) {
                    throw new IllegalArgumentException("Invalid sampler " + (String)e.getKey());
                }
                reads.put((String)e.getKey(), ((JsonElement)e.getValue()).getAsString());
            });
            ArrayList writes = new ArrayList();
            p.getAsJsonArray("writes").forEach(e -> writes.add(e.getAsString()));
            LinkedHashMap bindings = new LinkedHashMap();
            if (p.has("buffers")) {
                p.getAsJsonObject("buffers").entrySet().forEach(e -> {
                    if (compute == null) {
                        throw new IllegalArgumentException("Storage buffers currently require compute");
                    }
                    JsonObject binding = ((JsonElement)e.getValue()).getAsJsonObject();
                    PackGraph.keys(binding, "resource", "access");
                    PackGraph.required(binding, "resource", "access");
                    String resource = binding.get("resource").getAsString();
                    String access = binding.get("access").getAsString();
                    if (!List.of("read", "write").contains(access) || !buffers.containsKey(PackGraph.current(resource)) || PackGraph.previous(resource) && (access.equals("write") || !((Buffer)buffers.get((Object)PackGraph.current((String)resource))).history)) {
                        throw new IllegalArgumentException("Invalid buffer binding " + (String)e.getKey());
                    }
                    bindings.put((String)e.getKey(), new BufferBinding(resource, access.equals("write")));
                });
            }
            HashSet<Object> shaderNames = new HashSet<Object>();
            shaderNames.addAll(reads.keySet());
            for (String string : bindings.keySet()) {
                if (shaderNames.add(string)) continue;
                throw new IllegalArgumentException("Duplicate shader binding " + string);
            }
            for (String string : shaderNames) {
                if (string.matches("[A-Za-z_][A-Za-z0-9_]*") && !string.startsWith("gl_") && !string.startsWith("Sulkan") && !string.matches("Output[0-9]+")) continue;
                throw new IllegalArgumentException("Invalid or reserved shader binding " + string);
            }
            ArrayList dispatch = new ArrayList();
            if (p.has("dispatch")) {
                p.getAsJsonArray("dispatch").forEach(e -> dispatch.add(PackGraph.integer(e, "dispatch")));
            }
            if (!dispatch.isEmpty() && (compute == null || dispatch.size() != 3 || dispatch.stream().anyMatch(v -> v < 1 || v > 0x1000000))) {
                throw new IllegalArgumentException("dispatch must specify three positive compute extents");
            }
            if (writes.size() > 8 || new HashSet(writes).size() != writes.size() || writes.isEmpty() && (compute == null || dispatch.isEmpty() || bindings.values().stream().noneMatch(BufferBinding::write))) {
                throw new IllegalArgumentException("Pass requires image outputs or a buffer writer with explicit dispatch: " + (String)name);
            }
            passes.add(new Pass(name, fragment, compute, List.copyOf(local), Collections.unmodifiableMap(reads), List.copyOf(writes), Collections.unmodifiableMap(bindings), List.copyOf(dispatch)));
        }
        if (passes.isEmpty() || passes.size() > 128 || resources.size() > 256) {
            throw new IllegalArgumentException("Graph exceeds resource/pass limits");
        }
        String present = root.get("present").getAsString();
        LinkedHashMap textures = new LinkedHashMap();
        if (root.has("textures")) {
            root.getAsJsonObject("textures").entrySet().forEach(e -> {
                String wrap;
                PackGraph.identifier((String)e.getKey());
                JsonObject texture = ((JsonElement)e.getValue()).getAsJsonObject();
                PackGraph.keys(texture, "source", "filter", "wrap");
                String path = texture.get("source").getAsString();
                String filter = texture.has("filter") ? texture.get("filter").getAsString() : "nearest";
                String string = wrap = texture.has("wrap") ? texture.get("wrap").getAsString() : "clamp";
                if (!path.equals("$minecraft/clouds") && !PackFiles.safe(path) || !List.of("nearest", "linear").contains(filter) || !List.of("clamp", "repeat").contains(wrap)) {
                    throw new IllegalArgumentException("Invalid custom texture " + (String)e.getKey());
                }
                textures.put((String)e.getKey(), new Texture(path, filter.equals("linear"), wrap.equals("repeat")));
            });
        }
        ArrayList sceneTargets = new ArrayList();
        if (root.has("sceneTargets")) {
            root.getAsJsonArray("sceneTargets").forEach(e -> sceneTargets.add(e.getAsString()));
        }
        if (sceneTargets.size() > 7 || new HashSet(sceneTargets).size() != sceneTargets.size()) {
            throw new IllegalArgumentException("sceneTargets must contain up to 7 distinct resources");
        }
        for (Object target : sceneTargets) {
            Resource resource = (Resource)resources.get(target);
            if (resource != null && !resource.history && resource.depth == 1 && resource.scale == 1.0 && resource.fixedWidth == 0) continue;
            throw new IllegalArgumentException("Scene targets must be full-resolution, non-history 2D resources: " + (String)target);
        }
        ArrayList<SceneProgram> scenePrograms = new ArrayList<SceneProgram>();
        if (root.has("scenePrograms")) {
            for (JsonElement entry : root.getAsJsonArray("scenePrograms")) {
                JsonObject rule = entry.getAsJsonObject();
                PackGraph.keys(rule, "pipeline", "vertex", "fragment", "writes", "textures");
                String selector = rule.get("pipeline").getAsString();
                String vertex = rule.get("vertex").getAsString();
                String fragment = rule.get("fragment").getAsString();
                if (!(selector.matches("[a-z0-9_.-]+:[a-z0-9/_.-]+\\*?") && PackFiles.safe(vertex) && PackFiles.safe(fragment))) {
                    throw new IllegalArgumentException("Invalid scene program selector or path");
                }
                ArrayList writes = new ArrayList();
                if (rule.has("writes")) {
                    rule.getAsJsonArray("writes").forEach(e -> writes.add(e.getAsString()));
                }
                if (!sceneTargets.containsAll(writes) || new HashSet(writes).size() != writes.size()) {
                    throw new IllegalArgumentException("Scene program writes must name distinct sceneTargets");
                }
                LinkedHashMap assets = new LinkedHashMap();
                if (rule.has("textures")) {
                    rule.getAsJsonObject("textures").entrySet().forEach(e -> {
                        String binding = (String)e.getKey();
                        String asset = ((JsonElement)e.getValue()).getAsString();
                        if (!binding.matches("[A-Za-z_][A-Za-z0-9_]*") || binding.startsWith("gl_") || binding.startsWith("Sulkan") || !textures.containsKey(asset) && !GraphSceneCapture.isInput(asset)) {
                            throw new IllegalArgumentException("Invalid scene texture binding " + binding);
                        }
                        assets.put(binding, asset);
                    });
                }
                scenePrograms.add(new SceneProgram(selector, vertex, fragment, List.copyOf(writes), Collections.unmodifiableMap(assets)));
            }
        }
        long budgetMiB = root.has("budgetMiB") ? (long)PackGraph.integer(root.get("budgetMiB"), "budgetMiB") : 512L;
        LinkedHashMap materials = new LinkedHashMap();
        if (root.has("materials")) {
            root.getAsJsonObject("materials").entrySet().forEach(e -> {
                int id = PackGraph.integer((JsonElement)e.getValue(), "material ID");
                if (id < 1 || id > 65535 || !((String)e.getKey()).matches("[a-z0-9_.-]+:[a-z0-9/_.-]+(\\[[a-z0-9_=,.-]+\\])?")) {
                    throw new IllegalArgumentException("Invalid material selector or ID: " + (String)e.getKey());
                }
                materials.put((String)e.getKey(), id);
            });
        }
        if (materials.size() > 16384) {
            throw new IllegalArgumentException("Too many material selectors");
        }
        if (budgetMiB < 1L || budgetMiB > 2048L) {
            throw new IllegalArgumentException("budgetMiB must be 1..2048");
        }
        Environment environment = new Environment(false, false);
        if (root.has("environment")) {
            JsonObject env = root.getAsJsonObject("environment");
            PackGraph.keys(env, "sky", "clouds");
            for (Map.Entry field : env.entrySet()) {
                if (((JsonElement)field.getValue()).isJsonPrimitive() && ((JsonElement)field.getValue()).getAsJsonPrimitive().isBoolean()) continue;
                throw new IllegalArgumentException("Environment flags must be boolean");
            }
            environment = new Environment(env.has("sky") && env.get("sky").getAsBoolean(), env.has("clouds") && env.get("clouds").getAsBoolean());
        }
        for (int i = 0; i < passes.size(); ++i) {
            JsonObject raw = root.getAsJsonArray("passes").get(i).getAsJsonObject();
            Pass pass = (Pass)passes.get(i);
            LinkedHashMap conditions = new LinkedHashMap();
            if (raw.has("readConditions")) {
                raw.getAsJsonObject("readConditions").entrySet().forEach(e -> {
                    if (!pass.reads.containsKey(e.getKey())) {
                        throw new IllegalArgumentException("Unknown conditional sampler " + (String)e.getKey());
                    }
                    ArrayList controls = new ArrayList();
                    for (JsonElement control : ((JsonElement)e.getValue()).getAsJsonArray()) {
                        ArrayList<String> clause = new ArrayList<String>();
                        if (control.isJsonArray()) {
                            control.getAsJsonArray().forEach(term -> clause.add(term.getAsString()));
                        } else {
                            clause.add(control.getAsString());
                        }
                        if (clause.isEmpty()) {
                            throw new IllegalArgumentException("Empty read conjunction");
                        }
                        for (String key : clause) {
                            if (options.containsKey(key)) continue;
                            throw new IllegalArgumentException("Unknown read condition " + key);
                        }
                        controls.add(List.copyOf(clause));
                    }
                    if (controls.isEmpty()) {
                        throw new IllegalArgumentException("Empty read condition");
                    }
                    conditions.put((String)e.getKey(), List.copyOf(controls));
                });
            }
            HashSet<String> hashSet = new HashSet<String>();
            if (raw.has("linearReads")) {
                for (JsonElement binding : raw.getAsJsonArray("linearReads")) {
                    String key = binding.getAsString();
                    if (!pass.reads.containsKey(key)) {
                        throw new IllegalArgumentException("Unknown linear sampler " + key);
                    }
                    String resource = PackGraph.current(pass.reads.get(key));
                    if (!resources.containsKey(resource) || ((Resource)resources.get((Object)resource)).format.name().endsWith("_UINT")) {
                        throw new IllegalArgumentException("Linear reads require a filterable graph color resource");
                    }
                    hashSet.add(key);
                }
            }
            passes.set(i, new Pass(pass.name, pass.fragment, pass.compute, pass.localSize, pass.reads, pass.writes, pass.buffers, pass.dispatch, Map.copyOf(conditions), Set.copyOf(hashSet)));
        }
        PackGraph graph = new PackGraph(root.get("name").getAsString(), Collections.unmodifiableMap(resources), List.copyOf(passes), present, Map.copyOf(options), Collections.unmodifiableMap(definitions), List.copyOf(scenePrograms), Collections.unmodifiableMap(textures), List.copyOf(sceneTargets), Collections.unmodifiableMap(buffers), Collections.unmodifiableMap(materials), root.has("shadows") && root.get("shadows").getAsBoolean(), environment, budgetMiB * 1024L * 1024L);
        graph.schedule();
        return graph;
    }

    public PackGraph withOptions(Map<String, Double> overrides) {
        TreeMap<String, Double> selected = new TreeMap<String, Double>(this.options);
        overrides.forEach((key, value) -> {
            Option definition = this.optionDefinitions.get(key);
            if (definition == null || !definition.values.contains(value)) {
                throw new IllegalArgumentException("Unsupported option value " + key + "=" + value);
            }
            selected.put((String)key, (Double)value);
        });
        return new PackGraph(this.name, this.resources, this.passes, this.present, Map.copyOf(selected), this.optionDefinitions, this.scenePrograms, this.textures, this.sceneTargets, this.buffers, this.materials, this.shadows, this.environment, this.budgetBytes);
    }

    public List<Pass> schedule() {
        HashMap<String, Pass> producers = new HashMap<String, Pass>();
        for (Pass pass2 : this.passes) {
            for (String string : pass2.outputs()) {
                if (!string.startsWith("$buffer/") || producers.put(string, pass2) == null) continue;
                throw new IllegalArgumentException("Multiple writers for " + string);
            }
            Iterator<Pass> shape = null;
            for (String output3 : pass2.writes) {
                if (this.sceneTargets.contains(output3)) {
                    throw new IllegalArgumentException("Scene target cannot also have a post-scene writer: " + output3);
                }
                Resource resource2 = this.resources.get(output3);
                if (resource2 == null) {
                    throw new IllegalArgumentException("Undeclared output " + output3);
                }
                if (shape != null && !((Resource)((Object)shape)).sameShape(resource2)) {
                    throw new IllegalArgumentException("Pass outputs must have equal dimensions: " + pass2.name);
                }
                shape = resource2;
                if (!pass2.isCompute() && resource2.depth > 1) {
                    throw new IllegalArgumentException("Volume outputs require compute: " + output3);
                }
                if (producers.put(output3, pass2) == null) continue;
                throw new IllegalArgumentException("Multiple writers for " + output3 + "; use a new resource name");
            }
        }
        if (!producers.containsKey(this.present) && !this.sceneTargets.contains(this.present)) {
            throw new IllegalArgumentException("No producer for presented resource " + this.present);
        }
        if (this.resources.get((Object)this.present).depth > 1) {
            throw new IllegalArgumentException("Cannot present a volume");
        }
        if (this.resources.get((Object)this.present).format.name().endsWith("_UINT") || this.resources.get((Object)this.present).format.name().endsWith("_SINT")) {
            throw new IllegalArgumentException("Presented resource must use a normalized or floating-point format");
        }
        for (Pass pass2 : this.passes) {
            for (String string : pass2.inputs()) {
                if (string.equals("$scene") || string.equals("$depth") || string.equals("$handDepth") || string.equals("$weather") || GraphSceneCapture.isInput(string) || string.startsWith("$texture/") && this.textures.containsKey(string.substring(9))) continue;
                String name = PackGraph.current(string);
                if (!producers.containsKey(name) && !this.sceneTargets.contains(name)) {
                    throw new IllegalArgumentException("No producer for " + string);
                }
                if (PackGraph.previous(string) && !(!name.startsWith("$buffer/") ? this.resources.get((Object)name).history : this.buffers.get((Object)name.substring((int)8)).history)) {
                    throw new IllegalArgumentException("Previous-frame input is not history: " + string);
                }
                if (PackGraph.previous(string) || !pass2.outputs().contains(string)) continue;
                throw new IllegalArgumentException("Resource feedback in " + pass2.name);
            }
        }
        ArrayList<Pass> result = new ArrayList<Pass>();
        HashMap<Pass, Integer> state = new HashMap<Pass, Integer>();
        for (Pass pass3 : this.passes) {
            PackGraph.visit(pass3, producers, state, new ArrayList<Pass>());
        }
        state.clear();
        producers.replaceAll((resource, pass) -> pass.selected(this.options));
        PackGraph.visit((Pass)producers.get(this.present), producers, state, result);
        for (int i = 0; i < result.size(); ++i) {
            for (String input : ((Pass)result.get(i)).inputs()) {
                if (!PackGraph.previous(input)) continue;
                PackGraph.visit((Pass)producers.get(PackGraph.current(input)), producers, state, result);
            }
        }
        return List.copyOf(result);
    }

    private static void visit(Pass pass, Map<String, Pass> producers, Map<Pass, Integer> state, List<Pass> result) {
        if (pass == null) {
            return;
        }
        int mark = state.getOrDefault(pass, 0);
        if (mark == 1) {
            throw new IllegalArgumentException("Pass dependency cycle at " + pass.name);
        }
        if (mark == 2) {
            return;
        }
        state.put(pass, 1);
        for (String input : pass.inputs()) {
            if (input.startsWith("$") && !input.startsWith("$buffer/") || PackGraph.previous(input)) continue;
            PackGraph.visit(producers.get(input), producers, state, result);
        }
        state.put(pass, 2);
        result.add(pass);
    }

    public long allocationBytes(int width, int height) {
        long bytes = this.bufferBytes();
        for (Resource r : GraphAllocations.plan(this).slots()) {
            bytes = Math.addExact(bytes, Math.multiplyExact(r.bytes(width, height), r.history ? 2 : 1));
        }
        if (bytes > this.budgetBytes) {
            throw new IllegalArgumentException("Pack requires " + bytes / 0x100000L + " MiB of targets; budget is " + this.budgetBytes / 0x100000L + " MiB");
        }
        return bytes;
    }

    public long bufferBytes() {
        HashSet used = new HashSet();
        this.schedule().forEach(p -> p.buffers.values().forEach(b -> used.add(PackGraph.current(b.resource))));
        return used.stream().mapToLong(name -> this.buffers.get((Object)name).bytes * (long)(this.buffers.get((Object)name).history ? 2 : 1)).sum();
    }

    public static boolean previous(String name) {
        return name.endsWith("@previous");
    }

    public static String current(String name) {
        return PackGraph.previous(name) ? name.substring(0, name.length() - 9) : name;
    }

    private static void identifier(String name) {
        if (!name.matches("[a-z][a-z0-9_.-]*")) {
            throw new IllegalArgumentException("Invalid resource/pass name " + name);
        }
    }

    private static void keys(JsonObject object, String ... allowed) {
        if (object == null) {
            throw new IllegalArgumentException("Missing native pack object");
        }
        Set<String> valid = Set.of(allowed);
        for (String key : object.keySet()) {
            if (valid.contains(key)) continue;
            throw new IllegalArgumentException("Unknown native pack field: " + key);
        }
    }

    private static void required(JsonObject object, String ... fields) {
        for (String field : fields) {
            if (object.has(field) && !object.get(field).isJsonNull()) continue;
            throw new IllegalArgumentException("Missing native pack field: " + field);
        }
    }

    private static int integer(JsonElement value, String field) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected integer for " + field);
        }
        try {
            return value.getAsBigDecimal().intValueExact();
        }
        catch (ArithmeticException invalid) {
            throw new IllegalArgumentException("Expected 32-bit integer for " + field, invalid);
        }
    }

    public record Environment(boolean sky, boolean clouds) {
    }

    public record Option(String label, double defaultValue, List<Double> values) {
    }

    public record Pass(String name, String fragment, String compute, List<Integer> localSize, Map<String, String> reads, List<String> writes, Map<String, BufferBinding> buffers, List<Integer> dispatch, Map<String, List<List<String>>> readConditions, Set<String> linearReads) {
        public Pass(String name, String fragment, String compute, List<Integer> localSize, Map<String, String> reads, List<String> writes, Map<String, BufferBinding> buffers, List<Integer> dispatch) {
            this(name, fragment, compute, localSize, reads, writes, buffers, dispatch, Map.of(), Set.of());
        }

        Pass selected(Map<String, Double> options) {
            LinkedHashMap<String, String> active = new LinkedHashMap<String, String>(this.reads);
            this.readConditions.forEach((binding, controls) -> {
                if (controls.stream().noneMatch(clause -> clause.stream().allMatch(key -> options.getOrDefault(key, 0.0) > 0.0))) {
                    active.remove(binding);
                }
            });
            return new Pass(this.name, this.fragment, this.compute, this.localSize, Collections.unmodifiableMap(active), this.writes, this.buffers, this.dispatch, this.readConditions, this.linearReads);
        }

        public boolean isCompute() {
            return this.compute != null;
        }

        List<String> inputs() {
            ArrayList<String> inputs = new ArrayList<String>(this.reads.values());
            this.buffers.values().stream().filter(b -> !b.write).forEach(b -> inputs.add("$buffer/" + b.resource));
            return inputs;
        }

        List<String> outputs() {
            ArrayList<String> outputs = new ArrayList<String>(this.writes);
            this.buffers.values().stream().filter(BufferBinding::write).forEach(b -> outputs.add("$buffer/" + b.resource));
            return outputs;
        }
    }

    public record Resource(GpuFormat format, double scale, boolean history, int fixedWidth, int fixedHeight, int depth, boolean mipmaps) {
        public int width(int extent) {
            return this.fixedWidth > 0 ? this.fixedWidth : Math.max(1, (int)Math.ceil((double)extent * this.scale));
        }

        public int height(int extent) {
            return this.fixedHeight > 0 ? this.fixedHeight : Math.max(1, (int)Math.ceil((double)extent * this.scale));
        }

        public boolean sameShape(Resource other) {
            return this.scale == other.scale && this.fixedWidth == other.fixedWidth && this.fixedHeight == other.fixedHeight && this.depth == other.depth;
        }

        public int mipLevels(int width, int height) {
            return this.mipmaps ? 32 - Integer.numberOfLeadingZeros(Math.max(Math.max(this.width(width), this.height(height)), this.depth)) : 1;
        }

        public long bytes(int width, int height) {
            long bytes = 0L;
            int w = this.width(width);
            int h = this.height(height);
            int d = this.depth;
            for (int mip = 0; mip < this.mipLevels(width, height); ++mip) {
                bytes = Math.addExact(bytes, (long)w * (long)h * (long)d * (long)this.format.blockSize());
                w = Math.max(1, w / 2);
                h = Math.max(1, h / 2);
                d = Math.max(1, d / 2);
            }
            return bytes;
        }
    }

    public record SceneProgram(String pipeline, String vertex, String fragment, List<String> writes, Map<String, String> textures) {
        public boolean matches(String name) {
            return this.pipeline.endsWith("*") ? name.startsWith(this.pipeline.substring(0, this.pipeline.length() - 1)) : name.equals(this.pipeline);
        }
    }

    public record Buffer(long bytes, boolean history) {
    }

    public record BufferBinding(String resource, boolean write) {
    }

    public record Texture(String source, boolean linear, boolean repeat) {
    }
}

