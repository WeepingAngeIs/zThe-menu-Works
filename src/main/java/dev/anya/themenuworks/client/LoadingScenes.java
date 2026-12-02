package dev.anya.themenuworks.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.anya.themenuworks.layout.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Optional decoration of the later Minecraft resource overlay. The original overlay
 * and all callbacks inside its outer render call finish first; they own progress,
 * errors, completion, handoff and dismissal. This class is
 * never an early-window service and never runs before ordinary mod discovery.
 */
public final class LoadingScenes {
    final ClientRuntime runtime;
    final LayoutIO io;
    private Layout layout = Layout.resourceLoadingDemo();
    private CompletableFuture<Configuration> loading;
    private AssetBatch pending;
    private SceneTextures textures;
    private LoadingOverlay overlay;
    private boolean enabled, failed, disabledForSession, redrawing, reloadUnsuccessful;
    private long textureStarted, completedAt = -1;
    private long nativeFrames, customFrames;
    private int sessionId;
    private float lastProgress;
    private String status = "Preparing resource loading layout";
    private String renderedStatus = "";
    private volatile java.lang.reflect.Method observer;
    private volatile boolean observerChecked;

    private record Configuration(boolean enabled, LayoutIO.LoadResult result) { }

    LoadingScenes(ClientRuntime runtime) {
        this.runtime = runtime;
        this.io = new LayoutIO(runtime.directory, Phase.RESOURCE_LOAD);
        // Only bounded file/decoder work starts here. Texture creation stays on the render thread.
        loading = runtime.background(() -> new Configuration(
                !ModList.get().isLoaded("drippyloadingscreen") || Files.isRegularFile(io.currentPath()), io.load()));
    }

    public Layout layout() { return layout; }
    public boolean hasFailed() { return failed; }
    public String status() { return status; }
    public boolean readyForEditor() { return loading == null; }

    public static void afterNative(LoadingOverlay nativeOverlay, GuiGraphics graphics,
                                   ReloadInstance reload, int mouseX, int mouseY, float partialTick) {
        ClientRuntime runtime = ClientRuntime.INSTANCE;
        if (runtime == null || runtime.loadingScenes == null) return;
        runtime.loadingScenes.renderAfter(nativeOverlay, graphics, reload, mouseX, mouseY, partialTick);
    }

    private void acceptConfiguration() {
        if (loading == null || !loading.isDone()) return;
        var finished = loading;
        loading = null;
        Configuration configuration = finished.join();
        enabled = configuration.enabled();
        layout = configuration.result().layout();
        status = configuration.result().message();
        if (!configuration.result().valid()) fail(status, null);
    }

