package dev.anya.themenuworks.layout;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Bounded, validated JSON with last-good backup and same-directory atomic replacement. */
public final class LayoutIO {
    public static final int MAX_BYTES = 256 * 1024;
    public static final int MAX_ELEMENTS = 96;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Set<String> ACTIONS = Set.of("singleplayer", "multiplayer", "realms", "mods",
            "options", "quit", "accessibility", "language");
    private static final Set<String> REQUIRED_ACTIONS = Set.of("singleplayer", "multiplayer", "options", "quit");
    private static final Set<String> LAYOUT_FIELDS = Set.of("version", "phase", "name", "elements");
    private static final Set<String> ELEMENT_FIELDS = Set.of("id", "kind", "anchor", "x", "y", "width", "height",
            "rotation", "visible", "locked", "keepAspect", "background", "asset", "hoverAsset", "text", "action", "color");
    private final Path directory;
    private final Phase phase;
    private final String stem;
    private Path preservedInvalidPath;

    public LayoutIO(Path directory) {
        this(directory, Phase.TITLE);
    }

    public LayoutIO(Path directory, Phase phase) {
        if (phase == null) throw new IllegalArgumentException("Layout phase is required");
        this.directory = directory.toAbsolutePath().normalize();
        this.phase = phase;
        this.stem = switch (phase) {
            case TITLE -> "layout";
            case RESOURCE_LOAD -> "loading-layout";
            case BOOTSTRAP -> "bootstrap-layout";
        };
    }

    public Phase phase() { return phase; }
    public Path currentPath() { return directory.resolve(stem + ".json"); }
    public Path backupPath() { return directory.resolve(stem + ".last-good.json"); }

    /** Non-null after a save preserved an invalid original instead of overwriting its bytes. */
    public Path preservedInvalidPath() { return preservedInvalidPath; }

    public record LoadResult(Layout layout, boolean valid, boolean recovered, String message) {}

    public LoadResult load() {
        if (!Files.exists(currentPath(), LinkOption.NOFOLLOW_LINKS)) {
            if (Files.exists(backupPath(), LinkOption.NOFOLLOW_LINKS)) {
                try {
                    return new LoadResult(read(backupPath()), true, true,
                            "Saved layout is missing. Using last-good backup; files were left untouched.");
                } catch (IOException | IllegalArgumentException ignored) {
                    return new LoadResult(Layout.demo(phase), false, false,
                            "Saved layout is missing and backup is invalid. " + fallbackName() + " retained.");
                }
            }
            return new LoadResult(Layout.demo(phase), true, false, "Demonstration layout (no saved layout yet)");
        }
        String failure;
        try {
            return new LoadResult(read(currentPath()), true, false, "Loaded " + currentPath().getFileName());
        } catch (IOException | IllegalArgumentException exception) {
            failure = exception.getMessage();
        }
        if (Files.exists(backupPath(), LinkOption.NOFOLLOW_LINKS)) {
            try {
                return new LoadResult(read(backupPath()), true, true,
                        "Saved layout failed: " + failure + ". Using last-good backup; original was left untouched.");
            } catch (IOException | IllegalArgumentException ignored) {
                // Do not replace a malformed current or backup file while loading.
            }
        }
        return new LoadResult(Layout.demo(phase), false, false,
                "Saved layout failed: " + failure + ". " + fallbackName() + " retained; original was left untouched.");
    }

    private String fallbackName() {
        return switch (phase) {
            case TITLE -> "Vanilla title";
            case RESOURCE_LOAD -> "Vanilla loading screen";
            case BOOTSTRAP -> "Native bootstrap window";
        };
    }

    public void save(Layout layout) throws IOException {
        final byte[] bytes;
        try {
            require(layout != null && layout.phase == phase, "Cannot save a different phase into " + currentPath().getFileName());
            bytes = toJson(layout).getBytes(StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Layout was not saved: " + exception.getMessage(), exception);
        }
        if (Files.isSymbolicLink(directory) || Files.isSymbolicLink(currentPath())
                || Files.isSymbolicLink(backupPath())) {
            throw new IOException("Refusing to replace a symbolic-link layout path");
        }
        Files.createDirectories(directory);
        preservedInvalidPath = null;
        if (Files.exists(currentPath(), LinkOption.NOFOLLOW_LINKS)) {
            byte[] oldBytes = null;
            try {
                byte[] existing = readBytes(currentPath());
                require(parse(decode(existing)).phase == phase, "Saved layout has a different phase");
                oldBytes = existing;
            } catch (IOException | IllegalArgumentException invalid) {
                // Preserve the original verbatim, including oversized data, without loading it in memory.
                preservedInvalidPath = directory.resolve(stem + ".invalid-" + UUID.randomUUID() + ".json");
                move(currentPath(), preservedInvalidPath, false);
            }
            if (oldBytes != null) atomicWrite(backupPath(), oldBytes);
        }
        atomicWrite(currentPath(), bytes);
    }

    private Layout read(Path path) throws IOException {
        Layout layout = parse(decode(readBytes(path)));
        require(layout.phase == phase, "Layout phase does not match " + path.getFileName());
        return layout;
    }

    private static String decode(byte[] bytes) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static byte[] readBytes(Path path) throws IOException {
        if (Files.isSymbolicLink(path) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Not a regular layout file: " + path.getFileName());
        }
        long size = Files.size(path);
        if (size > MAX_BYTES) throw new IOException("Layout exceeds " + MAX_BYTES + " bytes");
        // readNBytes also bounds allocation if an external editor grows the file after the size check.
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new IOException("Layout exceeds " + MAX_BYTES + " bytes");
            return bytes;
        }
    }

