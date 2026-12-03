package dev.anya.themenuworks.inputverification;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import cpw.mods.niofs.union.UnionFileSystem;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeX11;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-only UI telemetry. XTest supplies all interaction; one mode seeds isolated list metadata before UI use. */
@Mod(value = "themenuworks_native_input_acceptance", dist = Dist.CLIENT)
public final class NativeInputAcceptance {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String EDITOR = "dev.anya.themenuworks.client.EditorScreen";
    private static String productHash = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404";
    private static final boolean TOOLBAR_FIX = Boolean.getBoolean("themenuworks.nativeinput.toolbarfix");
    private static final boolean SAVED_TITLE_RESIZE = Boolean.getBoolean("themenuworks.nativeinput.savedtitleresize");
    private static final boolean SAVED_TITLE_ACTION = Boolean.getBoolean("themenuworks.nativeinput.savedtitleaction");
    private static final boolean EXACT_BETA4 = SAVED_TITLE_RESIZE || SAVED_TITLE_ACTION;
    private static final String WORKS_TITLE = "dev.anya.themenuworks.client.WorksTitleScreen";
    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static final List<Map<String, Object>> CAPTURES = new ArrayList<>(), EVENTS = new ArrayList<>();
    private static final Map<String, Integer> KEY_PRESSES = new LinkedHashMap<>();
    private static Path output;
    private static boolean active, finished;
    private static int frames, stableFrames;
    private static String previousState = "", lastRequest = "";

