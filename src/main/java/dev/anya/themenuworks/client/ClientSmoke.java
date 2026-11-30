package dev.anya.themenuworks.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.anya.themenuworks.layout.Anchor;
import dev.anya.themenuworks.layout.Element;
import dev.anya.themenuworks.layout.Kind;
import dev.anya.themenuworks.layout.Layout;
import dev.anya.themenuworks.layout.LayoutGeometry;
import dev.anya.themenuworks.layout.LayoutIO;
import dev.anya.themenuworks.layout.Resolved;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/**
 * Hosted development-client acceptance harness. Exclude ClientSmoke*.class from the delivered JAR.
 * Invoked reflectively only when -Dthemenuworks.ci=true. No world, server, or external URL is opened.
 * Every UI step runs from client ticks; the render thread never sleeps or waits for a future.
 */
public final class ClientSmoke {
    private static Harness harness;
    private static boolean providerInstalled;
    private static volatile long slowStartedNanos;
    private static volatile long slowEndedNanos;

    private ClientSmoke() { }

    public static void beforeStart(ClientRuntime runtime) {
        if (!Boolean.getBoolean("themenuworks.ci")) return;
        if ("slow".equals(System.getProperty("themenuworks.ci.scenario", "normal")) && !providerInstalled) {
            IIORegistry.getDefaultInstance().registerServiceProvider(new SlowImageReaderSpi());
            providerInstalled = true;
        }
    }

    public static void tick(ClientRuntime runtime) {
        if (!Boolean.getBoolean("themenuworks.ci")) return;
        LoadingSmoke.clientTickStarted();
        if (harness == null) harness = new Harness(runtime);
        harness.tick();
    }

    private enum Phase {
        WAIT_TITLE, SINGLEPLAYER, MULTIPLAYER, MODS, OPTIONS, LANGUAGE, ACCESSIBILITY, URL_CONFIRMATION,
        MATRIX_REQUEST, MATRIX_SETTLE, FULLSCREEN_ENTER, FULLSCREEN_WAIT,
        FULLSCREEN_EXIT, FULLSCREEN_RETURN, EDITOR_OPEN, EDITOR_FROM_VANILLA, EDITOR_SELECT, EDITOR_MOVE,
        EDITOR_ROTATE, EDITOR_RESIZE, EDITOR_UNDO, EDITOR_PREVIEW, EDITOR_SAVE,
        PERSISTENCE, LOADING_EDITOR_OPEN, LOADING_EDITOR_SELECT, LOADING_EDITOR_MOVE,
        LOADING_EDITOR_ROTATE, LOADING_EDITOR_RESIZE, LOADING_EDITOR_SAVE, LOADING_PERSISTENCE,
        RESOURCE_RELOAD, RESOURCE_RELOAD_WAIT, RESOURCE_RELOAD_OPTIONS, RESOURCE_RELOAD_RETURN,
        LOADING_ERROR_WAIT, LOADING_ERROR_OPTIONS, LOADING_ERROR_RETURN,
        RESTART_WAIT, ERROR_WAIT, ERROR_OPTIONS, ERROR_RETURN, FINISH, DONE
    }

    private static final class Harness {
        private final Minecraft mc = Minecraft.getInstance();
        private final ClientRuntime runtime;
        private final String scenario = System.getProperty("themenuworks.ci.scenario", "normal");
        private final Path output;
        private final long started = System.nanoTime();
        private final Map<String, Object> report = new LinkedHashMap<>();
        private final List<Map<String, Object>> checks = new ArrayList<>();
        private final List<Map<String, Object>> matrix = new ArrayList<>();
        private final List<String> screenshots = new ArrayList<>();
        private final Set<Integer> uploadedAnimationFrames = new TreeSet<>();
        private final int[][] windows = {{1280, 720}, {1024, 768}, {1600, 900}, {1280, 1024}};
        private Phase phase;
        private long ticks, phaseTick, firstReadyTick = -1, firstReadyMillis = -1, peakHeapBytes, peakDecodedBytes, maxTextureStepNanos;
        private long peakNativePixelBytes;
        private long failureTitleTick = -1;
        private long slowWorkerTicks;
        private int matrixIndex;
        private boolean vanillaObserved, visibleVanillaObserved, customObserved;
        private Element originalFixture, movedFixture, rotatedFixture, beforeResize;
        private Layout expectedSaved;
        private Element loadingOriginal, loadingMoved, loadingRotated;
        private Layout expectedLoadingSaved;
        private String titleFileHashBeforeLoading;
        private long sessionBeforeReload;
        private CompletableFuture<LayoutIO.LoadResult> reloaded;
        private CompletableFuture<RestartEvidence> restartEvidence;
        private CompletableFuture<PhasePersistenceEvidence> phasePersistence;
        private CompletableFuture<LayoutIO.LoadResult> loadingFailureTitleEvidence;
        private CompletableFuture<Void> resourceReload;
        private String fixtureId;

        Harness(ClientRuntime runtime) {
            this.runtime = runtime;
            output = mc.gameDirectory.toPath().resolve("menuworks-smoke")
                    .resolve(scenario.replaceAll("[^a-zA-Z0-9_-]", "_"));
            report.put("scenario", scenario);
            report.put("startedUtc", Instant.now().toString());
            report.put("execution", "Real NeoForge development client on hosted Xvfb/Mesa");
            report.put("checks", checks);
            report.put("viewportMatrix", matrix);
            report.put("screenshots", screenshots);
            report.put("processId", ProcessHandle.current().pid());
            report.put("limitations", List.of("Original Miku GIF and current installed pack are not this fixture.",
                    "Realms service login, actual world creation/join, external URL opening, and full-pack compatibility are not exercised.",
                    "Loading frame hooks cover Minecraft resource overlays; bootstrap is separately captured outside the client.",
                    "Heap and texture-step observations are not a controlled performance benchmark."));
            report.put("persistenceScope", scenario.equals("restart")
                    ? "A new client JVM verifies the separate title and loading layouts saved by the previous normal scenario."
                    : "Normal checks both phase saves and independent disk reloads; restart checks both phases in a separate JVM.");
            phase = scenario.equals("normal") ? Phase.WAIT_TITLE
                    : scenario.equals("restart") ? Phase.RESTART_WAIT
                    : isLoadingFailureScenario() ? Phase.LOADING_ERROR_WAIT : Phase.ERROR_WAIT;
        }

