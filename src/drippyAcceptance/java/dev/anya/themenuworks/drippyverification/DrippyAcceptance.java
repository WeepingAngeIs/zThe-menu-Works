package dev.anya.themenuworks.drippyverification;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import cpw.mods.niofs.union.UnionFileSystem;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.ImmediateWindowHandler;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Hosted-only observer. Deliberately has no imports from the Menu Works product. */
@Mod(value = "themenuworks_acceptance", dist = Dist.CLIENT)
public final class DrippyAcceptance {
    private static final String DRIPPY_PROVIDER = "de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider";
    private static final String WORKS_PROVIDER = "dev.anya.themenuworks.bootstrap.BootstrapWindow";
    private static final String WORKS_TITLE = "dev.anya.themenuworks.client.WorksTitleScreen";
    private static final String EDITOR = "dev.anya.themenuworks.client.EditorScreen";
    private static final String CAPTURE_BOUNDARY = "Minecraft outer GameRenderer.render returned; GuiGraphics.flush before main render-target read";
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static final List<Map<String, Object>> CHECKS = new ArrayList<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>();
    private static final List<Session> SESSIONS = new ArrayList<>();
    private static final IdentityHashMap<Object, Session> SESSION_BY_OVERLAY = new IdentityHashMap<>();
    private static volatile Throwable observerFailure;
    private static volatile boolean hookInstalled;
    private static volatile Object runtime, loadingService;
    private static Path output, config;
    private static String scenario, expectedProvider;
    private static boolean productPresent, earlyMenuWorks, initialized, finished, coldOnly, drippyColdOnly, expectUserEarlyFailure, expectUserEarlyMissing;
    private static int stage;
    private static long ticks, stageTick, firstTickNanos;
    private static Screen renderedScreen;
    private static long screenFirstTick;
    private static int screenFrames;
    private static int sessionBeforeReload;
    private static CompletableFuture<Void> reload;
    private static Object initialProvider;
    private static Map<String, String> protectedFiles;
    private static String titleLayoutBefore, bootstrapLayoutBefore;
    private static String loadingLayoutBefore;
    private static boolean saveConfirmed;
    private static long renderFrameSequence, pendingFrameSequence;
    private static boolean renderFrameOpen;
    private static LoadingOverlay pendingOverlay;
    private static GuiGraphics pendingGraphics;

    private static final class Session {
        final int id;
        final String overlayClass;
        int frames, preTickFrames, doneFrames, beforeDoneFrames;
        int productSamples, productCustomFrames, productCustomBeforeDone;
        int productSamplesBeforeFrame, productCallbacksThisFrame, framesWithFreshProductCallback;
        int finiteRawProgressFrames, outOfRangeRawProgressFrames, nonFiniteRawProgressFrames, droppedRawProgressSamples;
        boolean renderInProgress, productCallbackFresh, productCustomThisFrame, productPixelProof;
        long renderFrameSequence;
        ReloadInstance actualReload;
        float minProgress = 1, maxProgress;
        Float minRawProgress, maxRawProgress;
        Object lastRawProgress;
        final List<Map<String, Object>> unusualRawProgress = new ArrayList<>();
        Map<String, Object> productDiagnostics = Map.of();

        Session(int id, Object overlay) { this.id = id; overlayClass = overlay.getClass().getName(); }
        Map<String, Object> report() {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sessionId", id); row.put("overlayClass", overlayClass);
            row.put("captureBoundary", CAPTURE_BOUNDARY);
            row.put("renderFrameSequence", renderFrameSequence);
            row.put("frames", frames); row.put("preTickFrames", preTickFrames);
            row.put("doneFrames", doneFrames); row.put("beforeDoneFrames", beforeDoneFrames);
            row.put("minRawActualProgress", minRawProgress); row.put("maxRawActualProgress", maxRawProgress);
            row.put("lastRawActualProgress", lastRawProgress);
            row.put("finiteRawProgressFrames", finiteRawProgressFrames);
            row.put("outOfRangeRawProgressFrames", outOfRangeRawProgressFrames);
            row.put("nonFiniteRawProgressFrames", nonFiniteRawProgressFrames);
            row.put("unusualRawProgressSamples", unusualRawProgress);
            row.put("droppedRawProgressSamples", droppedRawProgressSamples);
            row.put("minClampedDisplayProgress", minProgress); row.put("maxClampedDisplayProgress", maxProgress);
            row.put("progressSource", "ReloadInstance.getActualProgress()");
            row.put("displayNormalization", "Observation only: clamp finite raw progress to [0,1]; not the native renderer's separately smoothed value");
            row.put("menuWorksObserverSamples", productSamples);
            row.put("framesWithFreshProductCallback", framesWithFreshProductCallback);
            row.put("productCallbackFresh", productCallbackFresh);
            row.put("productCallbacksThisFrame", productCallbacksThisFrame);
            row.put("productSamplesBeforeFrame", productSamplesBeforeFrame);
            row.put("productSamplesAfterFrame", productSamples);
            row.put("menuWorksCustomFrames", productCustomFrames);
            row.put("menuWorksCustomFramesBeforeDone", productCustomBeforeDone);
            row.put("menuWorksVisiblePixelProof", productPixelProof);
            row.put("menuWorksDiagnostics", productDiagnostics);
            return row;
        }
    }

