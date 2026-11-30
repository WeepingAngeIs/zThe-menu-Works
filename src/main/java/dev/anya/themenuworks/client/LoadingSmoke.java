package dev.anya.themenuworks.client;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Hosted-CI frame observer, excluded with LoadingSmoke*.class from the delivered JAR.
 * Called after the real overlay render/flush, including cold-start frames before client ticks.
 * It never changes an overlay, a reload future, progress, or the scene being observed.
 */
public final class LoadingSmoke {
    private static final int MAX_SESSIONS = 16;
    private static final int MAX_FRAME_SAMPLES = 24_000;
    private static final long STARTED_NANOS = System.nanoTime();
    private static final String STARTED_UTC = Instant.now().toString();
    private static final Map<Long, Session> SESSIONS = new LinkedHashMap<>();
    private static final List<Map<String, Object>> FRAMES = new ArrayList<>();
    private static String observationFailure;
    private static boolean clientTickObserved;
    private static long frameCount, droppedFrameSamples, peakRetainedBytes, peakLoadingNativePixelBytes;

    private LoadingSmoke() { }

    public static void observe(LoadingScenes service, Object overlay, float actualProgress,
                               boolean custom, boolean done) {
        if (!Boolean.getBoolean("themenuworks.ci")) return;
        try {
            Map<String, ?> diagnostics = service.diagnostics();
            long id = number(diagnostics, "sessionId");
            Session session = SESSIONS.get(id);
            if (session == null) {
                require(SESSIONS.size() < MAX_SESSIONS, "Too many real overlay sessions for bounded CI evidence");
                session = new Session(id, SESSIONS.size());
                SESSIONS.put(id, session);
            }
            session.lastDiagnostics = new LinkedHashMap<>(diagnostics);
            session.overlayClass = overlay == null ? "null" : overlay.getClass().getName();
            session.frames++;
            if (!clientTickObserved) session.framesBeforeClientTicks++;
            frameCount++;
            if (custom) session.customFrames++;
            else session.nativeFallbackFrames++;
            if (done) session.doneFrames++;
            peakRetainedBytes = Math.max(peakRetainedBytes, number(diagnostics, "retainedBytes"));
            if (diagnostics.get("loadingTextureBytes") instanceof Number bytes) {
                peakLoadingNativePixelBytes = Math.max(peakLoadingNativePixelBytes, bytes.longValue());
            }
            if (diagnostics.get("animationFrame") instanceof Number animation && animation.intValue() >= 0) {
                session.uploadedAnimationFrames.add(animation.intValue());
            }
            if (Float.isFinite(actualProgress)) {
                session.minProgress = Math.min(session.minProgress, actualProgress);
                session.maxProgress = Math.max(session.maxProgress, actualProgress);
                session.distinctProgress.add(Float.floatToIntBits(actualProgress));
            }
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> frame = new LinkedHashMap<>();
            frame.put("frame", frameCount);
            frame.put("sessionId", id);
            frame.put("sessionFrame", session.frames);
            frame.put("phase", session.label);
            frame.put("elapsedMillisFromFirstObservation", elapsedMillis());
            frame.put("beforeFirstClientTick", !clientTickObserved);
            frame.put("actualProgress", Float.isFinite(actualProgress) ? actualProgress : Float.toString(actualProgress));
            frame.put("customRendered", custom);
            frame.put("reloadIsDone", done);
            frame.put("overlayClass", session.overlayClass);
            frame.put("status", diagnostics.get("status"));
            frame.put("renderedStatus", diagnostics.get("renderedStatus"));
            frame.put("failed", diagnostics.get("failed"));
            frame.put("retainedBytes", diagnostics.get("retainedBytes"));
            frame.put("loadingTextureBytes", diagnostics.get("loadingTextureBytes"));
            frame.put("animationFrame", diagnostics.get("animationFrame"));
            frame.put("serviceNativeFrames", diagnostics.get("nativeFrames"));
            frame.put("serviceCustomFrames", diagnostics.get("customFrames"));
            frame.put("framebufferWidth", mc.getWindow().getWidth());
            frame.put("framebufferHeight", mc.getWindow().getHeight());
            frame.put("guiWidth", mc.getWindow().getGuiScaledWidth());
            frame.put("guiHeight", mc.getWindow().getGuiScaledHeight());
            if (FRAMES.size() < MAX_FRAME_SAMPLES) FRAMES.add(frame);
            else droppedFrameSamples++;
            require(Float.isFinite(actualProgress) && actualProgress >= 0 && actualProgress <= 1,
                    "Overlay hook supplied invalid actual progress: " + actualProgress);

            // The earliest native frame is valuable evidence even if async preparation finishes
            // before a second native frame. A later custom frame is captured as well when present.
            if (!custom && session.nativeFallbackFrames == 1) capture(session, "native-first", frame);
            if (!custom && session.nativeFallbackFrames == 3) capture(session, "native-settled", frame);
            if (custom && session.customFrames == 1) capture(session, "custom-first", frame);
            if (custom && session.customFrames == 3) capture(session, "custom-settled", frame);
            if (done && session.doneFrames == 1) capture(session, "reload-done", frame);
        } catch (Throwable failure) {
            if (observationFailure == null) {
                observationFailure = failure.toString();
                ClientRuntime.LOG.error("Loading smoke frame evidence failed", failure);
                try { writeEvidence(); }
                catch (IOException writeFailure) { ClientRuntime.LOG.error("Could not persist loading smoke failure", writeFailure); }
            }
        }
    }

