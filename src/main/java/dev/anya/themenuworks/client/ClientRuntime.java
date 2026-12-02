package dev.anya.themenuworks.client;

import com.mojang.logging.LogUtils;
import dev.anya.themenuworks.assets.AssetLoader;
import dev.anya.themenuworks.layout.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

public final class ClientRuntime {
    public static final Logger LOG = LogUtils.getLogger();
    public static volatile ClientRuntime INSTANCE;
    final Path directory = FMLPaths.CONFIGDIR.get().resolve("themenuworks");
    final Path assetsRoot = directory.resolve("assets");
    final LayoutIO io = new LayoutIO(directory);
    final LayoutIO bootstrapIO = new LayoutIO(directory, Phase.BOOTSTRAP);
    final AssetLoader loader = new AssetLoader(assetsRoot);
    final LoadingScenes loadingScenes;
    private final ThreadPoolExecutor files = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(4), runnable -> {
                Thread t = new Thread(runnable, "The Menu Works layout IO"); t.setDaemon(true); return t;
            }, new ThreadPoolExecutor.AbortPolicy());
    private CompletableFuture<LayoutIO.LoadResult> loading;
    private CompletableFuture<LayoutIO.LoadResult> bootstrapLoading;
    private AssetBatch pending;
    private SceneTextures textures;
    private Layout layout = Layout.demo();
    private Layout bootstrapLayout = Layout.bootstrapDemo();
    private boolean started, enabled, failed, shutdown;
    private DeferredEditor deferredEditor;
    private long preparationStart;
    private String status = "Preparing menu; vanilla remains available";
    private String bootstrapStatus = "Reading bootstrap layout; changes apply on next launch";
    private java.lang.reflect.Method smokeTick;

    private record DeferredEditor(Phase phase, Screen source) { }

    public ClientRuntime() {
        loadingScenes = new LoadingScenes(this);
        bootstrapLoading = background(bootstrapIO::load);
        INSTANCE = this;
    }
    public Layout layout() { return layout; }
    public Layout bootstrapLayout() { return bootstrapLayout; }
    public String bootstrapStatus() { return bootstrapStatus; }
    SceneTextures textures() { return textures; }
    public String status() { return status; }
    public boolean ready() { return !failed && loading == null && pending == null && textures != null && textures.ready(); }
    public boolean hasFailed() { return failed; }
    public boolean fancyMenuPresent() { return ModList.get().isLoaded("fancymenu"); }

    <T> CompletableFuture<T> background(Supplier<T> action) {
        try { return CompletableFuture.supplyAsync(action, files); }
        catch (RejectedExecutionException e) { return CompletableFuture.failedFuture(e); }
    }

    private void start() {
        started = true;
        if (Boolean.getBoolean("themenuworks.ci")) {
            try {
                Class<?> smoke = Class.forName("dev.anya.themenuworks.client.ClientSmoke");
                smoke.getMethod("beforeStart", ClientRuntime.class).invoke(null, this);
                smokeTick = smoke.getMethod("tick", ClientRuntime.class);
            } catch (ReflectiveOperationException e) { LOG.warn("CI driver is not included in the shipped JAR", e); }
        }
        loading = background(() -> {
            boolean saved = Files.isRegularFile(io.currentPath());
            enabled = !fancyMenuPresent() || saved;
            return io.load();
        });
    }

    public void tick(ClientTickEvent.Post event) {
        if (shutdown) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) start();
        loadingScenes.tick();
        acceptBootstrapConfiguration();
        try {
            if (loading != null && loading.isDone()) {
                var completed = loading; loading = null;
                var result = completed.join();
                layout = result.layout(); status = result.message();
                if (!result.valid()) fail(status, null);
                else loadAssets(layout);
            }
            if (pending != null && pending.ready.isDone()) {
                pending.ready.join();
                if (textures != null) textures.close();
                textures = new SceneTextures(pending); pending = null;
                preparationStart = System.nanoTime();
            }
            if (textures != null && !failed) {
                if (!textures.ready()) {
                    if (System.nanoTime() - preparationStart > 8_000_000_000L) throw new IllegalStateException("Texture preparation deadline exceeded");
                    textures.prepareStep();
                } else if (mc.screen instanceof WorksTitleScreen && mc.getOverlay() == null) textures.animate();
            }
            if (deferredEditor == null && mc.getOverlay() == null && mc.screen instanceof TitleScreen
                    && !(mc.screen instanceof VanillaFallbackScreen) && enabled && ready()) {
                mc.setScreen(new WorksTitleScreen(this));
            }
        } catch (RuntimeException error) { fail("Could not load menu assets. Vanilla is available; F8 opens the editor.", error); }
        resumeDeferredEditor(mc);
        if (smokeTick != null) {
            try { smokeTick.invoke(null, this); }
            catch (ReflectiveOperationException e) { LOG.error("CI driver failed", e); smokeTick = null; }
        }
    }

    private void loadAssets(Layout next) {
        if (pending != null) pending.close();
        if (textures != null) {textures.close();textures=null;}
        pending = new AssetBatch(loader, next);
        failed = false;
    }

    private void acceptBootstrapConfiguration() {
        if (bootstrapLoading == null || !bootstrapLoading.isDone()) return;
        var completed = bootstrapLoading;
        bootstrapLoading = null;
        try {
            var result = completed.join();
            bootstrapLayout = result.layout();
            bootstrapStatus = result.message() + "; changes apply on next launch";
            if (!result.valid()) LOG.warn("The Menu Works bootstrap editor: {}", result.message());
        } catch (RuntimeException error) {
            // The game only edits this document. Early rendering and its fallback belong to
            // the provider; an editor configuration failure must not disable the title.
            bootstrapStatus = "Could not read bootstrap layout; edit the demonstration and save for next launch";
            LOG.warn("The Menu Works bootstrap editor: could not read the layout", error);
        }
    }

    public void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen && !(event.getNewScreen() instanceof VanillaFallbackScreen)
                && ready() && enabled) event.setNewScreen(new WorksTitleScreen(this));
    }
    public void initScreen(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen)) return;
        Button edit = Button.builder(Component.literal("Menu Works"), b -> openEditor())
                .bounds(Math.max(0, event.getScreen().width - 87), OwnControlSafeArea.topInset() + 5, 82, 18).build();
        edit.setTooltip(Tooltip.create(Component.literal(status + ". F8: editor")));
        event.addListener(edit);
    }
    public void keyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_F8 && event.getScreen() instanceof TitleScreen) {
            openEditor(); event.setCanceled(true);
        }
    }
    public void openEditor() {
        if (!started) start();
        Minecraft mc = Minecraft.getInstance();
        deferredEditor = null;
        if (loading != null) {
            deferredEditor = new DeferredEditor(Phase.TITLE, mc.screen);
            status = "Reading the saved layout; the editor will open shortly";
            return;
        }
        if (pending != null) {pending.close();pending=null;}
        if (textures != null) {textures.close();textures=null;}
        mc.setScreen(new EditorScreen(this, layout.copy()));
    }
    public void openLoadingEditor() {
        Minecraft mc = Minecraft.getInstance();
        deferredEditor = null;
        if (!loadingScenes.readyForEditor()) {
            deferredEditor = new DeferredEditor(Phase.RESOURCE_LOAD, mc.screen);
            return;
        }
        if (pending != null) {pending.close();pending=null;}
        if (textures != null) {textures.close();textures=null;}
        loadingScenes.prepareForEditor();
        mc.setScreen(new EditorScreen(this, loadingScenes.layout().copy()));
    }

    public void openBootstrapEditor() {
        Minecraft mc = Minecraft.getInstance();
        deferredEditor = null;
        if (bootstrapLoading != null) {
            deferredEditor = new DeferredEditor(Phase.BOOTSTRAP, mc.screen);
            return;
        }
        if (pending != null) {pending.close();pending=null;}
        if (textures != null) {textures.close();textures=null;}
        loadingScenes.prepareForEditor();
        mc.setScreen(new EditorScreen(this, bootstrapLayout.copy()));
    }

    public void openEditor(Phase phase) {
        if (phase == null) throw new IllegalArgumentException("Editor phase is required");
        switch (phase) {
            case TITLE -> openEditor();
            case RESOURCE_LOAD -> openLoadingEditor();
            case BOOTSTRAP -> openBootstrapEditor();
        }
    }

    private void resumeDeferredEditor(Minecraft mc) {
        DeferredEditor request = deferredEditor;
        if (request == null) return;
        // Editor phase switches may originate in their choice/confirmation screen. Preserve
        // that exact screen, and never open later over a screen the user navigated to instead.
        if (mc.screen != request.source()) { deferredEditor = null; return; }
        boolean waiting = switch (request.phase()) {
            case TITLE -> loading != null;
            case RESOURCE_LOAD -> !loadingScenes.readyForEditor();
            case BOOTSTRAP -> bootstrapLoading != null;
        };
        if (waiting) return;
        deferredEditor = null;
        openEditor(request.phase());
    }
    public void showVanilla() {
        enabled = false;
        Minecraft.getInstance().setScreen(new VanillaFallbackScreen());
    }
    public void returnToTitle() {
        if (enabled && !failed && textures==null && pending==null) loadAssets(layout);
        Minecraft.getInstance().setScreen(enabled && !failed ? (ready()?new WorksTitleScreen(this):new TitleScreen()) : new VanillaFallbackScreen());
    }

    CompletableFuture<Void> save(Layout candidate) {
        Layout snapshot = candidate.copy();
        return background(() -> {
            try {
                LayoutIO destination = switch (snapshot.phase) {
                    case TITLE -> io;
                    case RESOURCE_LOAD -> loadingScenes.io;
                    case BOOTSTRAP -> bootstrapIO;
                };
                destination.save(snapshot);
                return null;
            }
            catch (Exception e) { throw new CompletionException(e); }
        });
    }
    void applySaved(Layout saved) {
        if (saved.phase == Phase.BOOTSTRAP) {
            bootstrapLayout = saved.copy();
            bootstrapStatus = "Saved bootstrap layout; applies on next launch";
            return;
        }
        if (saved.phase == Phase.RESOURCE_LOAD) {
            loadingScenes.applySaved(saved);
            returnToTitle();
            return;
        }
        layout = saved.copy(); enabled = true; failed = false;
        status = "Loaded " + layout.name;
        loadAssets(layout);
        Minecraft.getInstance().setScreen(new TitleScreen());
    }
    public void fail(String explanation, Throwable error) {
        if (failed) return;
        failed = true; status = explanation;
        if (pending != null) { pending.close(); pending = null; }
        if (textures != null) { textures.close(); textures = null; }
        if (error != null) LOG.warn("The Menu Works: {}", explanation, error);
        else LOG.warn("The Menu Works: {}", explanation);
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof WorksTitleScreen) mc.execute(() -> mc.setScreen(new VanillaFallbackScreen()));
    }
}