    private void atomicWrite(Path target, byte[] bytes) throws IOException {
        Path temporary = Files.createTempFile(directory, stem + "-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            move(temporary, target, true);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void move(Path source, Path target, boolean replace) throws IOException {
        try {
            if (replace) Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            // Refuse a non-atomic replacement of the live layout. The caller sees the error and
            // the previous layout remains on disk, rather than leaving a truncated configuration.
            throw new IOException("Filesystem cannot atomically replace the layout", unsupported);
        }
    }

    public static String toJson(Layout layout) {
        validate(layout);
        String json = GSON.toJson(layout) + "\n";
        if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Layout exceeds " + MAX_BYTES + " bytes");
        }
        return json;
    }

    public static Layout parse(String json) {
        if (json == null || json.length() > MAX_BYTES || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Layout is missing or exceeds " + MAX_BYTES + " bytes");
        }
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            JsonElement tree = readStrict(reader, 0, new int[]{0});
            if (reader.peek() != JsonToken.END_DOCUMENT || !tree.isJsonObject()) {
                throw new IllegalArgumentException("Expected one JSON layout object");
            }
            JsonObject object = tree.getAsJsonObject();
            checkFields(object, LAYOUT_FIELDS, "layout");
            if (!object.has("version") || !object.has("elements")) {
                throw new IllegalArgumentException("Layout requires version and elements");
            }
            requireNumber(object, "version", true);
            int sourceVersion = object.get("version").getAsInt();
            if (sourceVersion == 1) {
                require(!object.has("phase"), "Legacy version 1 layouts must omit phase");
                // Migration is in memory only. Loading never rewrites the user's original bytes.
                object.addProperty("version", Layout.CURRENT_VERSION);
                object.addProperty("phase", Phase.TITLE.name());
            } else {
                require(sourceVersion == Layout.CURRENT_VERSION, "Unsupported layout version: " + sourceVersion);
                require(object.has("phase"), "Version 2 layouts require an explicit phase");
                requireString(object, "phase");
            }
            requireString(object, "name");
            JsonElement elements = object.get("elements");
            if (!elements.isJsonArray()) throw new IllegalArgumentException("elements must be an array");
            for (JsonElement element : elements.getAsJsonArray()) {
                if (!element.isJsonObject()) throw new IllegalArgumentException("Each element must be an object");
                JsonObject definition = element.getAsJsonObject();
                checkFields(definition, ELEMENT_FIELDS, "element");
                for (String field : Set.of("id", "kind", "anchor", "asset", "hoverAsset", "text", "action")) {
                    requireString(definition, field);
                }
                for (String field : Set.of("x", "y", "width", "height", "rotation")) {
                    requireNumber(definition, field, false);
                }
                requireNumber(definition, "color", true);
                for (String field : Set.of("visible", "locked", "keepAspect", "background")) {
                    if (definition.has(field)) require(definition.get(field).isJsonPrimitive()
                            && definition.getAsJsonPrimitive(field).isBoolean(), field + " must be a boolean");
                }
            }
            Layout layout = GSON.fromJson(tree, Layout.class);
            validate(layout);
            return layout;
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof IllegalArgumentException invalid) throw invalid;
            throw new IllegalArgumentException("Invalid layout JSON: " + exception.getMessage(), exception);
        }
    }

    private static void checkFields(JsonObject object, Set<String> allowed, String context) {
        for (String field : object.keySet()) if (!allowed.contains(field)) {
            throw new IllegalArgumentException("Unknown " + context + " field: " + field);
        }
    }

    private static void requireString(JsonObject object, String field) {
        if (object.has(field)) require(object.get(field).isJsonPrimitive()
                && object.getAsJsonPrimitive(field).isString(), field + " must be a string");
    }

    private static void requireNumber(JsonObject object, String field, boolean integer) {
        if (!object.has(field)) return;
        require(object.get(field).isJsonPrimitive() && object.getAsJsonPrimitive(field).isNumber(),
                field + " must be a number");
        if (integer) {
            try {
                object.get(field).getAsBigDecimal().intValueExact();
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException(field + " must be a 32-bit integer", exception);
            }
        }
    }

    /** Gson's tree parser is deliberately lenient; consume tokens directly to reject malformed JSON. */
    private static JsonElement readStrict(JsonReader reader, int depth, int[] tokens) throws IOException {
        if (depth > 12 || ++tokens[0] > 12000) throw new IllegalArgumentException("Layout JSON is too complex");
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (object.has(name)) throw new IllegalArgumentException("Duplicate JSON field: " + name);
                    object.add(name, readStrict(reader, depth + 1, tokens));
                }
                reader.endObject();
                yield object;
            }
            case BEGIN_ARRAY -> {
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) array.add(readStrict(reader, depth + 1, tokens));
                reader.endArray();
                yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NUMBER -> {
                String number = reader.nextString();
                if (number.length() > 48) throw new IllegalArgumentException("JSON number is too long");
                yield new JsonPrimitive(new BigDecimal(number));
            }
            case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
            case NULL -> {
                reader.nextNull();
                yield JsonNull.INSTANCE;
            }
            default -> throw new IllegalArgumentException("Unexpected JSON token: " + reader.peek());
        };
    }

    public static void validate(Layout layout) {
        require(layout != null, "Layout is missing");
        require(layout.version == Layout.CURRENT_VERSION, "Unsupported layout version: " + layout.version);
        require(layout.phase != null, "Unknown or missing layout phase");
        require(layout.name != null && !layout.name.isBlank() && layout.name.length() <= 96, "Invalid layout name");
        require(layout.elements != null && layout.elements.size() <= MAX_ELEMENTS, "Too many or missing elements");
        Set<String> ids = new HashSet<>();
        Set<String> visibleActions = new HashSet<>();
        boolean visibleProgress = false;
        boolean visibleStatus = false;
        for (Element element : layout.elements) {
            require(element != null, "Null element");
            require(element.id != null && element.id.matches("[A-Za-z0-9_-]{1,64}"), "Invalid element ID");
            require(ids.add(element.id), "Duplicate element ID: " + element.id);
            require(element.kind != null && element.anchor != null, "Unknown kind or anchor for " + element.id);
            require(finiteRange(element.x, -8192, 8192) && finiteRange(element.y, -8192, 8192),
                    "Invalid position for " + element.id);
            require(finiteRange(element.width, LayoutGeometry.minimumWidth(element), 4096)
                            && finiteRange(element.height, LayoutGeometry.minimumHeight(element), 4096),
                    "Invalid size for " + element.id);
            require(finiteRange(element.rotation, -36000, 36000), "Invalid rotation for " + element.id);
            require(element.text != null && element.text.length() <= 512 && !hasUnsafeControl(element.text),
                    "Invalid text for " + element.id);
            require(validAsset(element.asset) && validAsset(element.hoverAsset), "Unsafe asset path for " + element.id);
            require(element.action != null && element.action.length() <= 2048, "Invalid action for " + element.id);
            require(!element.background || !element.kind.isProtected(), "Controls and loading indicators cannot be backgrounds");
            if (element.kind == Kind.IMAGE) require(!element.asset.isEmpty(), "Image has no asset: " + element.id);
            if (element.kind == Kind.BUTTON) {
                require(layout.phase == Phase.TITLE, "Loading layouts cannot contain buttons or actions");
                require(ACTIONS.contains(element.action) || validUrlAction(element.action), "Unsupported button action: " + element.action);
                if (element.visible) visibleActions.add(element.action);
            } else require(element.action.isEmpty(), "Only buttons can have actions: " + element.id);
            if (element.kind.isIndicator()) {
                require(layout.phase == Phase.RESOURCE_LOAD || layout.phase == Phase.BOOTSTRAP,
                        "Loading indicators require the RESOURCE_LOAD or BOOTSTRAP phase");
                require(element.asset.isEmpty() && element.hoverAsset.isEmpty(), "Loading indicators cannot use image assets");
                require(element.text.isEmpty(), "Loading indicator text comes from actual runtime state");
                if (element.visible && element.kind == Kind.PROGRESS) visibleProgress = true;
                if (element.visible && element.kind == Kind.STATUS) visibleStatus = true;
            }
        }
        if (layout.phase == Phase.TITLE) {
            require(visibleActions.containsAll(REQUIRED_ACTIONS),
                    "Keep Singleplayer, Multiplayer, Options and Quit visible and functional");
        } else {
            require(visibleProgress && visibleStatus, "Keep actual loading progress and status visible");
        }
    }

    public static boolean validAsset(String asset) {
        if (asset == null || asset.length() > 256 || hasUnsafeControl(asset)) return false;
        if (asset.isEmpty()) return true;
        String path = asset.startsWith("builtin:") ? asset.substring("builtin:".length()) : asset;
        if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")
                || path.contains("\\") || path.contains(":") || path.contains("%") || path.contains("\u0000")) return false;
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) return false;
        }
        return true;
    }

    public static boolean validUrlAction(String action) {
        if (action == null || !action.startsWith("url:https://") || action.length() > 2048 || hasUnsafeControl(action)) return false;
        try {
            URI uri = URI.create(action.substring(4));
            return "https".equals(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isEmpty()
                    && uri.getRawUserInfo() == null && (uri.getPort() == -1 || uri.getPort() == 443);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private static boolean hasUnsafeControl(String text) {
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (Character.isISOControl(character)) return true;
        }
        return false;
    }

    private static boolean finiteRange(double value, double minimum, double maximum) {
        return Double.isFinite(value) && value >= minimum && value <= maximum;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
