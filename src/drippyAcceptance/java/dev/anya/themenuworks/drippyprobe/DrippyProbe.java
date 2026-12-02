package dev.anya.themenuworks.drippyprobe;

import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Hosted-only, read-only premain observer. It neither transforms classes nor
 * supplies a provider, calls GL, changes loader state, or delays the game.
 * All imports are JDK classes so the agent cannot force Minecraft/FML loading.
 */
public final class DrippyProbe {
    private static final String HANDLER = "net.neoforged.fml.loading.ImmediateWindowHandler";
    private static final String DRIPPY = "de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider";
    private static final String MENUWORKS = "dev.anya.themenuworks.bootstrap.BootstrapWindow";

    private DrippyProbe() { }

    public static void premain(String arguments, Instrumentation instrumentation) {
        if (!"true".equals(System.getenv("GITHUB_ACTIONS"))) {
            throw new IllegalStateException("The Drippy observation agent is hosted-only");
        }
        Thread thread = new Thread(() -> sample(instrumentation), "Menu Works read-only early-provider observation");
        thread.setDaemon(true);
        thread.start();
    }

    private static void sample(Instrumentation instrumentation) {
        Path output = null;
        Map<String, Object> last = new LinkedHashMap<>();
        long sequence = 0;
        boolean earlySeen = false;
        try {
            Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
            output = Path.of(required("themenuworks.evidence.dir")).toAbsolutePath().normalize().resolve("provider-live.json");
            require(output.startsWith(workspace.resolve("run-drippy")), "Probe output is outside hosted fixtures");
            Files.createDirectories(output.getParent());
            String wanted = required("themenuworks.drippy.expectedProvider");
            require(wanted.equals("drippy_early_window") || wanted.equals("menuworks_early"), "Unexpected provider expectation");
            String expectedClass = wanted.equals("drippy_early_window") ? DRIPPY : MENUWORKS;
            String userReference = System.getProperty("themenuworks.drippy.userEarlyAsset", "");
            require(userReference.isEmpty() || userReference.equals("ci/user-early.gif") && wanted.equals("menuworks_early"),
                    "Unexpected user-animation fixture reference");
            UserAnimation userAnimation = userReference.isEmpty() ? null : new UserAnimation(userReference);
            String prefix = wanted.equals("drippy_early_window") ? "themenuworks.drippy." : "themenuworks.";
            Path expected = Path.of(required(prefix + "expectedJar")).toRealPath();
            String expectedHash = required(prefix + "expectedSha256");
            require(expectedHash.equals(hash(expected)), "Expected provider artifact does not match its pinned SHA-256");
            // A Class returned by Instrumentation may only be loaded. The pinned
            // JDK21 predicate lets us avoid initializing FML through Field.get.
            Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
            Field unsafeField = unsafeType.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            Object unsafe = unsafeField.get(null);
            var shouldBeInitialized = unsafeType.getMethod("shouldBeInitialized", Class.class);
            Field providerField = null;
            Object previousProvider = null;
            Map<String, Object> origin = null;
            long deadline = System.nanoTime() + 60_000_000_000L;
            while (System.nanoTime() < deadline) {
                last = new LinkedHashMap<>();
                last.put("sampledEpochMillis", System.currentTimeMillis());
                last.put("sampleSequence", ++sequence);
                last.put("processId", ProcessHandle.current().pid());
                last.put("expectedProvider", wanted);
                last.put("expectedOriginSha256", expectedHash);
                last.put("probeError", "");
                if (providerField == null) {
                    for (Class<?> loaded : instrumentation.getAllLoadedClasses()) {
                        if (loaded.getName().equals(HANDLER)) {
                            providerField = field(loaded, "provider");
                            break;
                        }
                    }
                }
                boolean handlerInitialized = providerField != null
                        && !Boolean.TRUE.equals(shouldBeInitialized.invoke(unsafe, providerField.getDeclaringClass()));
                Object provider = handlerInitialized ? providerField.get(null) : null;
                if (provider == null || !provider.getClass().getName().equals(expectedClass)) {
                    last.put("status", "WAITING_FOR_SELECTED_PROVIDER");
                    if (provider != null) last.put("providerClass", provider.getClass().getName());
                    atomicJson(output, last);
                    Thread.sleep(40);
                    continue;
                }
                String name = String.valueOf(provider.getClass().getMethod("name").invoke(provider));
                require(name.equals(wanted), "Selected provider name does not match its expected class");
                if (provider != previousProvider) {
                    require(previousProvider == null, "The selected provider instance changed during early observation");
                    Path physical = physicalArchive(provider.getClass());
                    String actualHash = hash(physical);
                    require(actualHash.equals(expectedHash), "Actual selected provider archive differs from the pinned original");
                    origin = new LinkedHashMap<>();
                    origin.put("providerOriginPath", physical.toString());
                    origin.put("providerOriginSha256", actualHash);
                    origin.put("providerOriginBytes", Files.size(physical));
                    origin.put("providerCodeSource", String.valueOf(provider.getClass().getProtectionDomain().getCodeSource().getLocation()));
                    previousProvider = provider;
                }
                last.putAll(origin);
                last.put("providerName", name);
                last.put("providerClass", provider.getClass().getName());
                last.put("providerIdentity", Integer.toHexString(System.identityHashCode(provider)));
                boolean early;
                boolean handedOff;
                if (wanted.equals("drippy_early_window")) {
                    boolean running = field(provider.getClass(), "running").getBoolean(provider);
                    Thread renderThread = (Thread) field(provider.getClass(), "renderThread").get(provider);
                    boolean alive = renderThread != null && renderThread.isAlive();
                    long window = field(provider.getClass(), "window").getLong(provider);
                    long frame = field(provider.getClass(), "currentFrameTimestampNanos").getLong(provider);
                    String title = String.valueOf(field(provider.getClass(), "effectiveWindowTitle").get(provider));
                    last.put("stateSource", "Read-only fields of unchanged DrippyEarlyWindowProvider");
                    last.put("window", window);
                    last.put("running", running);
                    last.put("renderThreadAlive", alive);
                    last.put("renderThreadName", renderThread == null ? "" : renderThread.getName());
                    last.put("currentFrameTimestampNanos", frame);
                    last.put("effectiveWindowTitle", title);
                    early = running && alive && window != 0 && frame > 0;
                    if (early) require(title.equals(required("themenuworks.drippy.expectedTitle")), "Actual Drippy early-window title differs from the fixture");
                    handedOff = earlySeen && !running && !alive;
                } else {
                    Object raw = provider.getClass().getMethod("diagnostics").invoke(provider);
                    require(raw instanceof Map<?, ?>, "Menu Works provider diagnostics are unavailable");
                    Map<?, ?> diagnostics = (Map<?, ?>) raw;
                    last.put("stateSource", "Public diagnostics of the unchanged packaged Menu Works provider");
                    last.put("providerDiagnostics", diagnostics);
                    for (String key : new String[]{"phase", "customEarlyFrames", "nativeEarlyFrames", "handoffStarted", "handedOff", "firstCustomEpochMillis"}) {
                        last.put(key, diagnostics.get(key));
                    }
                    boolean failed = Boolean.TRUE.equals(diagnostics.get("failed"));
                    if (userAnimation == null) require(!failed, "Selected Menu Works early decoration failed");
                    else {
                        last.put("userAnimation", userAnimation.snapshot(provider, diagnostics));
                        last.put("nativeFallbackObserved", failed && ((Number) diagnostics.get("nativeEarlyFrames")).longValue() >= 3);
                    }
                    early = "early".equals(diagnostics.get("phase"))
                            && !Boolean.TRUE.equals(diagnostics.get("handoffStarted"))
                            && ((Number) diagnostics.get(failed && userAnimation != null ? "nativeEarlyFrames" : "customEarlyFrames")).longValue() >= 3;
                    handedOff = earlySeen && Boolean.TRUE.equals(diagnostics.get("handedOff"));
                }
                earlySeen |= early;
                last.put("earlyObserved", earlySeen);
                last.put("handoffObserved", handedOff);
                last.put("status", handedOff ? "HANDED_OFF" : early ? "OBSERVING" : "WAITING_FOR_EARLY_FRAME");
                if (Boolean.TRUE.equals(last.get("nativeFallbackObserved"))) {
                    last.put("status", handedOff ? "NATIVE_FALLBACK_HANDED_OFF" : "OBSERVING_NATIVE_FALLBACK");
                }
                atomicJson(output, last);
                if (handedOff) return;
                Thread.sleep(40);
            }
            throw new IllegalStateException("Provider observation exceeded its 60-second bound before a verified early-to-game handoff");
        } catch (Throwable failure) {
            last.put("sampledEpochMillis", System.currentTimeMillis());
            last.put("sampleSequence", ++sequence);
            last.put("processId", ProcessHandle.current().pid());
            last.put("status", "FAIL");
            last.put("probeError", failure.toString());
            last.put("finishedUtc", Instant.now().toString());
            if (output != null) try { atomicJson(output, last); } catch (Exception ignored) { }
            System.err.println("[MenuWorksDrippyProbe] " + failure);
            // Terminal failure: never overwrite it with a later successful sample.
        }
    }