    static void assertCold(boolean expectedFailure) {
        assertObserverHealthy();
        require(!SESSIONS.isEmpty(), "No real cold resource-overlay frame was observed");
        Session cold = SESSIONS.values().iterator().next();
        require(cold.frames >= 2, "Cold resource overlay had fewer than two actual progress samples");
        require(cold.doneFrames > 0, "Cold resource overlay never reported its real ReloadInstance done");
        if (expectedFailure) {
            require(cold.nativeFallbackFrames > 0 && cold.hasCapture("native-first"),
                    "Failed cold resource overlay has no captured native fallback frame");
            require(Boolean.TRUE.equals(cold.lastDiagnostics.get("failed")), "Loading failure fixture was not rejected");
            require(cold.customFrames == 0, "A rejected loading scene briefly replaced the native overlay");
        } else {
            require(!Boolean.TRUE.equals(cold.lastDiagnostics.get("failed")), "Cold loading scene failed: " + cold.lastDiagnostics);
            require(cold.customFrames > 0 && cold.hasCapture("custom-first"),
                    "Cold resource loading never rendered and captured the custom scene");
        }
    }

    static void clientTickStarted() { clientTickObserved = true; }

    static long lastSessionId() {
        long result = -1;
        for (long id : SESSIONS.keySet()) result = id;
        return result;
    }

    static void assertReloadAfter(long previousSessionId) {
        assertObserverHealthy();
        Session latest = null;
        boolean foundPrevious = previousSessionId == -1;
        for (Session session : SESSIONS.values()) {
            if (foundPrevious) latest = session;
            if (session.id == previousSessionId) foundPrevious = true;
        }
        require(latest != null && latest.id != previousSessionId,
                "mc.reloadResourcePacks() produced no newly observed native overlay session");
        require(latest.frames >= 2 && latest.doneFrames > 0,
                "Resource reload lacks real frame samples and a done sample");
        require(latest.customFrames > 0 && latest.hasCapture("custom-first"),
                "Resource reload did not capture an actual custom loading frame");
        require(!Boolean.TRUE.equals(latest.lastDiagnostics.get("failed")),
                "Loading scene failed during resource reload: " + latest.lastDiagnostics);
    }