    public DrippyAcceptance() throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")), "Drippy acceptance is hosted-only");
        scenario = required("themenuworks.drippy.scenario");
        require(Set.of("drippy-baseline", "drippy-menuworks", "menuworks-with-drippy").contains(scenario), "Unknown Drippy scenario");
        productPresent = !scenario.equals("drippy-baseline");
        earlyMenuWorks = scenario.equals("menuworks-with-drippy");
        coldOnly = Boolean.getBoolean("themenuworks.drippy.coldOnly");
        require(!coldOnly || earlyMenuWorks, "Cold-only observation requires the existing provider-competition fixture");
        drippyColdOnly = Boolean.getBoolean("themenuworks.drippy.drippyColdOnly");
        require(!drippyColdOnly || !coldOnly && scenario.equals("drippy-menuworks")
                && "0.3.0-beta.4".equals(required("themenuworks.expectedVersion"))
                && "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840".equals(required("themenuworks.expectedSha256")),
                "Original-provider cold observation requires the exact approved beta.4 alongside fixture");
        expectUserEarlyFailure = Boolean.getBoolean("themenuworks.drippy.expectUserEarlyFailure");
        require(!expectUserEarlyFailure || coldOnly && earlyMenuWorks
                && "ci/user-early.gif".equals(System.getProperty("themenuworks.drippy.userEarlyAsset")),
                "Expected early rejection requires the explicit local-file cold fixture");
        expectUserEarlyMissing = Boolean.getBoolean("themenuworks.drippy.expectUserEarlyMissing");
        require(!expectUserEarlyMissing || expectUserEarlyFailure,
                "Missing early file requires the explicit expected-failure fixture");
        expectedProvider = required("themenuworks.drippy.expectedProvider");
        require(expectedProvider.equals(earlyMenuWorks ? "menuworks_early" : "drippy_early_window"), "Scenario/provider expectation mismatch");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        output = Path.of(required("themenuworks.evidence.dir")).toAbsolutePath().normalize();
        require(output.startsWith(workspace.resolve("run-drippy")), "Evidence path outside hosted fixtures");
        Files.createDirectories(output);
        config = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
        REPORT.put("scenario", scenario); REPORT.put("startedUtc", Instant.now().toString());
        REPORT.put("execution", "Hosted production forgeclient; unchanged original dependency JARs; optional exact SHA-pinned Menu Works JAR; separate CI observer only");
        REPORT.put("captureBoundary", CAPTURE_BOUNDARY);
        REPORT.put("coldOnly", coldOnly);
        REPORT.put("drippyColdOnly", drippyColdOnly);
        REPORT.put("expectedUserEarlyFailure", expectUserEarlyFailure);
        REPORT.put("expectedUserEarlyMissing", expectUserEarlyMissing);
        REPORT.put("runId", System.getenv("GITHUB_RUN_ID"));
        REPORT.put("harnessCommit", System.getenv("GITHUB_SHA"));
        REPORT.put("checks", CHECKS); REPORT.put("captures", CAPTURES);
        REPORT.put("expectedProvider", expectedProvider); REPORT.put("processId", ProcessHandle.current().pid());
        verifyIdentity();
        Map<String, Object> selected = providerSnapshot();
        atomicJson(output.resolve("provider-selection.json"), selected);
        REPORT.put("providerAtGameConstruction", selected);
        protectedFiles = protectedFiles();
        loadingLayoutBefore = fileFingerprint(config.resolve("themenuworks/loading-layout.json"));
        require(earlyMenuWorks != loadingLayoutBefore.equals("missing"), "Only the provider-competition fixture may begin with the prior opted-in loading layout");
        if (productPresent) attachProductObserver();
        initialized = true;
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::screenRendered);
    }

    private static void attachProductObserver() {
        Thread installer = new Thread(() -> {
            long deadline = System.nanoTime() + 10_000_000_000L;
            while (!hookInstalled && System.nanoTime() < deadline) {
                try {
                    Class<?> type = Class.forName("dev.anya.themenuworks.client.ClientRuntime");
                    Object current = field(type, "INSTANCE").get(null);
                    if (current != null) {
                        Object service = field(type, "loadingScenes").get(current);
                        Method callback = DrippyAcceptance.class.getMethod("observeProduct", Object.class, Object.class, float.class, boolean.class, boolean.class);
                        field(service.getClass(), "observer").set(service, callback);
                        field(service.getClass(), "observerChecked").setBoolean(service, true);
                        runtime = current; loadingService = service; hookInstalled = true; return;
                    }
                    Thread.sleep(5);
                } catch (Throwable error) { observerFailure = error; return; }
            }
            observerFailure = new IllegalStateException("Menu Works loading observation attachment timed out");
        }, "Menu Works Drippy hosted observation attachment");
        installer.setDaemon(true); installer.start();
    }

    /** Invoked only by the unchanged product's existing hosted-observation callback. */
    public static void observeProduct(Object service, Object overlay, float progress, boolean custom, boolean done) {
        if (!initialized || !hookInstalled || finished) return;
        try {
            Session session = session(overlay);
            session.productSamples++;
            if (session.renderInProgress) {
                session.productCallbacksThisFrame++;
                session.productCustomThisFrame = custom;
            }
            session.productDiagnostics = diagnostics(service);
            require(Float.isFinite(progress) && progress >= 0 && progress <= 1, "Product callback reported invalid actual progress");
        } catch (Throwable error) { observerFailure = error; }
    }

    /** Opens a passive observation bracket around the actual outer overlay call. */
    public static boolean beforeOverlayRender(LoadingOverlay overlay) {
        if (!initialized || finished || observerFailure != null) return false;
        try {
            if (Minecraft.getInstance().getOverlay() != overlay) return false;
            require(renderFrameOpen && pendingOverlay == null, "Missing or overlapping render-frame observation bracket");
            Session session = session(overlay);
            require(!session.renderInProgress, "Overlapping outer overlay observations");
            if (session.actualReload == null) session.actualReload = (ReloadInstance) field(LoadingOverlay.class, "reload").get(overlay);
            session.productSamplesBeforeFrame = session.productSamples;
            session.productCallbacksThisFrame = 0;
            session.productCallbackFresh = false;
            session.productCustomThisFrame = false;
            session.renderFrameSequence = renderFrameSequence;
            session.renderInProgress = true;
            return true;
        } catch (Throwable error) { observerFailure = error; return false; }
    }

    /** Latches arguments only; another outer wrapper may still decorate after this returns. */
    public static void deferNativeObservation(LoadingOverlay overlay, GuiGraphics graphics) {
        if (!initialized || finished) return;
        try {
            Session session = SESSION_BY_OVERLAY.get(overlay);
            require(renderFrameOpen && pendingOverlay == null && session != null && session.renderInProgress,
                    "Invalid pending final-frame observation");
            pendingOverlay = overlay;
            pendingGraphics = graphics;
            pendingFrameSequence = renderFrameSequence;
        } catch (Throwable error) { observerFailure = error; }
    }

    /** Called outside GameRenderer, including cold frames while the game event bus is stopped. */
    public static boolean beforeGameFrame() {
        if (!initialized || finished) return false;
        try {
            require(!renderFrameOpen && pendingOverlay == null, "Previous render-frame observation did not close");
            renderFrameSequence++;
            renderFrameOpen = true;
            return true;
        } catch (Throwable error) { observerFailure = error; return false; }
    }

    /** Called only after Minecraft's complete GameRenderer.render operation returned. */
    public static void afterGameFrame() {
        if (!initialized || finished) return;
        try {
            require(renderFrameOpen, "Completed GameRenderer call had no matching frame bracket");
            if (pendingOverlay != null) {
                require(pendingFrameSequence == renderFrameSequence, "Pending loading capture came from an earlier frame");
                observeNative(pendingOverlay, pendingGraphics);
            }
        } catch (Throwable error) { observerFailure = error; }
        finally {
            pendingOverlay = null;
            pendingGraphics = null;
            renderFrameOpen = false;
        }
    }

    /** Runs outside GameRenderer, after all its operation and method wrappers returned. */
    public static void observeNative(LoadingOverlay overlay, GuiGraphics graphics) {
        Session session = SESSION_BY_OVERLAY.get(overlay);
        try {
            if (!initialized || finished) return;
            require(session != null && session.renderInProgress, "Missing outer overlay observation bracket");
            require(session.renderFrameSequence == renderFrameSequence, "Loading callback bracket belongs to an earlier frame");
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != overlay) return;
            require(++session.frames <= 24000, "Loading frame observation bound exceeded");
            if (ticks == 0) session.preTickFrames++;
            session.productCallbackFresh = session.productCallbacksThisFrame > 0
                    && session.productSamples - session.productSamplesBeforeFrame == session.productCallbacksThisFrame;
            if (productPresent) {
                require(session.productCallbackFresh, "No fresh unchanged-product callback occurred within the current outer overlay render");
                session.framesWithFreshProductCallback++;
            }
            ReloadInstance actualReload = session.actualReload;
            float rawProgress = actualReload.getActualProgress();
            boolean done = actualReload.isDone();
            recordRawProgress(session, rawProgress, done);
            require(Float.isFinite(rawProgress), "Native reload reported non-finite raw progress: " + Float.toString(rawProgress));
            // This is a progress estimate, not a pre-normalized renderer value.
            // NeoForge's overlay also clamps its progress; the unchanged product
            // separately guarantees a finite [0,1] value in its callback above.
            // Preserve the raw sample before applying any observation-only clamp.
            float progress = Math.max(0, Math.min(1, rawProgress));
            session.minProgress = Math.min(session.minProgress, progress);
            session.maxProgress = Math.max(session.maxProgress, progress);
            if (done) session.doneFrames++; else session.beforeDoneFrames++;
            // Count rendered frames, not nested native callbacks: a NeoForge
            // wrapper may reach the product more than once in one outer call.
            if (session.productCallbackFresh && session.productCustomThisFrame) {
                session.productCustomFrames++;
                if (!done) session.productCustomBeforeDone++;
            }
            require(!actualReload.done().isCompletedExceptionally() && !actualReload.done().isCancelled(), "Native resource reload failed or was cancelled");
            String prefix = session.id == 1 ? "cold-resource" : "reload-resource-" + session.id;
            String suffix = session.frames == 1 ? "first" : session.frames == 3 ? "settled" : null;
            if (suffix != null) captureLoading(graphics, session, prefix + "-" + suffix + ".png", progress, done, false);
            if (done && session.doneFrames == 1) captureLoading(graphics, session, prefix + "-done.png", progress, true, false);
            // A rejected early asset must not delay a successful native reload while
            // later decoration prepares. Only this recovery observer may establish
            // its custom pixel proof during the real completion/fade interval.
            // Positive rendering/timing cases retain their before-completion gate.
            boolean recoveryCompletion = expectUserEarlyFailure && coldOnly && session.id == 1;
            boolean customEstablished = recoveryCompletion ? session.productCustomFrames >= 3
                    : !done && session.productCustomBeforeDone >= 3;
            if (productPresent && session.productCustomThisFrame && !session.productPixelProof && customEstablished) {
                captureLoading(graphics, session, prefix + "-menuworks-settled.png", progress, done, true);
                session.productPixelProof = true;
            }
        } catch (Throwable error) { observerFailure = error; }
        finally { if (session != null) session.renderInProgress = false; }
    }

    private static void recordRawProgress(Session session, float raw, boolean done) {
        boolean finite = Float.isFinite(raw);
        session.lastRawProgress = finite ? (Object) raw : Float.toString(raw);
        if (finite) {
            session.finiteRawProgressFrames++;
            session.minRawProgress = session.minRawProgress == null ? raw : Math.min(session.minRawProgress, raw);
            session.maxRawProgress = session.maxRawProgress == null ? raw : Math.max(session.maxRawProgress, raw);
        } else session.nonFiniteRawProgressFrames++;
        boolean outside = finite && (raw < 0 || raw > 1);
        if (outside) session.outOfRangeRawProgressFrames++;
        if (!finite || outside) {
            if (session.unusualRawProgress.size() < 32) {
                Map<String, Object> sample = new LinkedHashMap<>();
                sample.put("nativeFrame", session.frames); sample.put("clientTick", ticks);
                sample.put("rawActualProgress", session.lastRawProgress);
                sample.put("rawFloatBits", Integer.toHexString(Float.floatToRawIntBits(raw)));
                sample.put("classification", !finite ? "NON_FINITE" : raw < 0 ? "BELOW_ZERO" : "ABOVE_ONE");
                sample.put("reloadDone", done);
                if (finite) sample.put("clampedDisplayProgress", Math.max(0, Math.min(1, raw)));
                session.unusualRawProgress.add(sample);
            } else session.droppedRawProgressSamples++;
        }
    }

    private static Session session(Object overlay) {
        Session session = SESSION_BY_OVERLAY.get(overlay);
        if (session == null) {
            require(SESSIONS.size() < 8, "Too many observed loading overlays");
            session = new Session(SESSIONS.size() + 1, overlay);
            SESSIONS.add(session); SESSION_BY_OVERLAY.put(overlay, session);
        }
        return session;
    }

    private void screenRendered(ScreenEvent.Render.Post event) {
        if (finished) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || event.getScreen() != mc.screen) { resetScreen(); return; }
        if (renderedScreen != mc.screen) { renderedScreen = mc.screen; screenFirstTick = ticks; screenFrames = 0; }
        screenFrames++;
    }

    private static void resetScreen() { renderedScreen = null; screenFrames = 0; screenFirstTick = 0; }
    private static boolean settled(int minimumTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null || mc.screen != renderedScreen) { resetScreen(); return false; }
        return screenFrames >= 3 && ticks - screenFirstTick >= minimumTicks;
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished) return;
        ticks++; if (firstTickNanos == 0) firstTickNanos = System.nanoTime();
        try {
            require(System.nanoTime() - firstTickNanos < 150_000_000_000L, "Drippy integration acceptance timed out");
            if (observerFailure != null) throw new IllegalStateException("Loading observation failed", observerFailure);
            Minecraft mc = Minecraft.getInstance();
            if (mc.getOverlay() != null || mc.screen != renderedScreen) resetScreen();
            if (stage == 0) {
                if (!(mc.screen instanceof TitleScreen) || !settled(40)) return;
                require(!mc.screen.getClass().getName().equals(WORKS_TITLE), "Menu Works unexpectedly replaced the FancyMenu title");
                verifySession(1, earlyMenuWorks);
                if (!earlyMenuWorks) require(SESSIONS.getFirst().overlayClass.equals("de.keksuccino.drippyloadingscreen.neoforge.CustomLoadingOverlay"), "Cold loading did not use genuine Drippy CustomLoadingOverlay");
                if (productPresent) {
                    require(hookInstalled, "Product observation was not attached");
                    require(!field(runtime.getClass(), "enabled").getBoolean(runtime), "Title customization enabled without title opt-in");
                    titleLayoutBefore = JSON.toJson(invoke(runtime, "layout"));
                    bootstrapLayoutBefore = JSON.toJson(invoke(runtime, "bootstrapLayout"));
                    if (!earlyMenuWorks) {
                        Map<String, Object> state = diagnostics(loadingService);
                        require(!Boolean.TRUE.equals(state.get("enabled")) && number(state.get("customFrames")) == 0, "Menu Works decorated Drippy cold loading before opt-in");
                        check("coexist-disabled-by-default", "Genuine Drippy cold overlay remained active; Menu Works custom loading count was zero and native/Fancy title was preserved");
                    }
                }
                captureScreen("native-title-after-cold.png");
                check("cold-native-title", "Real cold loading completed into settled native title controls");
                check("cold-resource-overlay", "Observed actual native reload progress, completion and cold frames before the first client tick");
                if (drippyColdOnly) {
                    require(SESSIONS.size() == 1, "Original-provider cold observation included another loading session");
                    verifyPhaseIsolation();
                    require(loadingLayoutBefore.equals("missing")
                            && fileFingerprint(config.resolve("themenuworks/loading-layout.json")).equals("missing"),
                            "Cold coexistence unexpectedly opted into custom resource loading");
                    Map<String, Object> selected = providerSnapshot();
                    require(Boolean.FALSE.equals(selected.get("running")) && Boolean.FALSE.equals(selected.get("renderThreadAlive"))
                            && number(selected.get("currentFrameTimestampNanos")) > 0,
                            "Actual original Drippy early renderer did not finish its handoff");
                    Path probePath = output.resolve("provider-live.json");
                    require(Files.size(probePath) <= 65536, "Oversized early observation");
                    var probe = JsonParser.parseString(Files.readString(probePath)).getAsJsonObject();
                    require(probe.get("status").getAsString().equals("HANDED_OFF")
                            && probe.get("earlyObserved").getAsBoolean() && probe.get("handoffObserved").getAsBoolean()
                            && probe.get("processId").getAsLong() == ProcessHandle.current().pid()
                            && probe.get("providerIdentity").getAsString().equals(selected.get("providerIdentity"))
                            && probe.get("providerOriginSha256").getAsString().equals(selected.get("providerOriginSha256"))
                            && (!probe.has("probeError") || probe.get("probeError").getAsString().isEmpty()),
                            "Original Drippy early-to-game observation differs from the selected provider");
                    REPORT.put("providerAfterCold", selected); REPORT.put("earlyProbeAfterHandoff", probe);
                    REPORT.put("resourceReloadRequested", false);
                    check("original-drippy-provider-handoff", "The actual pinned Drippy provider rendered early and kept its identity through handoff to genuine Drippy CustomLoadingOverlay and native/Fancy title; exact beta.4 remained present without opt-in");
                    finished = true;
                    pressTranslated("menu.quit");
                    check("native-quit", "Invoked the existing native Quit callback after the single original-provider cold observation; no new pointer, editor or reload exercise");
                    REPORT.put("status", "PASS"); REPORT.put("finishedUtc", Instant.now().toString()); REPORT.put("clientTicks", ticks);
                    writeReport(); System.out.println("[MenuWorksDrippyAcceptance] PASS original-provider cold-only " + scenario);
                    return;
                }
                if (coldOnly) {
                    require(SESSIONS.size() == 1, "Focused cold observation unexpectedly included another resource-loading session");
                    verifyPhaseIsolation();
                    require(loadingLayoutBefore.equals(fileFingerprint(config.resolve("themenuworks/loading-layout.json"))), "Cold launch changed the supplied original loading fixture");
                    Map<String, Object> selected = providerSnapshot();
                    Object raw = selected.get("providerDiagnostics");
                    require(raw instanceof Map<?, ?>, "Actual selected provider has no handoff diagnostics");
                    Map<?, ?> state = (Map<?, ?>) raw;
                    if (expectUserEarlyFailure) verifyRejectedEarlyFile(state);
                    else require(Boolean.TRUE.equals(state.get("handedOff")) && !Boolean.TRUE.equals(state.get("failed"))
                            && number(state.get("customEarlyFrames")) >= 3,
                            "Menu Works early provider did not render and complete handoff");
                    REPORT.put("providerAfterCold", selected);
                    REPORT.put("loadingLayoutSha256", loadingLayoutBefore);
                    REPORT.put("resourceReloadRequested", false);
                    check(expectUserEarlyFailure ? "early-native-fallback-handoff" : "early-provider-handoff",
                            expectUserEarlyMissing
                                    ? "Normal local asset read reported NoSuchFileException before any image reader; zero custom early/handoff frames or retained decoration; genuine native early rendering handed off to later loading and native/Fancy title"
                                    : expectUserEarlyFailure
                                    ? "Normal decoder rejected the malformed local GIF; zero custom early/handoff frames or retained decoration; actual native early frames continued and handed off to visible later loading and native/Fancy title"
                                    : "Exact selected Menu Works provider retained its identity and completed handoff to visible cold loading and the native/Fancy title; all original dependency JARs remain installed");
                    finished = true;
                    pressTranslated("menu.quit");
                    check("native-quit", "Invoked the existing native Quit callback after cold observation; no new pointer or editor test");
                    REPORT.put("status", "PASS"); REPORT.put("finishedUtc", Instant.now().toString()); REPORT.put("clientTicks", ticks);
                    writeReport(); System.out.println("[MenuWorksDrippyAcceptance] PASS cold-only " + scenario);
                    return;
                }
                if (productPresent && !earlyMenuWorks) {
                    require(pressKey(mc.screen, GLFW.GLFW_KEY_F8), "Registered F8 editor key was not handled");
                    enter(10);
                } else enter(20);
            } else if (stage == 10) {
                if (!isEditor() || !settled(3) || !editorAssetsReady()) return;
                require(editorPhase().equals("TITLE"), "F8 did not open the title editor");
                check("f8-editor", "Registered NeoForge F8 key handler opened the real editor from the preserved title");
                pressLiteral("More"); enter(11);
            } else if (stage == 11) {
                if (!settled(3)) return;
                pressLiteral("Choose screen"); enter(12);
            } else if (stage == 12) {
                if (!settled(3)) return;
                pressLiteral("Resource loading"); enter(13);
            } else if (stage == 13) {
                if (!isEditor() || !settled(3) || !editorAssetsReady()) return;
                require(editorPhase().equals("RESOURCE_LOAD"), "The phase picker did not open the resource-loading editor");
                captureScreen("resource-editor-before-save.png");
                require(loadingLayoutBefore.equals("missing") && !Files.exists(config.resolve("themenuworks/loading-layout.json")), "Loading opt-in existed before Save");
                pressLiteral("Save"); enter(14);
            } else if (stage == 14) {
                if (!(mc.screen instanceof ConfirmScreen) || !settled(3)) return;
                require(mc.screen.getTitle().getString().equals("Use this resource loading screen?"), "Unexpected confirmation dialog");
                require(!Files.exists(config.resolve("themenuworks/loading-layout.json")), "Save wrote the opt-in before native confirmation");
                captureScreen("resource-opt-in-confirmation.png");
                pressTranslated("gui.yes"); saveConfirmed = true; enter(15);
            } else if (stage == 15) {
                if (!(mc.screen instanceof TitleScreen) || !settled(40)) return;
                require(saveConfirmed, "Resource loading was enabled without the actual confirmation callback");
                Path saved = config.resolve("themenuworks/loading-layout.json");
                JsonObject document = readObject(saved);
                require("RESOURCE_LOAD".equals(document.get("phase").getAsString()), "Saved opt-in has the wrong phase");
                require(Boolean.TRUE.equals(diagnostics(loadingService).get("enabled")), "Confirmed resource-loading save did not enable the runtime");
                verifyPhaseIsolation();
                REPORT.put("savedLoadingLayoutSha256", hash(saved));
                captureScreen("native-title-after-opt-in.png");
                check("resource-loading-opt-in", "F8 → More → Choose screen → Resource loading → Save → native Yes created only the loading-phase opt-in");
                enter(20);
            } else if (stage == 20) {
                if (!(mc.screen instanceof TitleScreen) || !settled(3)) return;
                sessionBeforeReload = SESSIONS.size();
                REPORT.put("sessionBeforeReload", sessionBeforeReload);
                reload = mc.reloadResourcePacks(); enter(21);
            } else if (stage == 21) {
                if (!reload.isDone() || !(mc.screen instanceof TitleScreen) || !settled(40)) return;
                reload.join();
                require(SESSIONS.size() > sessionBeforeReload, "Actual resource reload produced no new observed overlay");
                verifySession(SESSIONS.size(), productPresent);
                if (productPresent) verifyPhaseIsolation();
                captureScreen("native-title-after-reload.png");
                check("actual-resource-reload", productPresent ? "Actual Minecraft reload completed with the opted-in Menu Works scene visibly present over the original installed Drippy stack" : "Actual Minecraft reload completed through the original Drippy loading path");
                pressTranslated("menu.options"); enter(30);
            } else if (stage == 30) {
                if (!settled(3)) return;
                require(mc.screen.getClass().getSimpleName().equals("OptionsScreen"), "Native Options action opened the wrong screen");
                captureScreen("native-options.png");
                check("native-options", "The actual preserved title Options button opened Minecraft OptionsScreen");
                pressTranslated("gui.done"); enter(31);
            } else if (stage == 31) {
                if (!(mc.screen instanceof TitleScreen) || !settled(3)) return;
                captureScreen("native-title-after-options.png");
                verifyNativeTitle();
                if (productPresent) verifyPhaseIsolation();
                Map<String, Object> finalProvider = providerSnapshot();
                REPORT.put("providerAfterReload", finalProvider);
                check("provider-preserved", "Actual provider identity and original binary were unchanged after resource reload and native Options return");
                check("native-title-return", "Options Done returned to settled native/Fancy title controls");
                finished = true;
                pressTranslated("menu.quit");
                check("native-quit", "Invoked the actual native title Quit callback");
                REPORT.put("status", "PASS"); REPORT.put("finishedUtc", Instant.now().toString()); REPORT.put("clientTicks", ticks);
                writeReport(); System.out.println("[MenuWorksDrippyAcceptance] PASS " + scenario);
            }
        } catch (Throwable failure) { fail(failure); }
    }

    private static void verifyRejectedEarlyFile(Map<?, ?> state) {
        if (expectUserEarlyMissing) { verifyMissingEarlyFile(state); return; }
        require(Boolean.TRUE.equals(state.get("handedOff")) && Boolean.TRUE.equals(state.get("failed"))
                && Boolean.TRUE.equals(state.get("hookInstalled")) && number(state.get("initializationCount")) == 1,
                "Expected local-file rejection did not preserve selected-provider handoff");
        require("ci/user-early.gif".equals(state.get("failureReference"))
                && Set.of("IOException", "IIOException", "EOFException").contains(state.get("failureType")),
                "Early failure was not malformed local GIF rejection");
        require(number(state.get("nativeEarlyFrames")) >= 3 && number(state.get("customEarlyFrames")) == 0
                && number(state.get("customHandoffFrames")) == 0 && number(state.get("firstCustomEpochMillis")) == 0,
                "Expected native fallback drew custom or stale early frames");
        for (String key : List.of("retainedBytes", "nativePixelBytes", "gpuBytes", "queuedAssetRequests")) {
            require(number(state.get(key)) == 0, "Failed early decoration retained resources: " + key);
        }
        Map<?, ?> resources = (Map<?, ?>) state.get("resourceLoad");
        Map<?, ?> asset = (Map<?, ?>) resources.get("asset");
        require("imageio".equals(asset.get("decoder")) && Boolean.TRUE.equals(asset.get("workerStarted"))
                && Boolean.TRUE.equals(asset.get("deadlineIncludesQueue")) && number(asset.get("deadlineMillis")) == 1500
                && Set.of("IOException", "IIOException", "EOFException").contains(asset.get("status"))
                && String.valueOf(asset.get("failureStage")).startsWith("imageio-")
                && number(asset.get("readerOrIntegrityNanos")) >= 0
                && number(asset.get("requestNanos")) >= 0 && number(asset.get("requestNanos")) < 1_500_000_000L,
                "Malformed GIF did not fail through the normal decoder within its unchanged bound");
    }

    private static void verifyMissingEarlyFile(Map<?, ?> state) {
        require(Boolean.TRUE.equals(state.get("handedOff")) && Boolean.TRUE.equals(state.get("failed"))
                && Boolean.TRUE.equals(state.get("hookInstalled")) && number(state.get("initializationCount")) == 1,
                "Missing local file did not preserve selected-provider handoff");
        require("ci/user-early.gif".equals(state.get("failureReference"))
                && "NoSuchFileException".equals(state.get("failureType"))
                && !Files.exists(config.resolve("themenuworks/assets/ci/user-early.gif"), java.nio.file.LinkOption.NOFOLLOW_LINKS),
                "Expected configured animation file is not genuinely absent");
        require(number(state.get("nativeEarlyFrames")) >= 3 && number(state.get("customEarlyFrames")) == 0
                && number(state.get("customHandoffFrames")) == 0 && number(state.get("firstCustomEpochMillis")) == 0,
                "Missing-file fallback drew custom or stale early frames");
        for (String key : List.of("retainedBytes", "nativePixelBytes", "gpuBytes", "queuedAssetRequests")) {
            require(number(state.get(key)) == 0, "Missing early file retained decoration resources: " + key);
        }
        Map<?, ?> resources = (Map<?, ?>) state.get("resourceLoad");
        Map<?, ?> asset = (Map<?, ?>) resources.get("asset");
        require("imageio".equals(asset.get("decoder")) && Boolean.TRUE.equals(asset.get("workerStarted"))
                && Boolean.TRUE.equals(asset.get("deadlineIncludesQueue")) && number(asset.get("deadlineMillis")) == 1500
                && "NoSuchFileException".equals(asset.get("status")) && "input-read".equals(asset.get("failureStage"))
                && number(asset.get("inputReadNanos")) == -1 && number(asset.get("readerOrIntegrityNanos")) == -1
                && number(asset.get("pixelsNanos")) == -1
                && number(asset.get("requestNanos")) >= 0 && number(asset.get("requestNanos")) < 1_500_000_000L,
                "Missing file did not fail at normal bounded input read before image decoding");
    }

    private static void verifySession(int id, boolean expectCustom) {
        require(id >= 1 && id <= SESSIONS.size(), "Expected loading session is absent");
        Session session = SESSIONS.get(id - 1);
        require(session.frames >= 3 && session.doneFrames > 0 && session.beforeDoneFrames > 0, "Actual loading lacks in-progress and completed observations");
        require(session.finiteRawProgressFrames == session.frames && session.nonFiniteRawProgressFrames == 0, "Loading contains a non-finite native progress reading");
        if (id == 1) require(session.preTickFrames > 0, "Cold loading was not observed before client ticks");
        if (productPresent) {
            require(session.productSamples > 0, "No unchanged-product callback was observed for this loading session");
            require(session.framesWithFreshProductCallback == session.frames, "A loading frame lacked a fresh product callback at the final capture boundary");
            require(!Boolean.TRUE.equals(session.productDiagnostics.get("failed")) && !Boolean.TRUE.equals(session.productDiagnostics.get("reloadUnsuccessful")), "Product loading reported failure");
        }
        if (expectCustom && expectUserEarlyFailure && coldOnly && id == 1) {
            require(session.productCustomFrames >= 3 && session.productPixelProof,
                    "Expected later decoration was not visibly established during the actual cold loading overlay");
            REPORT.put("recoveryLaterVisibilityScope", session.productCustomBeforeDone >= 3
                    ? "Custom pixel proof during actual resource loading; native progress and completion also observed"
                    : "Native progress remained available while resources loaded; custom pixel proof may occur in the actual completion/fade interval, not proof of pre-completion custom rendering");
        }
        else if (expectCustom) require(session.productCustomBeforeDone >= 3 && session.productPixelProof, "Expected custom loading was not visibly established before actual completion");
        else require(session.productCustomFrames == 0, "Menu Works unexpectedly decorated a non-opted-in loading session");
    }

    private static void verifyPhaseIsolation() throws Exception {
        require(protectedFiles.equals(protectedFiles()), "Resource-loading opt-in changed title/bootstrap files or fml.toml");
        require(titleLayoutBefore.equals(JSON.toJson(invoke(runtime, "layout"))), "Resource-loading opt-in changed the cached title layout");
        require(bootstrapLayoutBefore.equals(JSON.toJson(invoke(runtime, "bootstrapLayout"))), "Resource-loading opt-in changed the cached bootstrap layout");
        require(!field(runtime.getClass(), "enabled").getBoolean(runtime), "Resource-loading opt-in enabled the custom title");
        verifyNativeTitle();
    }

    private static void verifyNativeTitle() {
        Screen screen = Minecraft.getInstance().screen;
        require(screen instanceof TitleScreen && !screen.getClass().getName().equals(WORKS_TITLE), "Native/Fancy title was replaced");
        for (String key : List.of("menu.singleplayer", "menu.options", "menu.quit")) {
            AbstractButton button = translatedButton(key);
            require(button.active && button.visible, "Native title control is unavailable: " + key);
        }
    }

    private static void verifyIdentity() throws Exception {
        require(FMLLoader.isProduction() && FMLLoader.launcherHandlerName().equals("forgeclient"), "This observer requires an actual production forgeclient launch");
        require(Runtime.version().feature() == 21, "This observer requires Java 21");
        require(SharedConstants.getCurrentVersion().getName().equals("1.21.1"), "Unexpected Minecraft version");
        Map<String, String> versions = new LinkedHashMap<>();
        for (var expected : Map.of("neoforge", "21.1.249", "drippyloadingscreen", "3.1.5", "fancymenu", "3.9.12", "konkrete", "1.9.9", "melody", "1.0.10").entrySet()) {
            String actual = ModList.get().getModContainerById(expected.getKey()).orElseThrow().getModInfo().getVersion().toString();
            require(actual.equals(expected.getValue()), "Unexpected dependency version: " + expected.getKey() + "=" + actual);
            versions.put(expected.getKey(), actual);
        }
        require(ModList.get().isLoaded("themenuworks") == productPresent, "Product presence differs from the scenario");
        REPORT.put("versions", versions); REPORT.put("production", true); REPORT.put("launchTarget", FMLLoader.launcherHandlerName());
        REPORT.put("minecraft", SharedConstants.getCurrentVersion().getName()); REPORT.put("java", System.getProperty("java.version"));
        REPORT.put("productPresent", productPresent);
        if (productPresent) {
            String expectedHash = required("themenuworks.expectedSha256");
            require(expectedHash.matches("[0-9a-f]{64}"), "Expected product SHA-256 is not 64 lowercase hexadecimal digits");
            String expectedVersion = required("themenuworks.expectedVersion");
            require(Set.of("0.3.0-beta.1", "0.3.0-beta.2", "0.3.0-beta.3", "0.3.0-beta.4").contains(expectedVersion), "Unexpected requested Menu Works version: " + expectedVersion);
            String productVersion = ModList.get().getModContainerById("themenuworks").orElseThrow().getModInfo().getVersion().toString();
            require(productVersion.equals(expectedVersion), "Unexpected Menu Works product version: " + productVersion);
            versions.put("themenuworks", productVersion);
            Path requested = Path.of(required("themenuworks.expectedJar")).toRealPath();
            require(expectedHash.equals(hash(requested)), "Expected product file differs from the requested hosted binary");
            Class<?> main = Class.forName("dev.anya.themenuworks.MenuWorks");
            Path actual = physicalArchive(main);
            require(expectedHash.equals(hash(actual)), "Loaded product archive differs from the requested hosted binary");
            REPORT.put("expectedProductVersion", expectedVersion); REPORT.put("productVersion", productVersion);
            REPORT.put("productJarSha256", expectedHash);
            REPORT.put("productJarBytes", Files.size(actual)); REPORT.put("productOrigin", actual.toString());
        }
        check("production-original-binaries", "Production launcher, exact dependency versions and scenario product presence verified; any installed Menu Works binary matches its requested hosted SHA-256");
    }

    private static Map<String, Object> providerSnapshot() throws Exception {
        ImmediateWindowProvider provider = (ImmediateWindowProvider) field(ImmediateWindowHandler.class, "provider").get(null);
        require(provider != null && provider.name().equals(expectedProvider), "The actual selected early provider is not the requested control");
        require(provider.getClass().getName().equals(earlyMenuWorks ? WORKS_PROVIDER : DRIPPY_PROVIDER), "Actual early provider class is incorrect");
        if (initialProvider == null) initialProvider = provider; else require(initialProvider == provider, "The selected early provider instance changed");
        Path origin = physicalArchive(provider.getClass());
        String actualHash = hash(origin);
        String wantedHash = required(earlyMenuWorks ? "themenuworks.expectedSha256" : "themenuworks.drippy.expectedSha256");
        require(actualHash.equals(wantedHash), "Selected provider origin differs from the pinned original binary");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sampledEpochMillis", System.currentTimeMillis()); row.put("processId", ProcessHandle.current().pid());
        row.put("providerName", provider.name()); row.put("providerClass", provider.getClass().getName());
        row.put("providerIdentity", Integer.toHexString(System.identityHashCode(provider)));
        row.put("providerOriginPath", origin.toString()); row.put("providerOriginSha256", actualHash);
        row.put("providerOriginBytes", Files.size(origin)); row.put("providerCodeSource", String.valueOf(provider.getClass().getProtectionDomain().getCodeSource().getLocation()));
        if (earlyMenuWorks) row.put("providerDiagnostics", invoke(provider, "diagnostics"));
        else {
            Thread thread = (Thread) field(provider.getClass(), "renderThread").get(provider);
            row.put("window", field(provider.getClass(), "window").getLong(provider));
            row.put("running", field(provider.getClass(), "running").getBoolean(provider));
            row.put("renderThreadAlive", thread != null && thread.isAlive());
            row.put("currentFrameTimestampNanos", field(provider.getClass(), "currentFrameTimestampNanos").getLong(provider));
            row.put("effectiveWindowTitle", field(provider.getClass(), "effectiveWindowTitle").get(provider));
        }
        row.put("status", "OBSERVED_ACTUAL_PROVIDER");
        return row;
    }

    private static void captureLoading(GuiGraphics graphics, Session session, String name, float progress, boolean done, boolean requireProductPixels) throws Exception {
        graphics.flush();
        Map<String, Object> capture = new LinkedHashMap<>();
        capture.put("file", name); capture.put("sessionId", session.id); capture.put("overlayClass", session.overlayClass);
        capture.put("captureBoundary", CAPTURE_BOUNDARY);
        capture.put("renderFrameSequence", session.renderFrameSequence);
        capture.put("nativeFrame", session.frames);
        capture.put("productCallbackFresh", session.productCallbackFresh);
        capture.put("productCallbacksThisFrame", session.productCallbacksThisFrame);
        capture.put("productSamplesBeforeFrame", session.productSamplesBeforeFrame);
        capture.put("productSamplesAfterFrame", session.productSamples);
        capture.put("rawActualProgress", session.lastRawProgress);
        capture.put("clampedDisplayProgress", progress);
        capture.put("displayNormalization", "Observation only: clamp finite raw progress to [0,1]; native smoothing is not sampled");
        capture.put("reloadDone", done); capture.put("beforeFirstClientTick", ticks == 0);
        capture.put("menuWorksCustomThisFrame", session.productCustomThisFrame);
        capture.put("menuWorksDiagnostics", session.productDiagnostics);
        try (NativeImage pixels = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            pixels.writeToFile(output.resolve(name));
            if (requireProductPixels) {
                Map<String, Object> proof = fixturePixels(pixels);
                capture.put("visibleMenuWorksFixture", proof);
                CAPTURES.add(capture);
                require(number(proof.get("brightFixturePixels")) >= 10, "Menu Works callback ran but its original animation was absent from final loading pixels");
                return;
            }
        }
        CAPTURES.add(capture);
    }

    private static Map<String, Object> fixturePixels(NativeImage pixels) throws Exception {
        Object layout = invoke(loadingService, "layout");
        JsonObject json = JSON.toJsonTree(layout).getAsJsonObject();
        String id = null;
        for (var element : json.getAsJsonArray("elements")) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("asset") && object.get("asset").getAsString().equals("builtin:orbit.gif")) { id = object.get("id").getAsString(); break; }
        }
        require(id != null, "Expected original fixture is absent from the loading demonstration");
        Minecraft mc = Minecraft.getInstance();
        int guiWidth = mc.getWindow().getGuiScaledWidth(), guiHeight = mc.getWindow().getGuiScaledHeight();
        Class<?> geometry = Class.forName("dev.anya.themenuworks.layout.LayoutGeometry");
        Map<?, ?> positions = (Map<?, ?>) geometry.getMethod("resolve", layout.getClass(), double.class, double.class).invoke(null, layout, (double) guiWidth, (double) guiHeight);
        Object resolved = positions.get(id);
        require(resolved != null && Boolean.TRUE.equals(invoke(resolved, "visible")), "Loading fixture does not resolve visibly");
        double cx = ((Number) invoke(resolved, "centerX")).doubleValue(), cy = ((Number) invoke(resolved, "centerY")).doubleValue();
        double width = ((Number) invoke(resolved, "width")).doubleValue(), height = ((Number) invoke(resolved, "height")).doubleValue();
        double rotation = Math.toRadians(-((Number) invoke(resolved, "rotation")).doubleValue());
        double sx = (double) pixels.getWidth() / guiWidth, sy = (double) pixels.getHeight() / guiHeight;
        int lavender = 0, cyan = 0, sampled = 0;
        double radius = Math.hypot(width, height) / 2;
        int left = Math.max(0, (int) Math.floor((cx - radius) * sx)), right = Math.min(pixels.getWidth(), (int) Math.ceil((cx + radius) * sx));
        int top = Math.max(0, (int) Math.floor((cy - radius) * sy)), bottom = Math.min(pixels.getHeight(), (int) Math.ceil((cy + radius) * sy));
        for (int y = top; y < bottom; y++) for (int x = left; x < right; x++) {
            double dx = (x + 0.5) / sx - cx, dy = (y + 0.5) / sy - cy;
            if (Math.abs(dx * Math.cos(rotation) - dy * Math.sin(rotation)) > width * 0.36 || Math.abs(dx * Math.sin(rotation) + dy * Math.cos(rotation)) > height * 0.36) continue;
            sampled++;
            int rgba = pixels.getPixelRGBA(x, y), red = rgba & 255, green = (rgba >>> 8) & 255, blue = (rgba >>> 16) & 255;
            if (red >= 160 && red <= 215 && green >= 130 && green <= 195 && blue >= 210 && blue > red + 20 && blue > green + 30) lavender++;
            if (red >= 125 && red <= 190 && green >= 190 && blue >= 200 && green > red + 25 && blue > red + 30) cyan++;
        }
        Map<String, Object> proof = new LinkedHashMap<>();
        proof.put("fixtureId", id); proof.put("brightFixturePixels", lavender + cyan); proof.put("minimumBrightFixturePixels", 10);
        proof.put("lavenderPixels", lavender); proof.put("cyanPixels", cyan); proof.put("sampledInteriorPixels", sampled);
        proof.put("resolved", resolved); proof.put("guiWidth", guiWidth); proof.put("guiHeight", guiHeight);
        proof.put("framebufferWidth", pixels.getWidth()); proof.put("framebufferHeight", pixels.getHeight());
        return proof;
    }

    private static void captureScreen(String name) throws Exception {
        require(settled(3), "Attempted a UI screenshot before actual settled renders");
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof TitleScreen) verifyNativeTitle();
        try (NativeImage pixels = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) { pixels.writeToFile(output.resolve(name)); }
        CAPTURES.add(Map.of("file", name, "screenClass", screen.getClass().getName(), "renderedFrames", screenFrames, "settledTicks", ticks - screenFirstTick));
    }

    private static boolean isEditor() { Screen screen = Minecraft.getInstance().screen; return screen != null && screen.getClass().getName().equals(EDITOR); }
    private static boolean editorAssetsReady() throws Exception { return Boolean.TRUE.equals(method(Minecraft.getInstance().screen.getClass(), "assetsReady").invoke(Minecraft.getInstance().screen)); }
    private static String editorPhase() throws Exception {
        Object draft = field(Minecraft.getInstance().screen.getClass(), "draft").get(Minecraft.getInstance().screen);
        return String.valueOf(field(draft.getClass(), "phase").get(draft));
    }
    private static void pressLiteral(String label) {
        for (var child : Minecraft.getInstance().screen.children()) if (child instanceof AbstractButton button && button.getMessage().getString().equals(label)) { press(button); return; }
        throw new IllegalStateException("Expected exact UI button is missing: " + label);
    }
    private static AbstractButton translatedButton(String key) {
        for (var child : Minecraft.getInstance().screen.children()) if (child instanceof AbstractButton button
                && button.getMessage().getContents() instanceof TranslatableContents content && content.getKey().equals(key)) return button;
        throw new IllegalStateException("Expected native UI button is missing: " + key);
    }
    private static void pressTranslated(String key) { press(translatedButton(key)); }
    private static void press(AbstractButton button) { require(button.visible && button.active, "Requested button is unavailable"); button.onPress(); }
    private static boolean pressKey(Screen screen, int key) {
        ScreenEvent.KeyPressed.Pre before = new ScreenEvent.KeyPressed.Pre(screen, key, 0, 0);
        NeoForge.EVENT_BUS.post(before);
        if (before.isCanceled() || screen.keyPressed(key, 0, 0)) return true;
        ScreenEvent.KeyPressed.Post after = new ScreenEvent.KeyPressed.Post(screen, key, 0, 0);
        NeoForge.EVENT_BUS.post(after); return after.isCanceled();
    }
    private static Map<String, String> protectedFiles() throws Exception {
        Map<String, String> result = new LinkedHashMap<>();
        for (String name : List.of("themenuworks/layout.json", "themenuworks/layout.last-good.json", "themenuworks/bootstrap-layout.json", "themenuworks/bootstrap-layout.last-good.json", "fml.toml")) result.put(name, fileFingerprint(config.resolve(name)));
        return result;
    }
    private static String fileFingerprint(Path path) throws Exception { return Files.exists(path) ? hash(path) : "missing"; }
    private static JsonObject readObject(Path path) throws Exception { require(Files.size(path) <= 262144, "JSON evidence input exceeds bound"); return JsonParser.parseString(Files.readString(path)).getAsJsonObject(); }
    @SuppressWarnings("unchecked") private static Map<String, Object> diagnostics(Object service) throws Exception { return new LinkedHashMap<>((Map<String, Object>) invoke(service, "diagnostics")); }
    private static Object invoke(Object target, String name) throws Exception { return target.getClass().getMethod(name).invoke(target); }
    private static Field field(Class<?> type, String name) throws Exception {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) try { Field field = current.getDeclaredField(name); field.setAccessible(true); return field; } catch (NoSuchFieldException ignored) { }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }
    private static Method method(Class<?> type, String name) throws Exception { Method method = type.getDeclaredMethod(name); method.setAccessible(true); return method; }
    private static long number(Object value) { return ((Number) Objects.requireNonNull(value)).longValue(); }
    private static Path physicalArchive(Class<?> type) throws Exception {
        Module module = type.getModule(); require(module.isNamed() && module.getLayer() != null, "Class is not from a resolved production module");
        Path path = Path.of(module.getLayer().configuration().findModule(module.getName()).orElseThrow().reference().location().orElseThrow());
        for (int depth = 0; depth < 8; depth++) {
            if (!(path.getFileSystem() instanceof UnionFileSystem union)) { path = path.toRealPath(); require(Files.isRegularFile(path), "Runtime class came from a directory"); return path; }
            path = union.getPrimaryPath();
        }
        throw new IllegalStateException("Archive origin nesting exceeds bound");
    }
    private static String hash(Path path) throws Exception {
        require(Files.size(path) <= 256L * 1024 * 1024, "Hashed fixture file exceeds bound");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) { byte[] buffer = new byte[65536]; for (int count; (count = input.read(buffer)) != -1;) digest.update(buffer, 0, count); }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void atomicJson(Path path, Object data) throws Exception {
        String text = JSON.toJson(data) + "\n"; require(text.length() <= 1_048_576, "Evidence JSON exceeds bound");
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp"); Files.writeString(temporary, text, StandardCharsets.UTF_8);
        try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
    }
    private static void writeReport() throws Exception { REPORT.put("loadingSessions", SESSIONS.stream().map(Session::report).toList()); atomicJson(output.resolve("drippy-result.json"), REPORT); }
    private static void fail(Throwable failure) {
        finished = true; REPORT.put("status", "FAIL"); REPORT.put("stage", stage); REPORT.put("failure", failure.toString());
        StringWriter trace = new StringWriter(); failure.printStackTrace(new PrintWriter(trace)); REPORT.put("stackTrace", trace.toString());
        try { try (NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) { image.writeToFile(output.resolve("failure.png")); } writeReport(); } catch (Throwable ignored) { }
        failure.printStackTrace(); System.exit(1);
    }
    private static String required(String key) { String value = System.getProperty(key); require(value != null && !value.isBlank(), "Missing property " + key); return value; }
    private static void check(String name, String evidence) { CHECKS.add(Map.of("name", name, "status", "PASS", "evidence", evidence)); }
    private static void enter(int next) { stage = next; stageTick = ticks; }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