    /** Read-only texture state, because beta.4's public animation counter only names the built-in orbit. */
    private static final class UserAnimation {
        private final String reference;
        private final BitSet observedFrames = new BitSet(8);
        private Map<String, Object> decoded = Map.of();
        private Object seenAsset;
        UserAnimation(String reference) { this.reference = reference; }

        Map<String, Object> snapshot(Object provider, Map<?, ?> diagnostics) throws Exception {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reference", reference);
            result.put("source", "Read-only packaged renderer texture under its existing frame mutex; no GL calls or state changes");
            Object mutex = field(provider.getClass(), "frameMutex").get(provider);
            synchronized (mutex) {
                Object renderer = field(provider.getClass(), "renderer").get(provider);
                result.put("rendererPresent", renderer != null);
                if (renderer != null) {
                    Map<?, ?> textures = (Map<?, ?>) field(renderer.getClass(), "textures").get(renderer);
                    result.put("textureCount", textures.size());
                    result.put("builtinTexturePresent", textures.containsKey("builtin:orbit.gif"));
                    Object texture = textures.get(reference);
                    require(texture != null && textures.size() == 1, "Renderer did not use the single expected local fixture");
                    int uploaded = field(texture.getClass(), "uploadedFrame").getInt(texture);
                    result.put("uploadedFrame", uploaded);
                    if ("early".equals(diagnostics.get("phase")) && !Boolean.TRUE.equals(diagnostics.get("failed"))
                            && ((Number) diagnostics.get("customEarlyFrames")).longValue() >= 3 && uploaded >= 0) {
                        require(uploaded < 4, "Unexpected fixture animation index");
                        observedFrames.set(uploaded);
                    }
                    Object asset = field(texture.getClass(), "asset").get(texture);
                    if (seenAsset == null) {
                        seenAsset = asset;
                        decoded = UserEarlyAssetProbe.describe(asset);
                    } else require(seenAsset == asset, "Early fixture asset identity changed");
                }
            }
            result.putAll(decoded);
            // Handoff can dispose the renderer between samples; retain only the
            // proven input identity, without inventing a current uploaded frame.
            if (seenAsset != null) result.put("builtinTexturePresent", false);
            result.put("observedEarlyFrameIndices", observedFrames.stream().boxed().toList());
            result.put("distinctObservedEarlyFrames", observedFrames.cardinality());
            return result;
        }
    }