        void tick() {
            if (phase == Phase.DONE) return;
            try {
                require(Set.of("normal", "restart", "missing", "corrupt", "slow", "bad-layout",
                        "loading-missing", "loading-corrupt", "loading-bad-layout").contains(scenario), "Unknown smoke scenario");
                ticks++;
                sample();
                if (System.nanoTime() - started > TimeUnit.SECONDS.toNanos(150)) {
                    throw new IllegalStateException("Client smoke timed out in " + phase + ": " + runtime.status());
                }
                if (mc.screen instanceof TitleScreen) {
                    vanillaObserved = true;
                    if (mc.getOverlay() == null) visibleVanillaObserved = true;
                }
                if (mc.screen instanceof WorksTitleScreen) customObserved = true;
                if (slowStartedNanos != 0 && slowEndedNanos == 0) slowWorkerTicks++;
                switch (phase) {
                    case WAIT_TITLE -> waitTitle();
                    case SINGLEPLAYER -> nativeDestination("singleplayer", Set.of("SelectWorldScreen", "CreateWorldScreen"), Phase.MULTIPLAYER);
                    case MULTIPLAYER -> multiplayer();
                    case MODS -> nativeDestination("mods", Set.of("ModListScreen"), Phase.OPTIONS);
                    case OPTIONS -> nativeDestination("options", Set.of("OptionsScreen"), Phase.LANGUAGE);
                    case LANGUAGE -> nativeDestination("language", Set.of("LanguageSelectScreen"), Phase.ACCESSIBILITY);
                    case ACCESSIBILITY -> nativeDestination("accessibility", Set.of("AccessibilityOptionsScreen"), Phase.URL_CONFIRMATION);
                    case URL_CONFIRMATION -> urlConfirmation();
                    case MATRIX_REQUEST -> requestMatrix();
                    case MATRIX_SETTLE -> settleMatrix();
                    case FULLSCREEN_ENTER -> fullscreenEnter();
                    case FULLSCREEN_WAIT -> fullscreenWait();
                    case FULLSCREEN_EXIT -> fullscreenExit();
                    case FULLSCREEN_RETURN -> fullscreenReturn();
                    case EDITOR_OPEN -> editorOpen();
                    case EDITOR_FROM_VANILLA -> editorFromVanilla();
                    case EDITOR_SELECT -> editorSelect();
                    case EDITOR_MOVE -> editorMove();
                    case EDITOR_ROTATE -> editorRotate();
                    case EDITOR_RESIZE -> editorResize();
                    case EDITOR_UNDO -> editorUndo();
                    case EDITOR_PREVIEW -> editorPreview();
                    case EDITOR_SAVE -> editorSave();
                    case PERSISTENCE -> persistence();
                    case LOADING_EDITOR_OPEN -> loadingEditorOpen();
                    case LOADING_EDITOR_SELECT -> loadingEditorSelect();
                    case LOADING_EDITOR_MOVE -> loadingEditorMove();
                    case LOADING_EDITOR_ROTATE -> loadingEditorRotate();
                    case LOADING_EDITOR_RESIZE -> loadingEditorResize();
                    case LOADING_EDITOR_SAVE -> loadingEditorSave();
                    case LOADING_PERSISTENCE -> loadingPersistence();
                    case RESOURCE_RELOAD -> resourceReload();
                    case RESOURCE_RELOAD_WAIT -> resourceReloadWait();
                    case RESOURCE_RELOAD_OPTIONS -> resourceReloadOptions();
                    case RESOURCE_RELOAD_RETURN -> resourceReloadReturn();
                    case LOADING_ERROR_WAIT -> loadingErrorWait();
                    case LOADING_ERROR_OPTIONS -> loadingErrorOptions();
                    case LOADING_ERROR_RETURN -> loadingErrorReturn();
                    case RESTART_WAIT -> restartWait();
                    case ERROR_WAIT -> errorWait();
                    case ERROR_OPTIONS -> errorOptions();
                    case ERROR_RETURN -> errorReturn();
                    case FINISH -> finish();
                    case DONE -> { }
                }
            } catch (Throwable failure) {
                fail(failure);
            }
        }

        private void sample() {
            Runtime vm = Runtime.getRuntime();
            peakHeapBytes = Math.max(peakHeapBytes, vm.totalMemory() - vm.freeMemory());
            peakDecodedBytes = Math.max(peakDecodedBytes, runtime.loader.retainedBytes());
            SceneTextures textures = runtime.textures();
            if (textures != null) {
                peakNativePixelBytes = Math.max(peakNativePixelBytes, textures.nativePixelBytes());
                maxTextureStepNanos = Math.max(maxTextureStepNanos, textures.maxStepNanos());
                int uploaded = textures.uploadedFrame("builtin:orbit.gif");
                if (uploaded >= 0) uploadedAnimationFrames.add(uploaded);
            }
        }

        private void waitTitle() throws IOException {
            require(!runtime.hasFailed(), "Normal cold start failed: " + runtime.status());
            if (mc.getOverlay() != null || !(mc.screen instanceof WorksTitleScreen title)) return;
            if (firstReadyMillis < 0) {
                LoadingSmoke.assertCold(false);
                check("loading-cold-resource-overlay", "PASS", "Real cold native overlay and custom scene rendered; frame-hook screenshots and actual progress samples were captured before title ticks");
                firstReadyMillis = elapsedMillis();
                firstReadyTick = ticks;
                fixtureId = title.layout.elements.stream()
                        .filter(e -> e.kind == Kind.IMAGE && e.anchor == Anchor.BOTTOM_RIGHT && e.asset.equals("builtin:orbit.gif"))
                        .map(e -> e.id).findFirst().orElseThrow(() -> new IllegalStateException("Rights-cleared bottom-right fixture missing"));
                originalFixture = title.layout.element(fixtureId).copy();
                check("cold-start", "PASS", "A real usable WorksTitleScreen reached without loading a world");
            }
            if (ticks - firstReadyTick < 4) return;
            screenshot("01-cold-title");
            WorksTitleScreen.ElementButton target = titleButton("singleplayer");
            require(target.active, "Singleplayer must be available");
            title.setFocused(null);
            for (int i = 0; title.getFocused() != target && i < title.children().size() + 2; i++) {
                title.keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
            }
            require(title.getFocused() == target, "Tab could not reach Singleplayer");
            require(title.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0), "Enter was not handled by the focused title button");
            check("title-keyboard", "PASS", "Tab focus reached Singleplayer and Enter invoked its native callback");
            enter(Phase.SINGLEPLAYER);
        }

        private void nativeDestination(String action, Set<String> expected, Phase next) throws IOException {
            if (!settled(4)) return;
            require(mc.screen != null && expected.contains(mc.screen.getClass().getSimpleName()),
                    action + " opened " + screenName() + " instead of " + expected);
            check("button-" + action, "PASS", screenName());
            if (action.equals("options")) screenshot("02-native-options");
            runtime.returnToTitle();
            if (next == Phase.MULTIPLAYER) {
                enter(next);
            } else if (next == Phase.OPTIONS) {
                WorksTitleScreen title = title();
                WorksTitleScreen.ElementButton target = titleButton("options");
                title.setFocused(null);
                for (int i = 0; title.getFocused() != target && i < title.children().size() + 2; i++) {
                    pressKey(title, GLFW.GLFW_KEY_TAB, 0);
                }
                require(title.getFocused() == target, "Tab could not reach Options");
                require(pressKey(title, GLFW.GLFW_KEY_SPACE, 0), "Space did not activate the focused Options button");
                check("title-space-keyboard", "PASS", "Tab reached Options and Space invoked its native callback");
                enter(next);
            } else if (next == Phase.LANGUAGE) {
                clickLabel(title(), "Language");
                enter(next);
            } else if (next == Phase.ACCESSIBILITY) {
                clickLabel(title(), "Access");
                enter(next);
            } else enter(next);
        }

        private void multiplayer() {
            if (!settled(3)) return;
            WorksTitleScreen.ElementButton multiplayer = titleButton("multiplayer");
            if (!multiplayer.active) {
                check("button-multiplayer", "ACCOUNT_DISABLED", "Native account eligibility kept Multiplayer disabled; not bypassed");
            } else {
                clickTitle("multiplayer");
                require(mc.screen != null && Set.of("SafetyScreen", "JoinMultiplayerScreen").contains(mc.screen.getClass().getSimpleName()),
                        "Multiplayer did not open its native safety/server-list screen: " + screenName());
                check("button-multiplayer", "PASS", screenName() + "; no server was joined");
                runtime.returnToTitle();
            }
            clickTitle("mods");
            enter(Phase.MODS);
        }

