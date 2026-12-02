package dev.anya.themenuworks.drippyprobe;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Exact-archive, headless bootstrap transaction checks; no game, GL or provider initialization. */
public final class UserEarlyAssetProbe {
    private static final String HASH = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840";

    public static void main(String[] args) throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")) && args.length == 4, "Hosted helper only");
        require(Runtime.version().feature() == 21, "Java 21 required");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        Path product = Path.of(args[0]).toRealPath(), gson = Path.of(args[1]).toRealPath();
        Path cases = Path.of(args[2]).toRealPath(), output = Path.of(args[3]).toAbsolutePath().normalize();
        require(product.startsWith(workspace.resolve("build")) && cases.startsWith(workspace.resolve("build"))
                && output.startsWith(workspace.resolve("build")), "Headless paths escaped hosted build fixtures");
        require(gson.startsWith(workspace.resolve("run-drippy/installation/libraries"))
                && gson.getFileName().toString().equals("gson-2.10.1.jar"), "Unexpected existing launcher dependency");
        require(Files.size(product) == 210635 && hash(Files.readAllBytes(product)).equals(HASH), "Exact beta.4 product differs");
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("scope", "Headless exact-JAR bootstrap transactions for one local fixture and missing/corrupt references; no GL, native window or screenshot");
        report.put("runId", System.getenv("GITHUB_RUN_ID")); report.put("harnessCommit", System.getenv("GITHUB_SHA"));
        report.put("productSha256", HASH); report.put("gsonSha256", hash(Files.readAllBytes(gson)));
        List<Map<String, Object>> rows = new ArrayList<>();
        report.put("checks", rows); report.put("status", "FAIL"); report.put("screenshot", null);
        try (URLClassLoader loader = new URLClassLoader(new URL[]{product.toUri().toURL(), gson.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            Class<?> type = Class.forName("dev.anya.themenuworks.bootstrap.BootstrapResources", true, loader);
            require(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath().equals(product), "Headless code came from rebuilt classes");
            for (String scenario : List.of("valid", "missing", "corrupt")) check(type, cases.resolve(scenario), scenario, rows);
            report.put("status", "PASS");
        } finally {
            DrippyProbe.atomicJson(output, report);
        }
        System.out.println("[UserEarlyAssetProbe] PASS exact beta.4 local image and bounded failure transactions");
    }

    private static void check(Class<?> type, Path directory, String scenario, List<Map<String, Object>> rows) throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(8), task -> { Thread thread = new Thread(task, "Local fixture layout IO"); thread.setDaemon(true); return thread; });
        Object resources = null;
        Map<String, Object> row = new LinkedHashMap<>(); row.put("scenario", scenario); rows.add(row);
        long start = System.nanoTime();
        try {
            var constructor = type.getDeclaredConstructor(Path.class, Executor.class); constructor.setAccessible(true);
            resources = constructor.newInstance(directory, executor);
            Field readyField = type.getDeclaredField("ready"); readyField.setAccessible(true);
            CompletableFuture<?> ready = (CompletableFuture<?>) readyField.get(resources);
            if (scenario.equals("valid")) {
                ready.get(4, TimeUnit.SECONDS);
                Map<?, ?> assets = (Map<?, ?>) invoke(resources, "assets");
                require(assets.size() == 1 && assets.containsKey("ci/user-early.gif"), "Bootstrap did not load the exact local asset");
                row.put("decoded", describe(assets.get("ci/user-early.gif")));
            } else {
                try { ready.get(4, TimeUnit.SECONDS); throw new IllegalStateException("Invalid custom asset unexpectedly succeeded"); }
                catch (ExecutionException failed) {
                    Throwable cause = failed.getCause();
                    while (cause.getCause() != null) cause = cause.getCause();
                    row.put("failureType", cause.getClass().getSimpleName());
                }
                Field closed = type.getDeclaredField("closed"); closed.setAccessible(true);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
                boolean released;
                do {
                    synchronized (resources) { released = closed.getBoolean(resources); }
                    if (!released) Thread.sleep(1);
                } while (!released && System.nanoTime() < deadline);
                require(released, "Failed bootstrap transaction did not close itself");
                row.put("closedAutomatically", true);
                require(((Number) invoke(resources, "retainedBytes")).longValue() == 0, "Failed transaction retained pixels");
                try { invoke(resources, "assets"); throw new IllegalStateException("Failed transaction exposed assets to rendering"); }
                catch (InvocationTargetException expected) { require(expected.getCause() instanceof IllegalStateException, "Unexpected asset failure boundary"); }
            }
            Map<?, ?> diagnostics = (Map<?, ?>) invoke(resources, "diagnostics");
            Map<?, ?> asset = (Map<?, ?>) diagnostics.get("asset");
            require("imageio".equals(asset.get("decoder")) && ((Number) asset.get("deadlineMillis")).longValue() == 1500
                    && Boolean.TRUE.equals(asset.get("deadlineIncludesQueue")), "Local file bypassed normal decoder or request bound");
            require(invoke(resources, "failureReference").equals("ci/" + (scenario.equals("valid") ? "user-early" : scenario) + ".gif"),
                    "Failure/active reference did not identify the local file");
            row.put("resourceLoad", diagnostics); row.put("elapsedNanos", System.nanoTime() - start); row.put("status", "PASS");
        } catch (Exception failure) {
            row.put("status", "FAIL"); row.put("failure", failure.toString()); row.put("elapsedNanos", System.nanoTime() - start);
            if (resources != null) row.put("resourceLoad", invoke(resources, "diagnostics"));
            throw failure;
        } finally {
            if (resources != null) ((AutoCloseable) resources).close();
            executor.shutdownNow();
            require(executor.awaitTermination(1, TimeUnit.SECONDS), "Headless fixture executor did not stop");
        }
    }

    static Map<String, Object> describe(Object asset) throws Exception {
        int width = number(asset, "width"), height = number(asset, "height"), count = number(asset, "frameCount");
        require(width == 32 && height == 32 && count == 4, "Local fixture dimensions or frame count differ");
        List<Integer> delays = new ArrayList<>(); List<String> hashes = new ArrayList<>();
        Method frame = asset.getClass().getMethod("frame", int.class);
        for (int index = 0; index < count; index++) {
            Object value = frame.invoke(asset, index);
            int delay = number(value, "delayMillis"); require(delay == 200, "Local fixture delay differs"); delays.add(delay);
            int[] pixels = (int[]) value.getClass().getMethod("pixels").invoke(value);
            require(pixels.length == 1024, "Local fixture frame is oversized");
            ByteBuffer bytes = ByteBuffer.allocate(4096); for (int pixel : pixels) bytes.putInt(pixel);
            hashes.add(hash(bytes.array()));
        }
        require(number(asset, "totalPasses") == 0, "Local fixture loop count differs");
        return Map.of("width", width, "height", height, "frameCount", count, "delaysMillis", delays,
                "totalPasses", 0, "framePixelSha256", hashes, "decodedBytes", 16384);
    }

    private static int number(Object target, String name) throws Exception { return ((Number) target.getClass().getMethod(name).invoke(target)).intValue(); }
    private static Object invoke(Object target, String name) throws Exception { Method method = target.getClass().getDeclaredMethod(name); method.setAccessible(true); return method.invoke(target); }
    private static String hash(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