    static Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("evidenceFile", "loading-evidence.json");
        result.put("observedNativeOverlayFrames", frameCount);
        result.put("storedFrameSamples", FRAMES.size());
        result.put("droppedFrameSamples", droppedFrameSamples);
        result.put("peakObservedLoadingRetainedBytes", peakRetainedBytes);
        result.put("retainedByteMetricScope", "Shared AssetLoader ownership sampled during loading frames; includes other owners and excludes decoder scratch/native/GPU copies");
        result.put("peakObservedLoadingNativeTexturePixelBytes", peakLoadingNativePixelBytes);
        result.put("nativePixelMetricScope", "Loading SceneTextures native pixel allocation sampled in frame hooks; excludes graphics-driver allocations");
        result.put("observationFailure", observationFailure);
        List<Map<String, Object>> sessions = new ArrayList<>();
        for (Session session : SESSIONS.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sessionId", session.id);
            row.put("phase", session.label);
            row.put("overlayClass", session.overlayClass);
            row.put("actualProgressSamples", session.frames);
            row.put("framesBeforeFirstClientTick", session.framesBeforeClientTicks);
            row.put("distinctActualProgressValues", session.distinctProgress.size());
            row.put("minimumActualProgress", session.minProgress);
            row.put("maximumActualProgress", session.maxProgress);
            row.put("nativeFallbackFrames", session.nativeFallbackFrames);
            row.put("customFrames", session.customFrames);
            row.put("actualDoneFrames", session.doneFrames);
            row.put("distinctUploadedAnimationFrames", session.uploadedAnimationFrames);
            row.put("lastDiagnostics", session.lastDiagnostics);
            row.put("captures", List.copyOf(session.captures));
            sessions.add(row);
        }
        result.put("sessions", sessions);
        return result;
    }

    static void writeEvidence() throws IOException {
        if (!Boolean.getBoolean("themenuworks.ci")) return;
        Path output = output();
        Files.createDirectories(output);
        Map<String, Object> report = new LinkedHashMap<>(summary());
        report.put("startedUtc", STARTED_UTC);
        report.put("updatedUtc", Instant.now().toString());
        report.put("processId", ProcessHandle.current().pid());
        report.put("scenario", System.getProperty("themenuworks.ci.scenario", "normal"));
        report.put("capturePoint", "After actual native overlay rendering and scene flush; no synthetic progress or reload completion");
        report.put("phaseScope", "Minecraft resource overlays only; NeoForge bootstrap is separate external capture");
        report.put("frameSamples", FRAMES);
        Files.writeString(output.resolve("loading-evidence.json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n", StandardCharsets.UTF_8);
    }

    private static void capture(Session session, String label, Map<String, Object> frame) throws IOException {
        Path output = output();
        Files.createDirectories(output);
        String name = "loading-" + session.label + "-" + label + ".png";
        try (NativeImage pixels = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            pixels.writeToFile(output.resolve(name));
        }
        Map<String, Object> evidence = new LinkedHashMap<>(frame);
        evidence.put("file", name);
        evidence.put("capture", label);
        session.captures.add(evidence);
        writeEvidence();
    }

    private static Path output() {
        String scenario = System.getProperty("themenuworks.ci.scenario", "normal").replaceAll("[^a-zA-Z0-9_-]", "_");
        return Minecraft.getInstance().gameDirectory.toPath().resolve("menuworks-smoke").resolve(scenario);
    }

    private static long elapsedMillis() { return (System.nanoTime() - STARTED_NANOS) / 1_000_000; }
    private static long number(Map<String, ?> values, String key) {
        Object value = values.get(key);
        require(value instanceof Number, "Loading diagnostics did not include numeric " + key);
        return ((Number) value).longValue();
    }
    private static void assertObserverHealthy() {
        require(observationFailure == null, "Loading frame observation failed: " + observationFailure);
        require(droppedFrameSamples == 0, "Loading evidence frame-sample bound was exceeded");
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static final class Session {
        final long id;
        final String label;
        final TreeSet<Integer> distinctProgress = new TreeSet<>();
        final TreeSet<Integer> uploadedAnimationFrames = new TreeSet<>();
        final List<Map<String, Object>> captures = new ArrayList<>();
        Map<String, Object> lastDiagnostics = Map.of();
        String overlayClass;
        long frames, framesBeforeClientTicks, nativeFallbackFrames, customFrames, doneFrames;
        float minProgress = 1, maxProgress;

        Session(long id, int ordinal) {
            this.id = id;
            this.label = ordinal == 0 ? "cold" : "reload-" + ordinal;
        }
        boolean hasCapture(String label) {
            return captures.stream().anyMatch(capture -> label.equals(capture.get("capture")));
        }
    }
}