        private void urlConfirmation() {
            if (!settled(3)) return;
            Screen parent = title();
            new MenuActions(mc, parent.width, parent.height).invoke("url:https://example.invalid/menuworks-ci", parent);
            require(mc.screen != null && mc.screen.getClass().getSimpleName().equals("ConfirmLinkScreen"),
                    "URL action must open the native link confirmation");
            check("url-confirmation", "PASS", "Native confirmation opened; never accepted and no external URL opened");
            runtime.returnToTitle();
            enter(Phase.MATRIX_REQUEST);
        }

        private void requestMatrix() {
            if (!settled(2)) return;
            if (matrixIndex == windows.length * 4) { enter(Phase.FULLSCREEN_ENTER); return; }
            if (mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
            int[] size = windows[matrixIndex / 4];
            int scale = matrixIndex % 4 + 1;
            mc.options.guiScale().set(scale);
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), size[0], size[1]);
            mc.resizeDisplay();
            enter(Phase.MATRIX_SETTLE);
        }

        private void settleMatrix() throws IOException {
            if (!settled(6)) return;
            int[] requested = windows[matrixIndex / 4];
            int[] actual = windowSize();
            if (actual[0] != requested[0] || actual[1] != requested[1]) {
                require(!settled(60), "Window resize did not settle: " + Arrays.toString(actual));
                return;
            }
            Map<String, Object> row = verifyFixture("windowed");
            row.put("requestedWindowWidth", requested[0]);
            row.put("requestedWindowHeight", requested[1]);
            row.put("requestedGuiScale", matrixIndex % 4 + 1);
            matrix.add(row);
            if (matrixIndex % 4 == 1) screenshot("viewport-" + requested[0] + "x" + requested[1]);
            matrixIndex++;
            enter(Phase.MATRIX_REQUEST);
        }

        private void fullscreenEnter() {
            if (!settled(2)) return;
            require(!mc.getWindow().isFullscreen(), "Expected windowed start for fullscreen round trip");
            mc.options.guiScale().set(2);
            mc.getWindow().toggleFullScreen();
            enter(Phase.FULLSCREEN_WAIT);
        }

        private void fullscreenWait() throws IOException {
            if (!settled(10)) return;
            require(mc.getWindow().isFullscreen(), "Fullscreen flag did not enable");
            require(GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) != 0, "Window was not attached to a fullscreen monitor");
            matrix.add(verifyFixture("fullscreen"));
            screenshot("fullscreen");
            enter(Phase.FULLSCREEN_EXIT);
        }

        private void fullscreenExit() {
            if (!settled(2)) return;
            mc.getWindow().toggleFullScreen();
            enter(Phase.FULLSCREEN_RETURN);
        }

        private void fullscreenReturn() throws IOException {
            if (!settled(10)) return;
            require(!mc.getWindow().isFullscreen(), "Fullscreen flag did not clear");
            require(GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) == 0, "Window did not return to windowed mode");
            Map<String, Object> row = verifyFixture("windowed-round-trip");
            matrix.add(row);
            Element actual = runtime.layout().element(fixtureId);
            sameTransform(originalFixture, actual, "Viewport changes must never rewrite stored placement");
            check("viewport-round-trips", "PASS", "16 window/aspect/requested-GUI-scale combinations plus native fullscreen round trip");
            screenshot("windowed-after-fullscreen");
            enter(Phase.EDITOR_OPEN);
        }

        private Map<String, Object> verifyFixture(String mode) {
            WorksTitleScreen title = title();
            require(title.width == mc.getWindow().getGuiScaledWidth()
                            && title.height == mc.getWindow().getGuiScaledHeight(),
                    "Title viewport did not update to the window's actual GUI dimensions");
            Element element = title.layout.element(fixtureId);
            require(element != null, "Fixture disappeared");
            Resolved resolved = title.positions.get(fixtureId);
            require(resolved != null && resolved.visible(), "Bottom-right fixture was hidden");
            double right = title.width - resolved.bounds().right();
            double bottom = title.height - resolved.bounds().bottom();
            double scale = LayoutGeometry.scale(title.width, title.height);
            close(right / scale, Math.max(LayoutGeometry.SAFE_INSET, -element.x), 0.0001, "Right anchored margin drifted");
            close(bottom / scale, Math.max(LayoutGeometry.SAFE_INSET, -element.y), 0.0001, "Bottom anchored margin drifted");
            close(resolved.width() / resolved.height(), element.width / element.height, 0.0001, "Fixture aspect ratio changed");
            require(resolved.bounds().x() >= -0.0001 && resolved.bounds().y() >= -0.0001
                    && resolved.bounds().right() <= title.width + 0.0001
                    && resolved.bounds().bottom() <= title.height + 0.0001, "Fixture clipped the viewport");
            for (Element button : title.layout.elements) if (button.kind == Kind.BUTTON && button.visible) {
                require(!resolved.bounds().intersects(title.positions.get(button.id).bounds()), "Fixture overlaps " + button.id);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("mode", mode);
            row.put("windowWidth", windowSize()[0]);
            row.put("windowHeight", windowSize()[1]);
            row.put("framebufferWidth", mc.getWindow().getWidth());
            row.put("framebufferHeight", mc.getWindow().getHeight());
            row.put("guiWidth", title.width);
            row.put("guiHeight", title.height);
            row.put("rightDesignMargin", right / scale);
            row.put("bottomDesignMargin", bottom / scale);
            row.put("aspect", resolved.width() / resolved.height());
            row.put("bounds", resolved.bounds());
            row.put("chrome", verifyChrome(title));
            row.put("status", "PASS");
            return row;
        }

        private Map<String, String> verifyChrome(WorksTitleScreen title) {
            Map<String, String> result = new LinkedHashMap<>();
            assertChrome(title, "Edit");
            assertChrome(title, "Vanilla");
            assertChrome(title, "Language");
            assertChrome(title, "Access");
            result.put("Edit", "PASS");
            result.put("Vanilla", "PASS");
            result.put("Language", "PASS");
            result.put("Access", "PASS");
            return result;
        }

        private static void assertChrome(WorksTitleScreen title, String label) {
            AbstractWidget target = null;
            for (var child : title.children()) if (child instanceof AbstractWidget widget
                    && widget.getMessage().getString().equals(label)) { target = widget; break; }
            require(target != null && target.visible && target.active, "Title chrome is missing or disabled: " + label);
            require(target.getX() >= 0 && target.getY() >= 0
                            && target.getX() + target.getWidth() <= title.width
                            && target.getY() + target.getHeight() <= title.height,
                    "Title chrome clipped at this viewport: " + label);
            double x = target.getX() + target.getWidth() / 2.0;
            double y = target.getY() + target.getHeight() / 2.0;
            require(target.isMouseOver(x, y), "Title chrome's own hit target failed: " + label);
            Object first = null;
            for (var child : title.children()) if (child.isMouseOver(x, y)) { first = child; break; }
            require(first == target, "Another child intercepts the title chrome hit target: " + label);
        }

        private void editorOpen() {
            if (!settled(3)) return;
            require(pressKey(title(), GLFW.GLFW_KEY_F6, 0), "F6 was not handled");
            require(mc.screen instanceof VanillaFallbackScreen, "F6 did not open the vanilla recovery title");
            check("vanilla-recovery-key", "PASS", "F6 used the real key-event path and opened vanilla");
            enter(Phase.EDITOR_FROM_VANILLA);
        }

        private void editorFromVanilla() {
            if (!settled(4)) return;
            require(mc.screen instanceof VanillaFallbackScreen, "Vanilla recovery title did not remain in place");
            require(pressKey(mc.screen, GLFW.GLFW_KEY_F8, 0), "Registered F8 key event was not handled");
            require(mc.screen instanceof EditorScreen, "Registered F8 handler did not open the editor from vanilla");
            check("vanilla-editor-key", "PASS", "F8 through the registered NeoForge key event opened the editor from vanilla");
            enter(Phase.EDITOR_SELECT);
        }

        private void editorSelect() throws IOException {
            if (!settled(5)) return;
            EditorScreen editor = editor();
            Resolved resolved = editor.positions().get(fixtureId);
            double[] point = editor.screenPoint(resolved.centerX(), resolved.centerY());
            click(editor, point);
            require(fixtureId.equals(editor.selectedId()), "Canvas click did not select the animated fixture");
            double originalX = editor.draft().element(fixtureId).x;
            editor.keyPressed(GLFW.GLFW_KEY_LEFT, 0, 0);
            close(editor.draft().element(fixtureId).x, originalX - 1, 0.0001, "Arrow-key nudge failed");
            editor.keyPressed(GLFW.GLFW_KEY_Z, 0, GLFW.GLFW_MOD_CONTROL);
            close(editor.draft().element(fixtureId).x, originalX, 0.0001, "Keyboard undo did not restore the nudge");
            Element beforeKeyboardResize = editor.draft().element(fixtureId).copy();
            editor.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, GLFW.GLFW_MOD_ALT); require(editor.draft().element(fixtureId).width > beforeKeyboardResize.width, "Alt+Right did not resize");
            editor.keyPressed(GLFW.GLFW_KEY_Z, 0, GLFW.GLFW_MOD_CONTROL); sameTransform(beforeKeyboardResize, editor.draft().element(fixtureId), "Undo failed after keyboard resize");
            int shrinks = (int) Math.ceil((beforeKeyboardResize.width - 4) / 10) + 1;
            for (int i = 0; i < shrinks; i++) editor.keyPressed(GLFW.GLFW_KEY_LEFT, 0, GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SHIFT);
            LayoutIO.validate(editor.draft());
            require(editor.draft().element(fixtureId).width >= 4 && editor.draft().element(fixtureId).height >= 4, "Keyboard resize passed the valid minimum");
            for (int i = 0; i < shrinks; i++) editor.keyPressed(GLFW.GLFW_KEY_Z, 0, GLFW.GLFW_MOD_CONTROL);
            sameTransform(beforeKeyboardResize, editor.draft().element(fixtureId), "Undo failed after minimum-size clamp");
            check("editor-keyboard-resize", "PASS", "Alt+arrow resize, minimum-size clamp, validation and undo passed through actual key handlers");
            check("editor-keyboard", "PASS", "F8 opened editor; arrow nudge and Ctrl+Z changed/restored placement");
            enter(Phase.EDITOR_MOVE);
        }

        private void editorMove() throws IOException {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            screenshot("editor-selected");
            Resolved resolved = editor.positions().get(fixtureId);
            double scale = LayoutGeometry.scale(editor.width, editor.height);
            double[] start = editor.screenPoint(resolved.centerX(), resolved.centerY());
            double[] end = editor.screenPoint(resolved.centerX() - 20 * scale, resolved.centerY() - 12 * scale);
            drag(editor, start, end);
            movedFixture = editor.draft().element(fixtureId).copy();
            require(Math.abs(movedFixture.x - originalFixture.x) > 1 && Math.abs(movedFixture.y - originalFixture.y) > 1,
                    "Editor drag did not change both anchored offsets");
            check("editor-move", "PASS", "Pointer drag changed anchored offsets");
            enter(Phase.EDITOR_ROTATE);
        }

        private void editorRotate() {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            Resolved resolved = editor.positions().get(fixtureId);
            double radius = Math.min(resolved.width(), resolved.height()) * 0.25;
            double[] start = editor.screenPoint(resolved.centerX() + radius, resolved.centerY());
            double[] end = editor.screenPoint(resolved.centerX() + radius * Math.sqrt(0.5),
                    resolved.centerY() + radius * Math.sqrt(0.5));
            editor.keyPressed(GLFW.GLFW_KEY_R, 0, 0);
            drag(editor, start, end);
            editor.keyPressed(GLFW.GLFW_KEY_R, 0, 0);
            rotatedFixture = editor.draft().element(fixtureId).copy();
            require(Math.abs(rotatedFixture.rotation - movedFixture.rotation) > 10, "R tool plus pointer drag did not rotate");
            check("editor-rotate", "PASS", "R toggled rotate tool and a pointer gesture changed rotation");
            enter(Phase.EDITOR_RESIZE);
        }

        private void editorResize() throws IOException {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            beforeResize = editor.draft().element(fixtureId).copy();
            Resolved resolved = editor.positions().get(fixtureId);
            double[] center = editor.screenPoint(resolved.centerX(), resolved.centerY());
            double[] handle = editor.handlePoint(2);
            double[] end = {center[0] + (handle[0] - center[0]) * 1.2, center[1] + (handle[1] - center[1]) * 1.2};
            drag(editor, handle, end);
            Element resized = editor.draft().element(fixtureId);
            require(resized.width > beforeResize.width * 1.05 && resized.height > beforeResize.height * 1.05,
                    "Dragging the rotated resize handle did not grow the element");
            close(resized.width / resized.height, beforeResize.width / beforeResize.height, 0.0001, "Resize broke ratio lock");
            check("editor-resize", "PASS", "Actual rotated corner handle grew the element while retaining its shape");
            enter(Phase.EDITOR_UNDO);
        }

        private void editorUndo() throws IOException {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            screenshot("editor-resized");
            editor.keyPressed(GLFW.GLFW_KEY_Z, 0, GLFW.GLFW_MOD_CONTROL);
            sameTransform(beforeResize, editor.draft().element(fixtureId), "Undo failed to restore the pre-resize transform");
            check("editor-undo", "PASS", "Ctrl+Z restored position, rotation and dimensions before resizing");
            clickLabel(editor, "Preview");
            require(editor.preview(), "Preview button did not enter preview");
            enter(Phase.EDITOR_PREVIEW);
        }

        private void editorPreview() throws IOException {
            if (!settled(4)) return;
            EditorScreen editor = editor();
            require(editor.preview(), "Preview unexpectedly exited");
            Element action = editor.draft().elements.stream().filter(e -> e.action.equals("singleplayer")).findFirst().orElseThrow();
            Resolved resolved = editor.positions().get(action.id);
            click(editor, editor.screenPoint(resolved.centerX(), resolved.centerY()));
            require(mc.screen == editor && editor.preview(), "Preview click executed a title action");
            screenshot("editor-preview");
            editor.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            require(!editor.preview(), "Escape did not return from preview");
            check("editor-preview", "PASS", "Preview hid editing controls, did not execute gameplay actions, and Escape returned");
            enter(Phase.EDITOR_SAVE);
        }

        private void editorSave() {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            if (!editor.assetsReady()) return;
            expectedSaved = editor.draft().copy();
            clickLabel(editor, "Save");
            enter(Phase.PERSISTENCE);
        }

        private void persistence() throws IOException {
            if (!settled(5) || !(mc.screen instanceof WorksTitleScreen)) return;
            if (reloaded == null) {
                reloaded = runtime.background(runtime.io::load);
                return;
            }
            if (!reloaded.isDone()) return;
            LayoutIO.LoadResult loaded = reloaded.join();
            require(loaded.valid(), "Saved layout did not independently reload as valid");
            require(LayoutIO.toJson(loaded.layout()).equals(LayoutIO.toJson(expectedSaved)), "Saved layout differs from editor draft");
            require(LayoutIO.toJson(runtime.layout()).equals(LayoutIO.toJson(expectedSaved)), "Runtime did not apply saved editor layout");
            verifyFixture("edited-title");
            check("editor-persistence", "PASS", "UI Save applied the draft and an independent filesystem reload returned identical layout JSON");
            Files.createDirectories(output);
            String savedHash = sha256(LayoutIO.toJson(expectedSaved));
            Files.writeString(output.resolve("expected-layout.sha256"), savedHash + "\n", StandardCharsets.US_ASCII);
            report.put("savedCanonicalLayoutSha256", savedHash);
            screenshot("edited-title");
            titleFileHashBeforeLoading = sha256(Files.readString(runtime.io.currentPath(), StandardCharsets.UTF_8));
            enter(Phase.LOADING_EDITOR_OPEN);
        }

        private void loadingEditorOpen() {
            if (!settled(3)) return;
            runtime.openLoadingEditor();
            require(mc.screen instanceof EditorScreen, "Loading editor did not open");
            require(editor().draft().phase == dev.anya.themenuworks.layout.Phase.RESOURCE_LOAD,
                    "Loading editor opened a title-phase draft");
            require(LayoutIO.toJson(runtime.layout()).equals(LayoutIO.toJson(expectedSaved)),
                    "Opening the loading editor changed the title layout");
            enter(Phase.LOADING_EDITOR_SELECT);
        }

        private void loadingEditorSelect() {
            if (!settled(4)) return;
            EditorScreen editor = editor();
            if (!editor.assetsReady()) return;
            loadingOriginal = editor.draft().element("loading_orbit");
            require(loadingOriginal != null && loadingOriginal.asset.equals("builtin:orbit.gif"),
                    "Original loading animation fixture is missing");
            loadingOriginal = loadingOriginal.copy();
            Resolved resolved = editor.positions().get("loading_orbit");
            require(resolved != null && resolved.visible(), "Loading fixture is not visible in the editor");
            click(editor, editor.screenPoint(resolved.centerX(), resolved.centerY()));
            require("loading_orbit".equals(editor.selectedId()), "Pointer selection did not select the loading fixture");
            check("loading-editor-selection", "PASS", "Shared editor opened RESOURCE_LOAD and selected loading_orbit through its canvas hit target");
            enter(Phase.LOADING_EDITOR_MOVE);
        }

        private void loadingEditorMove() throws IOException {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            screenshot("loading-editor-selected");
            Resolved resolved = editor.positions().get("loading_orbit");
            double scale = LayoutGeometry.scale(editor.width, editor.height);
            drag(editor, editor.screenPoint(resolved.centerX(), resolved.centerY()),
                    editor.screenPoint(resolved.centerX() - 24 * scale, resolved.centerY() - 16 * scale));
            loadingMoved = editor.draft().element("loading_orbit").copy();
            require(Math.abs(loadingMoved.x - loadingOriginal.x) > 1
                            && Math.abs(loadingMoved.y - loadingOriginal.y) > 1,
                    "Dragging the loading fixture did not change both anchored offsets");
            check("loading-editor-move", "PASS", "Canvas drag changed loading-scene anchored offsets");
            enter(Phase.LOADING_EDITOR_ROTATE);
        }

        private void loadingEditorRotate() {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            Resolved resolved = editor.positions().get("loading_orbit");
            double radius = Math.min(resolved.width(), resolved.height()) * 0.25;
            require(editor.keyPressed(GLFW.GLFW_KEY_R, 0, 0), "Loading editor did not handle R");
            drag(editor, editor.screenPoint(resolved.centerX() + radius, resolved.centerY()),
                    editor.screenPoint(resolved.centerX() + radius * Math.sqrt(0.5),
                            resolved.centerY() + radius * Math.sqrt(0.5)));
            editor.keyPressed(GLFW.GLFW_KEY_R, 0, 0);
            loadingRotated = editor.draft().element("loading_orbit").copy();
            require(Math.abs(loadingRotated.rotation - loadingMoved.rotation) > 10,
                    "R and pointer gesture did not rotate the loading fixture");
            check("loading-editor-rotate", "PASS", "R tool and actual pointer drag rotated the loading fixture");
            enter(Phase.LOADING_EDITOR_RESIZE);
        }

        private void loadingEditorResize() throws IOException {
            if (!settled(3)) return;
            EditorScreen editor = editor();
            Resolved resolved = editor.positions().get("loading_orbit");
            double[] center = editor.screenPoint(resolved.centerX(), resolved.centerY());
            double[] handle = editor.handlePoint(2);
            drag(editor, handle, new double[]{center[0] + (handle[0] - center[0]) * 1.2,
                    center[1] + (handle[1] - center[1]) * 1.2});
            Element resized = editor.draft().element("loading_orbit");
            require(resized.width > loadingRotated.width * 1.05 && resized.height > loadingRotated.height * 1.05,
                    "Rotated loading resize handle did not grow the fixture");
            close(resized.width / resized.height, loadingRotated.width / loadingRotated.height,
                    0.0001, "Loading fixture resize broke its shape");
            LayoutIO.validate(editor.draft());
            check("loading-editor-resize", "PASS", "Actual rotated resize handle enlarged the fixture with its aspect ratio intact");
            enter(Phase.LOADING_EDITOR_SAVE);
        }

        private void loadingEditorSave() throws IOException {
            if (!settled(4)) return;
            EditorScreen editor = editor();
            if (!editor.assetsReady()) return;
            screenshot("loading-editor-edited");
            expectedLoadingSaved = editor.draft().copy();
            require(expectedLoadingSaved.phase == dev.anya.themenuworks.layout.Phase.RESOURCE_LOAD,
                    "Edited loading draft lost its phase");
            clickLabel(editor, "Save");
            enter(Phase.LOADING_PERSISTENCE);
        }

        private void loadingPersistence() throws IOException {
            if (!settled(5) || mc.getOverlay() != null || !(mc.screen instanceof WorksTitleScreen)) return;
            if (phasePersistence == null) {
                phasePersistence = runtime.background(() -> {
                    try {
                        return new PhasePersistenceEvidence(runtime.io.load(), runtime.loadingScenes.io.load(),
                                sha256(Files.readString(runtime.io.currentPath(), StandardCharsets.UTF_8)));
                    } catch (IOException failure) { throw new java.util.concurrent.CompletionException(failure); }
                });
                return;
            }
            if (!phasePersistence.isDone()) return;
            PhasePersistenceEvidence evidence = phasePersistence.join();
            require(evidence.title.valid() && evidence.title.layout().phase == dev.anya.themenuworks.layout.Phase.TITLE,
                    "Loading Save damaged the title layout file");
            require(evidence.loading.valid() && !evidence.loading.recovered()
                            && evidence.loading.layout().phase == dev.anya.themenuworks.layout.Phase.RESOURCE_LOAD,
                    "Loading Save did not independently reload as the current RESOURCE_LOAD layout");
            require(runtime.loadingScenes.io.currentPath().getFileName().toString().equals("loading-layout.json"),
                    "Loading Save did not use its separate phase filename");
            require(!runtime.io.currentPath().equals(runtime.loadingScenes.io.currentPath()),
                    "Title and loading phase share a persistence path");
            require(titleFileHashBeforeLoading.equals(evidence.titleFileHash),
                    "Loading editor changed the title JSON file bytes");
            require(LayoutIO.toJson(evidence.title.layout()).equals(LayoutIO.toJson(expectedSaved))
                            && LayoutIO.toJson(runtime.layout()).equals(LayoutIO.toJson(expectedSaved)),
                    "Loading editor changed the saved or active title layout");
            require(LayoutIO.toJson(evidence.loading.layout()).equals(LayoutIO.toJson(expectedLoadingSaved))
                            && LayoutIO.toJson(runtime.loadingScenes.layout()).equals(LayoutIO.toJson(expectedLoadingSaved)),
                    "Saved loading layout differs from its editor draft or applied runtime layout");
            String loadingHash = sha256(LayoutIO.toJson(expectedLoadingSaved));
            Files.writeString(output.resolve("expected-loading-layout.sha256"), loadingHash + "\n", StandardCharsets.US_ASCII);
            report.put("savedCanonicalLoadingLayoutSha256", loadingHash);
            report.put("titleFileSha256BeforeAndAfterLoadingSave", titleFileHashBeforeLoading);
            check("loading-editor-persistence", "PASS", "Loading Save persisted and applied the RESOURCE_LOAD draft through its independent LayoutIO");
            check("phase-file-isolation", "PASS", "loading-layout.json reloaded identically; title layout.json retained identical file bytes and runtime JSON");
            enter(Phase.RESOURCE_RELOAD);
        }

        private record PhasePersistenceEvidence(LayoutIO.LoadResult title, LayoutIO.LoadResult loading, String titleFileHash) { }

        private void resourceReload() {
            if (!settled(3)) return;
            require(mc.getOverlay() == null && mc.screen instanceof WorksTitleScreen,
                    "Resource reload must begin from the real title without another overlay");
            sessionBeforeReload = LoadingSmoke.lastSessionId();
            report.put("resourceReloadRequestedAtMillis", elapsedMillis());
            resourceReload = mc.reloadResourcePacks();
            require(resourceReload != null, "Minecraft returned no resource-reload completion future");
            enter(Phase.RESOURCE_RELOAD_WAIT);
        }

        private void resourceReloadWait() throws IOException {
            if (!settled(4) || !resourceReload.isDone() || mc.getOverlay() != null) return;
            resourceReload.join();
            LoadingSmoke.assertReloadAfter(sessionBeforeReload);
            require(!runtime.hasFailed(), "Title failed after resource reload: " + runtime.status());
            require(mc.screen instanceof WorksTitleScreen, "Resource reload did not return to the usable title");
            require(LayoutIO.toJson(runtime.layout()).equals(LayoutIO.toJson(expectedSaved))
                            && LayoutIO.toJson(runtime.loadingScenes.layout()).equals(LayoutIO.toJson(expectedLoadingSaved)),
                    "Real resource reload changed either saved scene");
            check("real-resource-reload", "PASS", "Minecraft.reloadResourcePacks future completed normally, its native overlay closed, and a new custom loading session was captured");
            screenshot("loading-reload-returned-title");
            clickTitle("options");
            enter(Phase.RESOURCE_RELOAD_OPTIONS);
        }

        private void resourceReloadOptions() {
            if (!settled(4)) return;
            require(mc.screen != null && mc.screen.getClass().getSimpleName().equals("OptionsScreen"),
                    "Title Options callback failed after actual resource reload");
            check("post-reload-title-options", "PASS", "Native OptionsScreen opened after the real loading completion callback");
            runtime.returnToTitle();
            enter(Phase.RESOURCE_RELOAD_RETURN);
        }

        private void resourceReloadReturn() {
            if (!settled(4)) return;
            require(mc.screen instanceof WorksTitleScreen && titleButton("singleplayer").active
                            && titleButton("options").active && titleButton("quit").active,
                    "Required title actions are unavailable after resource reload");
            enter(Phase.FINISH);
        }

        private void restartWait() throws IOException {
            require(!runtime.hasFailed(), "Restarted client failed to load the saved layout: " + runtime.status());
            if (mc.getOverlay() != null || !(mc.screen instanceof WorksTitleScreen title)) return;
            if (firstReadyMillis < 0) {
                LoadingSmoke.assertCold(false);
                firstReadyMillis = elapsedMillis();
                firstReadyTick = ticks;
                fixtureId = title.layout.elements.stream().filter(e -> e.kind == Kind.IMAGE
                                && e.anchor == Anchor.BOTTOM_RIGHT && e.asset.equals("builtin:orbit.gif"))
                        .map(e -> e.id).findFirst().orElseThrow(() -> new IllegalStateException("Saved animated fixture missing after restart"));
                Path normalOutput = output.getParent().resolve("normal");
                restartEvidence = runtime.background(() -> {
                    try {
                        String expectedHash = Files.readString(normalOutput.resolve("expected-layout.sha256"), StandardCharsets.US_ASCII).trim();
                        String expectedLoadingHash = Files.readString(normalOutput.resolve("expected-loading-layout.sha256"), StandardCharsets.US_ASCII).trim();
                        var previous = JsonParser.parseString(Files.readString(normalOutput.resolve("result.json"), StandardCharsets.UTF_8)).getAsJsonObject();
                        require(previous.get("status").getAsString().equals("PASS"), "Prior normal scenario did not pass");
                        return new RestartEvidence(expectedHash, expectedLoadingHash, previous.get("processId").getAsLong(),
                                runtime.io.load(), runtime.loadingScenes.io.load());
                    } catch (IOException failure) { throw new java.util.concurrent.CompletionException(failure); }
                });
            }
            if (ticks - firstReadyTick < 4 || !restartEvidence.isDone()) return;
            RestartEvidence evidence = restartEvidence.join();
            require(evidence.expectedHash.matches("[0-9a-f]{64}"), "Prior saved-layout SHA-256 is malformed");
            require(evidence.expectedLoadingHash.matches("[0-9a-f]{64}"), "Prior saved loading-layout SHA-256 is malformed");
            require(evidence.previousProcessId != ProcessHandle.current().pid(), "Restart reused the previous client process");
            require(evidence.loaded.valid() && !evidence.loaded.recovered(), "Restart did not load the current saved layout directly");
            String diskHash = sha256(LayoutIO.toJson(evidence.loaded.layout()));
            String runtimeHash = sha256(LayoutIO.toJson(runtime.layout()));
            require(evidence.expectedHash.equals(diskHash) && diskHash.equals(runtimeHash), "Layout changed across the independent JVM restart");
            require(evidence.loadingLoaded.valid() && !evidence.loadingLoaded.recovered()
                            && evidence.loadingLoaded.layout().phase == dev.anya.themenuworks.layout.Phase.RESOURCE_LOAD,
                    "Restart did not load the current saved loading phase directly");
            String loadingDiskHash = sha256(LayoutIO.toJson(evidence.loadingLoaded.layout()));
            String loadingRuntimeHash = sha256(LayoutIO.toJson(runtime.loadingScenes.layout()));
            require(evidence.expectedLoadingHash.equals(loadingDiskHash) && loadingDiskHash.equals(loadingRuntimeHash),
                    "Loading layout changed across the independent JVM restart");
            verifyFixture("restarted-title");
            report.put("previousProcessId", evidence.previousProcessId);
            report.put("expectedCanonicalLayoutSha256", evidence.expectedHash);
            report.put("actualCanonicalLayoutSha256", runtimeHash);
            report.put("expectedCanonicalLoadingLayoutSha256", evidence.expectedLoadingHash);
            report.put("actualCanonicalLoadingLayoutSha256", loadingRuntimeHash);
            check("restart-cold-start", "PASS", "A separate client JVM reached the custom title using the saved layout");
            check("restart-persistence", "PASS", "Saved canonical SHA-256 matches both disk reload and runtime layout in a different JVM process");
            check("restart-loading-persistence", "PASS", "Loading phase has the same independently saved canonical SHA-256 on disk and at runtime in a new JVM");
            screenshot("restarted-saved-title");
            enter(Phase.FINISH);
        }

        private record RestartEvidence(String expectedHash, String expectedLoadingHash, long previousProcessId,
                                       LayoutIO.LoadResult loaded, LayoutIO.LoadResult loadingLoaded) { }

        private boolean isLoadingFailureScenario() {
            return Set.of("loading-missing", "loading-corrupt", "loading-bad-layout").contains(scenario);
        }

        private void loadingErrorWait() throws IOException {
            require(!runtime.hasFailed(), "A failed loading scene damaged the valid title: " + runtime.status());
            if (mc.getOverlay() != null || !(mc.screen instanceof WorksTitleScreen)) return;
            if (firstReadyMillis < 0) {
                firstReadyMillis = elapsedMillis();
                firstReadyTick = ticks;
                LoadingSmoke.assertCold(true);
                loadingFailureTitleEvidence = runtime.background(runtime.io::load);
            }
            if (ticks - firstReadyTick < 4 || !loadingFailureTitleEvidence.isDone()) return;
            require(Boolean.TRUE.equals(runtime.loadingScenes.diagnostics().get("failed")),
                    "Loading error scenario did not retain failure diagnostics");
            LayoutIO.LoadResult titleDisk = loadingFailureTitleEvidence.join();
            require(titleDisk.valid() && titleDisk.layout().phase == dev.anya.themenuworks.layout.Phase.TITLE,
                    "Loading failure corrupted title-phase disk persistence");
            require(LayoutIO.toJson(titleDisk.layout()).equals(LayoutIO.toJson(runtime.layout())),
                    "Loading failure changed the active title from its valid disk layout");
            require(titleButton("singleplayer").active && titleButton("options").active && titleButton("quit").active,
                    "Title controls are unusable after loading fallback");
            check("loading-failure-native-fallback", "PASS", "Rejected loading fixture kept native resource-overlay frames visible, captured original PNGs, and completed loading without a custom scene");
            check("loading-failure-phase-isolation", "PASS", "Title disk layout remains valid and matches the usable runtime title after loading-scene failure");
            screenshot("loading-fallback-usable-title");
            clickTitle("options");
            enter(Phase.LOADING_ERROR_OPTIONS);
        }

        private void loadingErrorOptions() {
            if (!settled(4)) return;
            require(mc.screen != null && mc.screen.getClass().getSimpleName().equals("OptionsScreen"),
                    "Title Options callback failed after native loading fallback");
            check("loading-fallback-title-options", "PASS", "Valid title opened native Options after failed loading-scene preparation");
            runtime.returnToTitle();
            enter(Phase.LOADING_ERROR_RETURN);
        }

        private void loadingErrorReturn() {
            if (!settled(4)) return;
            require(mc.screen instanceof WorksTitleScreen && titleButton("quit").active,
                    "Valid title did not return after loading fallback Options");
            enter(Phase.FINISH);
        }

        private void errorWait() throws IOException {
            require(!customObserved, "Failure scenario briefly replaced vanilla with a custom screen");
            if (!runtime.hasFailed() || mc.getOverlay() != null || !(mc.screen instanceof TitleScreen)) {
                failureTitleTick = -1;
                return;
            }
            if (failureTitleTick < 0) failureTitleTick = ticks;
            // Vanilla initially fades its logo and buttons in after the loading overlay disappears.
            // Wait for actual rendered controls, not merely a non-null screen object.
            if (ticks - failureTitleTick < 40) return;
            Button singleplayer = nativeButton("menu.singleplayer");
            require(singleplayer.active && singleplayer.visible, "Fallback Singleplayer is unavailable");
            require(nativeButton("menu.options").active && nativeButton("menu.quit").active, "Fallback controls are unusable");
            if (scenario.equals("slow")) {
                require(providerInstalled && slowStartedNanos != 0, "Injected slow ImageIO provider was not exercised");
                require(System.nanoTime() - slowStartedNanos >= TimeUnit.MILLISECONDS.toNanos(1000), "Slow failure did not exercise a real delayed decode");
                check("injected-slow-decode", "PASS", "A CI-only 1800 ms ImageIO reader hit the 1500 ms async loader deadline; vanilla stayed usable");
                report.put("slowDecodeInjection", "CI-only marker TMW-SLOW\\n; worker read deliberately delayed, not an original user asset");
                report.put("ticksWhileSlowWorkerActive", slowWorkerTicks);
            }
            check("failure-fallback", "PASS", "Vanilla TitleScreen remained visible with usable Singleplayer, Options and Quit: " + runtime.status());
            screenshot("vanilla-" + scenario);
            clickNative("menu.options");
            enter(Phase.ERROR_OPTIONS);
        }

        private void errorOptions() {
            if (!settled(4)) return;
            require(mc.screen != null && mc.screen.getClass().getSimpleName().equals("OptionsScreen"), "Vanilla fallback Options callback failed");
            check("fallback-options-action", "PASS", "Native OptionsScreen opened from failed-asset title");
            runtime.showVanilla();
            enter(Phase.ERROR_RETURN);
        }

        private void errorReturn() {
            if (!settled(4)) return;
            require(mc.screen instanceof VanillaFallbackScreen, "Fallback return did not stay vanilla");
            enter(Phase.FINISH);
        }

        private void finish() throws IOException {
            if (!settled(4)) return;
            if (scenario.equals("normal")) {
                require(matrix.size() == 18, "Viewport matrix is incomplete");
                require(uploadedAnimationFrames.size() >= 2, "Animated fixture never advanced between actual uploaded GPU frame indices");
                check("animated-upload", "PASS", "Observed distinct uploaded frame indices: " + uploadedAnimationFrames);
                check("title-chrome", "PASS", "Edit, Vanilla, Language and Access remained visible, inside bounds and reachable at every viewport");
                clickTitle("quit");
            } else if (scenario.equals("restart") || isLoadingFailureScenario()) clickTitle("quit");
            else clickNative("menu.quit");
            check("quit-action", "PASS", "Actual native Quit callback invoked after the acceptance sequence");
            report.put("status", "PASS");
            writeReport();
            phase = Phase.DONE;
            ClientRuntime.LOG.info("The Menu Works client smoke PASS: {}", scenario);
        }

        private void fail(Throwable failure) {
            report.put("failurePhase", phase.name());
            phase = Phase.DONE;
            report.put("status", "FAIL");
            report.put("failure", failure.toString());
            StringWriter trace = new StringWriter();
            failure.printStackTrace(new PrintWriter(trace));
            report.put("stackTrace", trace.toString());
            try {
                if (mc.getOverlay() == null) screenshot("failure");
                writeReport();
            } catch (Throwable writeFailure) { ClientRuntime.LOG.error("Could not write smoke failure evidence", writeFailure); }
            ClientRuntime.LOG.error("The Menu Works client smoke FAIL: {}", scenario, failure);
            System.exit(1);
        }

        private void writeReport() throws IOException {
            Files.createDirectories(output);
            LoadingSmoke.writeEvidence();
            report.put("loadingEvidence", LoadingSmoke.summary());
            report.put("finishedUtc", Instant.now().toString());
            report.put("elapsedMillisFromFirstClientTick", elapsedMillis());
            report.put("clientTicksObserved", ticks);
            report.put("firstReadyMillisFromFirstClientTick", firstReadyMillis);
            report.put("vanillaScreenObserved", vanillaObserved);
            report.put("visibleVanillaBeforeOrDuringTest", visibleVanillaObserved);
            report.put("customScreenObserved", customObserved);
            report.put("peakObservedJavaHeapBytes", peakHeapBytes);
            report.put("peakObservedDecodedFrameBytes", peakDecodedBytes);
            report.put("decodedFrameMetricScope", "Shared AssetLoader ownership across title, loading and editor sampled on client ticks; excludes decode scratch and GPU copies. Cold loading frame metrics are in loadingEvidence.");
            report.put("peakObservedNativeTexturePixelBytes", peakNativePixelBytes);
            report.put("nativePixelMetricScope", "Observed title SceneTextures native pixels; editor-native and graphics-driver allocations are not included");
            report.put("maxObservedTextureStepNanos", maxTextureStepNanos);
            report.put("distinctUploadedAnimationFrames", uploadedAnimationFrames);
            report.put("slowReaderCompleted", slowEndedNanos != 0);
            report.put("runtimeStatus", runtime.status());
            report.put("loadingRuntimeDiagnostics", runtime.loadingScenes.diagnostics());
            String json = new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n";
            Files.writeString(output.resolve("result.json"), json, StandardCharsets.UTF_8);
        }

        private void screenshot(String name) throws IOException {
            Files.createDirectories(output);
            Path destination = output.resolve(name + ".png");
            try (NativeImage pixels = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                pixels.writeToFile(destination);
            }
            screenshots.add(destination.getFileName().toString());
        }

        private void check(String name, String status, String evidence) {
            checks.add(Map.of("name", name, "status", status, "evidence", evidence));
        }
        private void enter(Phase next) { phase = next; phaseTick = ticks; }
        private boolean settled(long minimumTicks) { return ticks - phaseTick >= minimumTicks; }
        private long elapsedMillis() { return (System.nanoTime() - started) / 1_000_000; }
        private String screenName() { return mc.screen == null ? "null" : mc.screen.getClass().getSimpleName(); }
        private WorksTitleScreen title() {
            require(mc.screen instanceof WorksTitleScreen, "Expected WorksTitleScreen, got " + screenName());
            return (WorksTitleScreen) mc.screen;
        }
        private EditorScreen editor() {
            require(mc.screen instanceof EditorScreen, "Expected EditorScreen, got " + screenName());
            return (EditorScreen) mc.screen;
        }
        private WorksTitleScreen.ElementButton titleButton(String action) {
            for (var child : title().children()) if (child instanceof WorksTitleScreen.ElementButton button
                    && button.element.action.equals(action)) return button;
            throw new IllegalStateException("Title action missing: " + action);
        }
        private void clickTitle(String action) {
            WorksTitleScreen title = title();
            WorksTitleScreen.ElementButton button = titleButton(action);
            require(button.active && button.visible, "Title action is disabled: " + action);
            click(title, new double[]{button.resolved.centerX(), button.resolved.centerY()});
        }
        private Button nativeButton(String key) {
            require(mc.screen != null, "No screen for native action " + key);
            for (var child : mc.screen.children()) if (child instanceof Button button
                    && button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(key)) return button;
            throw new IllegalStateException("Native button missing: " + key);
        }
        private void clickNative(String key) {
            Button button = nativeButton(key);
            require(button.active && button.visible, "Native button disabled: " + key);
            click(mc.screen, new double[]{button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0});
        }
        private static void clickLabel(Screen screen, String label) {
            for (var child : screen.children()) if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label)) {
                click(screen, new double[]{widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0});
                return;
            }
            throw new IllegalStateException("Editor control missing: " + label);
        }
        private static void click(Screen screen, double[] point) {
            require(screen.mouseClicked(point[0], point[1], 0), "Mouse click was not handled");
            screen.mouseReleased(point[0], point[1], 0);
        }
        private static boolean pressKey(Screen screen, int key, int modifiers) {
            ScreenEvent.KeyPressed.Pre before = new ScreenEvent.KeyPressed.Pre(screen, key, 0, modifiers);
            NeoForge.EVENT_BUS.post(before);
            if (before.isCanceled() || screen.keyPressed(key, 0, modifiers)) return true;
            ScreenEvent.KeyPressed.Post after = new ScreenEvent.KeyPressed.Post(screen, key, 0, modifiers);
            NeoForge.EVENT_BUS.post(after);
            return after.isCanceled();
        }
        private static void drag(EditorScreen editor, double[] start, double[] end) {
            require(editor.mouseClicked(start[0], start[1], 0), "Drag start was not handled");
            require(editor.mouseDragged(end[0], end[1], 0, end[0] - start[0], end[1] - start[1]), "Drag was not handled");
            editor.mouseReleased(end[0], end[1], 0);
        }
        private int[] windowSize() {
            int[] width = new int[1], height = new int[1];
            GLFW.glfwGetWindowSize(mc.getWindow().getWindow(), width, height);
            return new int[]{width[0], height[0]};
        }
        private static void sameTransform(Element expected, Element actual, String message) {
            require(actual != null && expected.anchor == actual.anchor, message + " (anchor)");
            close(actual.x, expected.x, 0.0001, message + " (x)");
            close(actual.y, expected.y, 0.0001, message + " (y)");
            close(actual.width, expected.width, 0.0001, message + " (width)");
            close(actual.height, expected.height, 0.0001, message + " (height)");
            close(actual.rotation, expected.rotation, 0.0001, message + " (rotation)");
        }
    }

    private static void close(double actual, double expected, double tolerance, String explanation) {
        require(Double.isFinite(actual) && Math.abs(actual - expected) <= tolerance,
                explanation + ": expected " + expected + ", got " + actual);
    }
    private static void require(boolean condition, String explanation) {
        if (!condition) throw new IllegalStateException(explanation);
    }

    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 unavailable", impossible); }
    }

    /** Solely the marker fixture is accepted; ordinary PNG decoding is untouched. */
    public static final class SlowImageReaderSpi extends ImageReaderSpi {
        private static final byte[] MARKER = "TMW-SLOW\n".getBytes(StandardCharsets.US_ASCII);
        public SlowImageReaderSpi() {
            super("The Menu Works hosted CI", "1", new String[]{"PNG"}, new String[]{"fixture"},
                    new String[]{"image/png"}, SlowImageReader.class.getName(), new Class<?>[]{ImageInputStream.class},
                    null, false, null, null, null, null, false, null, null, null, null);
        }
        @Override public boolean canDecodeInput(Object source) throws IOException {
            if (!(source instanceof ImageInputStream input)) return false;
            long position = input.getStreamPosition();
            byte[] actual = new byte[MARKER.length];
            try {
                if (input.read(actual) != actual.length) return false;
                return Arrays.equals(MARKER, actual);
            } finally { input.seek(position); }
        }
        @Override public ImageReader createReaderInstance(Object extension) { return new SlowImageReader(this); }
        @Override public String getDescription(Locale locale) { return "Injected slow decoder for hosted Menu Works tests"; }
    }

    private static final class SlowImageReader extends ImageReader {
        SlowImageReader(ImageReaderSpi provider) { super(provider); }
        @Override public int getNumImages(boolean allowSearch) { return 1; }
        @Override public int getWidth(int imageIndex) { return 1; }
        @Override public int getHeight(int imageIndex) { return 1; }
        @Override public Iterator<ImageTypeSpecifier> getImageTypes(int imageIndex) {
            return List.of(ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_ARGB)).iterator();
        }
        @Override public IIOMetadata getStreamMetadata() { return null; }
        @Override public IIOMetadata getImageMetadata(int imageIndex) { return null; }
        @Override public BufferedImage read(int imageIndex, ImageReadParam param) throws IOException {
            slowStartedNanos = System.nanoTime();
            processImageStarted(0);
            try {
                while (System.nanoTime() - slowStartedNanos < TimeUnit.MILLISECONDS.toNanos(1800)) {
                    processImageProgress(25);
                    if (Thread.currentThread().isInterrupted() || abortRequested()) {
                        processReadAborted();
                        throw new IOException("CI slow image decode cancelled after its deadline");
                    }
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
                }
                processImageComplete();
                return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            } finally { slowEndedNanos = System.nanoTime(); }
        }
    }
}