    private static Field field(Class<?> type, String name) throws Exception {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try { Field field = current.getDeclaredField(name); field.setAccessible(true); return field; }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static Path physicalArchive(Class<?> type) throws Exception {
        Module module = type.getModule();
        require(module.isNamed() && module.getLayer() != null, "Provider is not in a resolved production module");
        Path path = Path.of(module.getLayer().configuration().findModule(module.getName()).orElseThrow().reference().location().orElseThrow());
        for (int depth = 0; depth < 8; depth++) {
            if (!path.getFileSystem().getClass().getName().equals("cpw.mods.niofs.union.UnionFileSystem")) {
                path = path.toRealPath();
                require(Files.isRegularFile(path), "Provider came from a directory rather than an archive");
                return path;
            }
            path = (Path) path.getFileSystem().getClass().getMethod("getPrimaryPath").invoke(path.getFileSystem());
        }
        throw new IllegalStateException("Provider archive nesting exceeds the inspection bound");
    }

    private static String hash(Path path) throws Exception {
        require(Files.size(path) <= 256L * 1024 * 1024, "Provider archive exceeds the observation bound");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[65536];
            for (int count; (count = input.read(buffer)) != -1;) digest.update(buffer, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static void atomicJson(Path output, Map<String, Object> value) throws Exception {
        String text = json(value) + "\n";
        require(text.length() <= 65536, "Provider snapshot exceeds its bound");
        Path temporary = output.resolveSibling(output.getFileName() + ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        try { Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING); }
    }

    private static String json(Object value) {
        if (value == null) return "null";
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Map<?, ?> map) {
            StringBuilder text = new StringBuilder("{");
            for (var entry : map.entrySet()) {
                if (text.length() > 1) text.append(',');
                text.append(json(String.valueOf(entry.getKey()))).append(':').append(json(entry.getValue()));
            }
            return text.append('}').toString();
        }
        if (value instanceof Iterable<?> values) {
            StringBuilder text = new StringBuilder("[");
            for (Object item : values) { if (text.length() > 1) text.append(','); text.append(json(item)); }
            return text.append(']').toString();
        }
        StringBuilder text = new StringBuilder("\"");
        for (char c : value.toString().toCharArray()) {
            if (c == '"' || c == '\\') text.append('\\').append(c);
            else if (c < 32) text.append(String.format("\\u%04x", (int) c));
            else text.append(c);
        }
        return text.append('"').toString();
    }

    private static String required(String name) {
        String value = System.getProperty(name);
        require(value != null && !value.isBlank(), "Missing property " + name);
        return value;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