    private void renderAfter(LoadingOverlay current, GuiGraphics graphics, ReloadInstance reload,
                             int mouseX, int mouseY, float partialTick) {
        if (redrawing) return;
        Minecraft mc = Minecraft.getInstance();
        // A finished/error callback may have replaced or dismissed the overlay during its render.
        if (mc.getOverlay() != current) { endOverlay(); return; }
        if (overlay != current) {
            if (reloadUnsuccessful && !failed) status = "Preparing resource loading layout";
            closeAssets(); overlay = current; sessionId++; completedAt = -1;
            reloadUnsuccessful = false; renderedStatus = "";
        }
        nativeFrames++;
        float actual = reload.getActualProgress();
        boolean done = reload.isDone();
        lastProgress = Float.isFinite(actual) ? Math.max(0, Math.min(1, actual)) : 0;
        boolean drawn = false;
        try {
            acceptConfiguration();
            CompletableFuture<?> completion = reload.done();
            if (!reloadUnsuccessful && (completion.isCompletedExceptionally() || completion.isCancelled())) {
                // A completed future can represent failure. Retire decoration for this overlay
                // without checking/rethrowing native errors or touching its completion callbacks.
                reloadUnsuccessful = true; completedAt = -1; renderedStatus = "";
                status = completion.isCancelled()
                        ? "Resource reload cancelled; native handling remains active"
                        : "Resource reload failed; native handling remains active";
                closeAssets();
            }
            if (!reloadUnsuccessful && done && completedAt < 0) completedAt = System.nanoTime();
            if (GLFW.glfwGetKey(mc.getWindow().getWindow(), GLFW.GLFW_KEY_F6) == GLFW.GLFW_PRESS) useNative();
            if (enabled && !failed && !disabledForSession && !reloadUnsuccessful && loading == null) {
                if (pending == null && textures == null) pending = new AssetBatch(runtime.loader, layout);
                if (pending != null && pending.ready.isDone()) {
                    pending.ready.join(); textures = new SceneTextures(pending); pending = null;
                    textureStarted = System.nanoTime();
                }
                if (textures != null) {
                    if (!textures.ready()) {
                        if (System.nanoTime() - textureStarted > 8_000_000_000L) throw new IllegalStateException("Loading texture preparation timed out");
                        textures.prepareStep();
                    } else textures.animate();
                }
                if (textures != null && textures.ready()) {
                    int width = mc.getWindow().getGuiScaledWidth(), height = mc.getWindow().getGuiScaledHeight();
                    if (LayoutGeometry.controlsOverlap(layout, width, height)) throw new IllegalArgumentException("Loading indicators overlap at this viewport");
                    String actualStatus = done ? "Resources ready - finishing" : "Loading resources " + Math.round(lastProgress * 100) + "%";
                    renderedStatus = actualStatus;
                    // Match the native two-second completion interval without owning its lifecycle.
                    float opacity = completedAt < 0 ? 1 : (float) Math.max(0, Math.min(1,
                            2 - (System.nanoTime() - completedAt) / 1_000_000_000.0));
                    graphics.flush();
                    clearGuiDepth();
                    Matrix4f previousModelView = new Matrix4f(RenderSystem.getModelViewMatrix());
                    RenderSystem.backupProjectionMatrix();
                    try {
                        RenderSystem.getModelViewMatrix().identity();
                        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, 1000, 21000), VertexSorting.ORTHOGRAPHIC_Z);
                        GuiGraphics drawing = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
                        drawing.pose().translate(0, 0, -11000);
                        int alpha = Math.round(opacity * 255) << 24;
                        drawing.fillGradient(0, 0, width, height, alpha | 0x151C35, alpha | 0x302443);
                        LoadingVisuals.render(drawing, layout, LayoutGeometry.resolve(layout, width, height), textures, lastProgress, actualStatus, opacity);
                        drawing.flush();
                        drawn = opacity > .05f;
                    } finally {
                        RenderSystem.restoreProjectionMatrix();
                        RenderSystem.getModelViewMatrix().set(previousModelView);
                        RenderSystem.setShaderColor(1, 1, 1, 1);
                        RenderSystem.defaultBlendFunc();
                    }
                    if (drawn) customFrames++;
                }
            }
        } catch (RuntimeException | LinkageError error) {
            fail("Resource loading decoration failed; native loading remains active", error);
            // Restore a complete native frame if an exception happened after drawing began.
            redrawing = true;
            try { current.render(graphics, mouseX, mouseY, partialTick); }
            finally { redrawing = false; }
        }
        graphics.flush();
        observe(current, lastProgress, drawn, done);
    }

    private static void clearGuiDepth() {
        // Native widget glyphs can leave depths in front of our nominal GUI plane.
        // GuiGraphics.flush and RenderType.gui restore depth testing, so disabling
        // it around buffered drawing is insufficient. Preserve the native color
        // frame for completion fading, clearing only its stale depth values.
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        try {
            RenderSystem.depthMask(true);
            // No drawing or scissor setters run in this narrow bracket; restore
            // the actual flag before returning so the cached GUI state agrees.
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            RenderSystem.depthMask(depthWrite);
        }
    }

    /** Used after normal client ticks begin; loading failures never affect title state. */
    void tick() {
        try { acceptConfiguration(); }
        catch (RuntimeException error) { fail("Could not read loading layout; native loading remains active", error); }
        if (overlay != null && Minecraft.getInstance().getOverlay() != overlay) endOverlay();
    }

    void prepareForEditor() { closeAssets(); }

    void applySaved(Layout saved) {
        if (saved.phase != Phase.RESOURCE_LOAD) throw new IllegalArgumentException("Expected resource loading layout");
        closeAssets(); layout = saved.copy(); failed = false; enabled = true; disabledForSession = false;
        status = "Saved " + layout.name + "; applies to the next resource reload or launch";
    }

    public void useNative() {
        disabledForSession = true; closeAssets();
        status = "Native loading screen selected for this session";
    }

    private void fail(String explanation, Throwable error) {
        if (failed) return;
        failed = true; status = explanation; closeAssets();
        if (error == null) ClientRuntime.LOG.warn("The Menu Works loading: {}", explanation);
        else ClientRuntime.LOG.warn("The Menu Works loading: {}", explanation, error);
    }

    private void endOverlay() { closeAssets(); overlay = null; }

    private void closeAssets() {
        if (textures != null) { textures.close(); textures = null; }
        if (pending != null) { pending.close(); pending = null; }
    }

    public Map<String, Object> diagnostics() {
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("phase", "RESOURCE_LOAD"); result.put("sessionId", sessionId);
        result.put("nativeFrames", nativeFrames); result.put("customFrames", customFrames);
        result.put("failed", failed); result.put("enabled", enabled && !disabledForSession);
        result.put("reloadUnsuccessful", reloadUnsuccessful);
        result.put("status", status); result.put("lastProgress", lastProgress);
        result.put("renderedStatus", renderedStatus);
        result.put("retainedBytes", runtime.loader.retainedBytes());
        result.put("loadingTextureBytes", textures == null ? 0 : textures.nativePixelBytes());
        result.put("animationFrame", textures == null ? -1 : textures.uploadedFrame("builtin:orbit.gif"));
        result.put("progressSource", "ReloadInstance.getActualProgress()");
        result.put("renderBoundary", "GameRenderer outer Overlay.render returned");
        result.put("bootstrapCustomization", false);
        return result;
    }

    private void observe(Object current, float progress, boolean custom, boolean done) {
        if (!Boolean.getBoolean("themenuworks.ci")) return;
        if (!observerChecked) {
            observerChecked = true;
            try { observer = Class.forName("dev.anya.themenuworks.client.LoadingSmoke").getMethod(
                    "observe", LoadingScenes.class, Object.class, float.class, boolean.class, boolean.class); }
            catch (ReflectiveOperationException error) { ClientRuntime.LOG.warn("Loading CI observer is absent from the shipped JAR", error); }
        }
        if (observer != null) try { observer.invoke(null, this, current, progress, custom, done); }
        catch (ReflectiveOperationException error) { ClientRuntime.LOG.error("Loading CI observer failed", error); observer = null; }
    }
}