    public NativeInputAcceptance() throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")), "Hosted observer only");
        require("github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")), "Standard hosted runner required");
        output = Path.of(System.getProperty("themenuworks.nativeinput.output")).toAbsolutePath().normalize();
        require(output.startsWith(Path.of(System.getenv("GITHUB_WORKSPACE")).resolve("run-native-input")), "Output escaped fixture");
        Files.createDirectories(output);
        require(Runtime.version().feature() == 21 && FMLLoader.isProduction() && FMLLoader.launcherHandlerName().equals("forgeclient"), "Expected Java 21 production forgeclient runtime");
        Map<String, String> versions = new LinkedHashMap<>();
        for (String id : List.of("minecraft", "neoforge", "themenuworks", "fancymenu", "drippyloadingscreen", "konkrete", "melody"))
            versions.put(id, ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString());
        require((TOOLBAR_FIX ? 1 : 0) + (SAVED_TITLE_RESIZE ? 1 : 0) + (SAVED_TITLE_ACTION ? 1 : 0) <= 1, "Choose exactly one native-input scenario");
        String expectedVersion = EXACT_BETA4 ? "0.3.0-beta.4" : TOOLBAR_FIX ? "0.3.0-beta.3" : "0.3.0-beta.2";
        require(versions.equals(Map.of("minecraft", "1.21.1", "neoforge", "21.1.249", "themenuworks", expectedVersion,
                "fancymenu", "3.9.12", "drippyloadingscreen", "3.1.5", "konkrete", "1.9.9", "melody", "1.0.10")), "Runtime version mismatch: " + versions);
        Path product = Path.of(System.getProperty("themenuworks.nativeinput.product"));
        long productBytes = 193690;
        if (EXACT_BETA4) {
            productHash = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840";
            productBytes = 210635;
        }
        if (TOOLBAR_FIX) {
            JsonObject packaged = JsonParser.parseString(Files.readString(output.resolve("package-report.json"))).getAsJsonObject();
            require(packaged.get("status").getAsString().equals("PASS") && packaged.get("version").getAsString().equals(expectedVersion), "Wrong packaged candidate");
            require(packaged.get("commit").getAsString().equals("03401e489396894a8f93d75aaed1fffffb80705e") && packaged.get("runId").getAsString().equals("46941167643"), "Wrong reused build provenance");
            require(packaged.get("sha256").getAsString().equals("89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e") && packaged.get("bytes").getAsLong() == 195141, "Reused candidate pin changed");
            productHash = packaged.get("sha256").getAsString(); productBytes = packaged.get("bytes").getAsLong();
        }
        require(Files.size(product) == productBytes && hash(Files.readAllBytes(product)).equals(productHash), "Candidate changed");
        if (EXACT_BETA4) {
            Path actual = physicalArchive(Class.forName("dev.anya.themenuworks.MenuWorks"));
            require(Files.size(actual) == productBytes && hash(Files.readAllBytes(actual)).equals(productHash), "Loaded candidate differs from pinned archive");
            REPORT.put("loadedProductFile", actual.getFileName().toString());
            REPORT.put("loadedProductSha256", productHash); REPORT.put("loadedProductBytes", productBytes);
        }
        JsonObject inputs = JsonParser.parseString(Files.readString(output.resolve("retained-inputs.json"))).getAsJsonObject();
        for (var entry : inputs.getAsJsonArray("dependencies")) {
            var pin = entry.getAsJsonObject();
            Path jar = product.getParent().resolve(pin.get("file").getAsString());
            require(Files.size(jar) == pin.get("bytes").getAsLong() && hash(Files.readAllBytes(jar)).equals(pin.get("sha256").getAsString()), "Retained dependency changed: " + jar.getFileName());
        }
        REPORT.put("runId", System.getenv("GITHUB_RUN_ID")); REPORT.put("harnessCommit", System.getenv("GITHUB_SHA"));
        REPORT.put("productSha256", productHash); REPORT.put("versions", versions); REPORT.put("java", Runtime.version().toString());
        REPORT.put("productCommit", EXACT_BETA4 ? "7e880e9871ec654ef289e010e518e55e58012e33" : TOOLBAR_FIX ? "03401e489396894a8f93d75aaed1fffffb80705e" : "f6f48a930d44d2d2b7336e6f466fe3e7b03f3236");
        REPORT.put("production", FMLLoader.isProduction()); REPORT.put("launchTarget", FMLLoader.launcherHandlerName()); REPORT.put("startedUtc", Instant.now().toString());
        REPORT.put("scope", SAVED_TITLE_ACTION
                ? "Saved synthetic title Singleplayer/Back via XTest; isolated metadata-only world list fixture, never entered; no new early/resize test"
                : "Post-title native XTest resize/input only; no new early-provider test, no simulated screen input or renderer");
        if (SAVED_TITLE_ACTION) prepareWorldListFixture();
        REPORT.put("captures", CAPTURES); REPORT.put("nativeEvents", EVENTS);
        active = true;
        write("observer-result.json", Map.of("status", "OBSERVING", "runtime", REPORT));
    }

    public static void nativeKey(long window, int key, int scan, int action, int modifiers) {
        if (!active || finished) return;
        if (action == GLFW.GLFW_PRESS) KEY_PRESSES.merge(Integer.toString(key), 1, Integer::sum);
        if (EVENTS.size() < 2048) EVENTS.add(Map.of("kind", "KeyboardHandler.keyPress", "epochMillis", System.currentTimeMillis(),
                "window", window, "key", key, "scan", scan, "action", action, "modifiers", modifiers));
    }

    public static void nativeMouse(long window, int button, int action, int modifiers) {
        if (!active || finished) return;
        if (EVENTS.size() < 2048) EVENTS.add(Map.of("kind", "MouseHandler.onPress", "epochMillis", System.currentTimeMillis(),
                "window", window, "button", button, "action", action, "modifiers", modifiers));
    }

    public static void afterFrame() {
        if (!active || finished) return;
        try {
            frames++;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null || mc.getWindow().getWidth() <= 0 || mc.getWindow().getHeight() <= 0) return;
            Map<String, Object> state = snapshot(mc);
            String signature = state.get("screenIdentity") + ":" + state.get("windowWidth") + ":" + state.get("windowHeight") + ":" + state.get("fullscreen") + ":" + state.get("overlay");
            stableFrames = signature.equals(previousState) ? stableFrames + 1 : 0;
            previousState = signature; state.put("stableFrames", stableFrames);
            if (frames % 4 == 0) write("state.json", state);
            Path request = output.resolve("capture-request.json");
            if (!Files.isRegularFile(request)) return;
            require(Files.size(request) < 4096, "Oversized request");
            JsonObject command = JsonParser.parseString(Files.readString(request)).getAsJsonObject();
            String id = command.get("id").getAsString();
            if (id.equals(lastRequest)) return;
            require(id.matches("[a-z0-9-]{1,64}"), "Invalid request name");
            if (command.has("finish")) {
                REPORT.put("status", "COMPLETE"); REPORT.put("finishedUtc", Instant.now().toString());
                REPORT.put("frames", frames); REPORT.put("finalState", state);
                write("observer-result.json", REPORT); write(id + ".ack.json", Map.of("status", "COMPLETE"));
                lastRequest = id; finished = true; return;
            }
            if (stableFrames < 15 || mc.getOverlay() != null) return;
            Path png = output.resolve(id + ".png");
            Set<Integer> colors = new HashSet<>();
            try (NativeImage pixels = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                for (int y = 0; y < pixels.getHeight(); y += Math.max(1, pixels.getHeight() / 80))
                    for (int x = 0; x < pixels.getWidth(); x += Math.max(1, pixels.getWidth() / 100)) colors.add(pixels.getPixelRGBA(x, y));
                pixels.writeToFile(png);
            }
            Map<String, Object> capture = new LinkedHashMap<>(state);
            capture.put("file", png.getFileName().toString()); capture.put("sha256", hash(Files.readAllBytes(png)));
            capture.put("uniqueSampledColors", colors.size()); capture.put("runId", System.getenv("GITHUB_RUN_ID"));
            capture.put("harnessCommit", System.getenv("GITHUB_SHA")); capture.put("productSha256", productHash);
            capture.put("productCommit", REPORT.get("productCommit"));
            capture.put("captureBoundary", "Unmodified framebuffer after complete GameRenderer.render; no crop, overlay, annotation or client pause");
            CAPTURES.add(capture); write(id + ".capture.json", capture); write(id + ".ack.json", capture);
            lastRequest = id;
        } catch (Throwable error) { fail(error); }
    }

    private static Map<String, Object> snapshot(Minecraft mc) throws Exception {
        Screen screen = mc.screen;
        long handle = mc.getWindow().getWindow(); int[] w = {0}, h = {0}; GLFW.glfwGetWindowSize(handle, w, h);
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("epochMillis", System.currentTimeMillis()); state.put("frame", frames); state.put("processId", ProcessHandle.current().pid());
        state.put("screen", screen.getClass().getName()); state.put("screenIdentity", System.identityHashCode(screen));
        state.put("screenTitle", screen.getTitle().getString()); state.put("overlay", mc.getOverlay() == null ? "none" : mc.getOverlay().getClass().getName());
        state.put("windowId", GLFWNativeX11.glfwGetX11Window(handle)); state.put("windowWidth", w[0]); state.put("windowHeight", h[0]);
        state.put("framebufferWidth", mc.getWindow().getWidth()); state.put("framebufferHeight", mc.getWindow().getHeight());
        state.put("guiWidth", screen.width); state.put("guiHeight", screen.height); state.put("requestedGuiScale", mc.options.guiScale().get());
        state.put("guiScale", mc.getWindow().getGuiScale());
        if (TOOLBAR_FIX || EXACT_BETA4) {
            Class<?> bar = Class.forName("de.keksuccino.fancymenu.util.rendering.ui.menubar.v2.MenuBar");
            Class<?> overlay = Class.forName("de.keksuccino.fancymenu.customization.overlay.CustomizationOverlay");
            Object current = overlay.getMethod("getCurrentMenuBarInstance").invoke(null);
            double height = bar.getField("PIXEL_SIZE").getInt(null) * ((Number) bar.getMethod("getRenderScale").invoke(null)).doubleValue();
            state.put("fancyToolbar", Map.of("heightGui", height, "heightPhysical", height * mc.getWindow().getGuiScale(),
                    "visible", current != null && (boolean) overlay.getMethod("isOverlayVisible", Screen.class).invoke(null, screen),
                    "expanded", current != null && (boolean) bar.getMethod("isExpanded").invoke(current)));
        }
        state.put("fullscreen", mc.getWindow().isFullscreen()); state.put("monitorAttached", GLFW.glfwGetWindowMonitor(handle) != 0);
        state.put("focused", GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE);
        double[] cursorX = {0}, cursorY = {0}; GLFW.glfwGetCursorPos(handle, cursorX, cursorY);
        state.put("cursorX", cursorX[0]); state.put("cursorY", cursorY[0]);
        state.put("mouseX", mc.mouseHandler.xpos()); state.put("mouseY", mc.mouseHandler.ypos());
        state.put("leftMouseDown", GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS);
        state.put("nativeMousePresses", EVENTS.stream().filter(e -> e.get("kind").equals("MouseHandler.onPress") && e.get("action").equals(GLFW.GLFW_PRESS)).count());
        state.put("nativeKeyPresses", new LinkedHashMap<>(KEY_PRESSES));
        List<Map<String, Object>> buttons = new ArrayList<>();
        collectButtons(screen, buttons, screen, w[0], h[0], 0);
        state.put("buttons", buttons);
        if (screen.getClass().getName().equals(EDITOR)) {
            Map<String, Object> editor = new LinkedHashMap<>();
            Object draft = field(screen.getClass(), "draft").get(screen);
            editor.put("draft", JSON.toJsonTree(draft)); editor.put("draftSha256", hash(JSON.toJson(draft).getBytes(StandardCharsets.UTF_8)));
            for (String name : List.of("selected", "dirty", "preview", "busy", "canvasScale", "canvasX", "canvasY", "toolbarBottom")) editor.put(name, field(screen.getClass(), name).get(screen));
            editor.put("tool", field(screen.getClass(), "tool").get(screen).toString());
            if (TOOLBAR_FIX || EXACT_BETA4) editor.put("safeTop", field(screen.getClass(), "safeTop").get(screen));
            editor.put("positions", JSON.toJsonTree(field(screen.getClass(), "positions").get(screen)));
            Object textures = field(screen.getClass(), "textures").get(screen);
            editor.put("assetsReady", field(screen.getClass(), "pending").get(screen) == null && textures != null && (boolean) call(textures, "ready"));
            if (textures != null) {
                Method frame = textures.getClass().getDeclaredMethod("uploadedFrame", String.class); frame.setAccessible(true);
                editor.put("uploadedOrbitFrame", frame.invoke(textures, "builtin:orbit.gif"));
                editor.put("decodedBytes", call(textures, "decodedBytes")); editor.put("nativePixelBytes", call(textures, "nativePixelBytes"));
                editor.put("maxTextureStepNanos", call(textures, "maxStepNanos"));
            }
            state.put("editor", editor);
        }
        if (EXACT_BETA4 && screen.getClass().getName().equals(WORKS_TITLE)) {
            Map<String, Object> title = new LinkedHashMap<>();
            Object layout = field(screen.getClass(), "layout").get(screen);
            title.put("layout", JSON.toJsonTree(layout));
            title.put("layoutSha256", hash(JSON.toJson(layout).getBytes(StandardCharsets.UTF_8)));
            title.put("positions", JSON.toJsonTree(field(screen.getClass(), "positions").get(screen)));
            Object runtime = field(screen.getClass(), "runtime").get(screen);
            Object textures = field(runtime.getClass(), "textures").get(runtime);
            title.put("assetsReady", (boolean) call(runtime, "ready"));
            if (textures != null) {
                Method frame = textures.getClass().getDeclaredMethod("uploadedFrame", String.class); frame.setAccessible(true);
                title.put("uploadedOrbitFrame", frame.invoke(textures, "builtin:orbit.gif"));
            }
            state.put("savedTitle", title);
        }
        if (SAVED_TITLE_ACTION) {
            state.put("worldAttached", mc.level != null);
            state.put("integratedServerPresent", mc.getSingleplayerServer() != null);
            require(mc.level == null && mc.getSingleplayerServer() == null, "List-only case must never enter a world");
            if (screen.getClass().getName().equals("net.minecraft.client.gui.screens.worldselection.SelectWorldScreen")) {
                List<Map<String, Object>> summaries = new ArrayList<>();
                for (var child : screen.children()) {
                    if (!child.getClass().getName().equals("net.minecraft.client.gui.screens.worldselection.WorldSelectionList")) continue;
                    require(child instanceof ContainerEventHandler, "World list has no native entries");
                    for (var entry : ((ContainerEventHandler) child).children()) {
                        for (Field f : entry.getClass().getDeclaredFields()) {
                            if (!f.getType().getName().equals("net.minecraft.world.level.storage.LevelSummary")) continue;
                            f.setAccessible(true); Object summary = f.get(entry);
                            require(summaries.size() < 8, "Unexpected world-list size");
                            summaries.add(Map.of("entryClass", entry.getClass().getName(), "summaryClass", summary.getClass().getName(),
                                    "levelId", summary.getClass().getMethod("getLevelId").invoke(summary),
                                    "levelName", summary.getClass().getMethod("getLevelName").invoke(summary)));
                        }
                    }
                }
                state.put("worldSummaries", summaries);
            }
        }
        return state;
    }

    private static void prepareWorldListFixture() throws Exception {
        // A fresh profile otherwise redirects empty world selection to creation.
        // Seed only original display metadata; no chunks, player, or gameplay data.
        Path saves = output.getParent().resolve("saves");
        require(!Files.isSymbolicLink(saves), "Refusing a linked saves directory");
        if (Files.exists(saves)) {
            require(Files.isDirectory(saves), "Invalid saves path");
            try (var entries = Files.list(saves)) { require(entries.findAny().isEmpty(), "Refusing existing world data"); }
        }
        Path level = saves.resolve("menu-works-ui-only/level.dat");
        Files.createDirectories(level.getParent());
        int dataVersion = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
        CompoundTag data = new CompoundTag();
        data.putInt("DataVersion", dataVersion); data.putInt("version", 19133);
        data.putString("LevelName", "Menu Works disposable list fixture"); data.putLong("LastPlayed", 0L);
        data.putInt("GameType", 0); data.putBoolean("hardcore", false); data.putBoolean("allowCommands", false);
        data.putByte("Difficulty", (byte) 2); data.putBoolean("initialized", true);
        CompoundTag version = new CompoundTag();
        version.putInt("Id", dataVersion); version.putString("Name", "1.21.1");
        version.putString("Series", "main"); version.putBoolean("Snapshot", false);
        data.put("Version", version);
        CompoundTag root = new CompoundTag(); root.put("Data", data);
        NbtIo.writeCompressed(root, level);
        require(Files.size(level) < 4096, "Unexpected world-list fixture size");
        Map<String, Object> fixture = Map.of("levelId", "menu-works-ui-only", "levelName", "Menu Works disposable list fixture",
                "dataVersion", dataVersion, "bytes", Files.size(level), "sha256", hash(Files.readAllBytes(level)),
                "scope", "Original metadata-only disposable row, no world generated or entered; never exported");
        REPORT.put("worldListFixture", fixture); write("world-list-fixture.json", fixture);
    }

    private static void collectButtons(GuiEventListener node, List<Map<String, Object>> buttons, Screen screen, int w, int h, int depth) {
        if (depth > 8) return;
        if (node instanceof AbstractButton button && button.visible) {
            buttons.add(Map.of("label", button.getMessage().getString(), "active", button.active,
                    "x", button.getX(), "y", button.getY(), "width", button.getWidth(), "height", button.getHeight(),
                    "physicalX", (button.getX() + button.getWidth() / 2.0) * w / screen.width,
                    "physicalY", (button.getY() + button.getHeight() / 2.0) * h / screen.height));
        }
        if (node instanceof ContainerEventHandler container)
            for (var child : container.children()) collectButtons(child, buttons, screen, w, h, depth + 1);
    }

    private static Object call(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name); method.setAccessible(true); return method.invoke(target);
    }
    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name); f.setAccessible(true); return f;
    }
    private static Path physicalArchive(Class<?> type) throws Exception {
        Module module = type.getModule();
        require(module.isNamed() && module.getLayer() != null, "Class is not from a production module");
        Path path = Path.of(module.getLayer().configuration().findModule(module.getName()).orElseThrow().reference().location().orElseThrow());
        for (int depth = 0; depth < 8; depth++) {
            if (!(path.getFileSystem() instanceof UnionFileSystem union)) {
                path = path.toRealPath(); require(Files.isRegularFile(path), "Runtime class came from a directory"); return path;
            }
            path = union.getPrimaryPath();
        }
        throw new IllegalStateException("Archive origin nesting exceeds bound");
    }
    private static String hash(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static void require(boolean okay, String message) { if (!okay) throw new IllegalStateException(message); }
    private static void write(String name, Object value) throws Exception {
        Path path = output.resolve(name), temp = output.resolve(name + ".tmp");
        Files.writeString(temp, JSON.toJson(value) + "\n"); Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
    private static void fail(Throwable error) {
        finished = true; error.printStackTrace();
        try { REPORT.put("status", "FAIL"); REPORT.put("error", error.toString()); write("observer-result.json", REPORT); }
        catch (Exception ignored) { }
    }
}
