package dev.anya.themenuworks.bootstrap;

import dev.anya.themenuworks.assets.AssetLoader;
import net.neoforged.fml.earlydisplay.DisplayWindow;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The original Menu Works early SERVICE provider, inside the same physical mod JAR.
 *
 * FML4.0.44's true early loop calls paintFramebuffer directly, not public render(int). Therefore
 * a checked reflection adapter appends one original RenderElement after native elements, under
 * the loader's existing render semaphore. No native fields/lifecycle/callbacks are replaced.
 * A changed/unavailable hook disables decoration and preserves the complete stock native frame.
 *
 * Native window creation, event polling, DPI handling and window/context transfer stay in FML.
 */
public final class BootstrapWindow extends DisplayWindow {
    public static final String PROVIDER_NAME = "menuworks_early";
    private static final Logger LOG = LoggerFactory.getLogger("TheMenuWorksBootstrap");
    private static final String EXPECTED_FML = "4.0.44";
    private static final AtomicInteger INITIALIZATIONS = new AtomicInteger();
    private static volatile BootstrapWindow current;
    private final Object frameMutex = new Object();
    private final BitSet earlyAnimationFrames = new BitSet(120);
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile boolean initialized, failed, hookInstalled, handoffStarted, handedOff;
    private volatile String status = "Provider not selected";
    private volatile String failureReference = "";
    private volatile String failureType = "";
    private volatile String actualStatus = "Waiting for NeoForge startup status";
    private volatile String meterName = "", progressSource = "StartupNotificationManager.getCurrentProgress()";
    private volatile String earlyDisplayVersion = "";
    private volatile int meterCurrent, meterSteps, fadeAlpha = 255;
    private volatile float lastProgress;
    private volatile boolean determinate;
    private volatile long nativeEarlyFrames, customEarlyFrames, nativeHandoffFrames, customHandoffFrames;
    private volatile long initializedEpochMillis, firstCustomEpochMillis, handoffStartedEpochMillis,
            handoffEpochMillis, closedEpochMillis, startedNanos, textureStartedNanos;
    private volatile long maxRenderNanos;
    private volatile Map<String, Object> origin = Map.of();
    private ThreadPoolExecutor io;
    private BootstrapResources resources;
    private BootstrapEvidence evidence;
    private volatile BootstrapRenderer renderer;
    private SimpleBufferBuilder adapterBuffer;
    private ScheduledExecutorService nativeScheduler;
    private ScheduledFuture<?> installation;
    private Field elementsField, initializationFutureField;
    private Semaphore nativeRenderLock;
    private Constructor<?> elementConstructor;
    private Field elementBufferField;
    private Class<?> initializerInterface, rendererInterface;
    private Method overlayFactory;
    private boolean failureEvidenceSent, settledEvidenceSent;

    /** Service enumeration deliberately performs no IO, configuration writes or GL work. */
    public BootstrapWindow() { }

    @Override public String name() { return PROVIDER_NAME; }
    public static BootstrapWindow current() { return current; }

    @Override public Runnable initialize(String[] arguments) {
        current = this;
        INITIALIZATIONS.incrementAndGet();
        initialized = true;
        initializedEpochMillis = System.currentTimeMillis();
        startedNanos = System.nanoTime();
        status = "Preparing original bootstrap scene; native loading remains active";
        io = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(8), task -> {
            Thread thread = new Thread(task, "The Menu Works bootstrap IO");
            thread.setDaemon(true);
            return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
        evidence = new BootstrapEvidence(io);
        Path directory = FMLPaths.CONFIGDIR.get().resolve("themenuworks");
        try {
            resources = new BootstrapResources(directory, io);
            io.execute(() -> {
                try { origin = BootstrapEvidence.origin(); }
                catch (RuntimeException | LinkageError ignored) { origin = Map.of("originSha256", ""); }
            });
        } catch (RuntimeException | LinkageError failure) {
            fail("Bootstrap preparation failed; native loading retained", "bootstrap-layout.json", failure);
        }

        // Stock FML owns the native lifecycle even if every Menu Works preparation step fails.
        Runnable ticker = super.initialize(arguments);
        try {
            prepareNativeHook();
            scheduleInstallation();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            fail("Pinned FML bootstrap hook is unavailable; native loading retained", "", failure);
        }
        publish("initialized");
        return ticker;
    }

    private void prepareNativeHook() throws ReflectiveOperationException {
        var descriptor = DisplayWindow.class.getModule().getDescriptor();
        earlyDisplayVersion = descriptor == null ? "" : descriptor.rawVersion().orElse("");
        if (!EXPECTED_FML.equals(earlyDisplayVersion)) {
            throw new IllegalStateException("Expected FML earlydisplay " + EXPECTED_FML);
        }
        elementsField = checkedField(DisplayWindow.class, "elements", List.class);
        initializationFutureField = checkedField(DisplayWindow.class, "initializationFuture", ScheduledFuture.class);
        Field schedulerField = checkedField(DisplayWindow.class, "renderScheduler", ScheduledExecutorService.class);
        Field lockField = checkedField(DisplayWindow.class, "renderLock", Semaphore.class);
        nativeScheduler = (ScheduledExecutorService) schedulerField.get(this);
        nativeRenderLock = (Semaphore) lockField.get(this);
        if (nativeScheduler == null || nativeRenderLock == null) {
            throw new IllegalStateException("FML native render lifecycle is unavailable");
        }

        ClassLoader loader = RenderElement.class.getClassLoader();
        initializerInterface = Class.forName("net.neoforged.fml.earlydisplay.RenderElement$Initializer", false, loader);
        rendererInterface = Class.forName("net.neoforged.fml.earlydisplay.RenderElement$Renderer", false, loader);
        if (!initializerInterface.isInterface() || !Supplier.class.isAssignableFrom(initializerInterface)
                || !rendererInterface.isInterface()) {
            throw new IllegalStateException("FML render adapter types changed");
        }
        Method callback = rendererInterface.getDeclaredMethod("accept", SimpleBufferBuilder.class,
                RenderElement.DisplayContext.class, int.class);
        if (callback.getReturnType() != void.class) throw new IllegalStateException("FML render callback changed");
        elementConstructor = RenderElement.class.getDeclaredConstructor(initializerInterface);
        if (!elementConstructor.trySetAccessible()) throw new IllegalAccessException("FML render constructor is unavailable");
        elementBufferField = checkedField(RenderElement.class, "bb", SimpleBufferBuilder.class);
    }

    private static Field checkedField(Class<?> owner, String name, Class<?> exactType) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        if (field.getType() != exactType || Modifier.isStatic(field.getModifiers()) || !field.trySetAccessible()) {
            throw new IllegalAccessException("FML field signature changed: " + name);
        }
        return field;
    }

    private void scheduleInstallation() {
        if (closed.get() || failed || hookInstalled) return;
        installation = nativeScheduler.schedule(this::tryInstall, 5, TimeUnit.MILLISECONDS);
    }

    @SuppressWarnings("unchecked")
    private void tryInstall() {
        if (closed.get() || failed || hookInstalled) return;
        boolean acquired = false;
        try {
            if (System.nanoTime() - startedNanos > 30_000_000_000L) {
                throw new IllegalStateException("FML hook initialization deadline exceeded");
            }
            ScheduledFuture<?> initializedFuture = (ScheduledFuture<?>) initializationFutureField.get(this);
            if (initializedFuture == null || !initializedFuture.isDone()) {
                scheduleInstallation();
                return;
            }
            // isDone above makes this a nonblocking failure check and publication barrier.
            initializedFuture.get();
            acquired = nativeRenderLock.tryAcquire();
            if (!acquired) {
                scheduleInstallation();
                return;
            }
            Object value = elementsField.get(this);
            if (!(value instanceof List<?> elements) || elements.isEmpty()
                    || elements.stream().anyMatch(element -> !(element instanceof RenderElement))) {
                throw new IllegalStateException("FML native elements are unavailable");
            }

            Object drawing = Proxy.newProxyInstance(rendererInterface.getClassLoader(),
                    new Class<?>[]{rendererInterface}, (proxy, method, arguments) -> {
                        if (method.getName().equals("accept") && arguments != null && arguments.length == 3) {
                            renderTail((RenderElement.DisplayContext) arguments[1]);
                            return null;
                        }
                        return proxyObjectMethod(proxy, method, arguments, "Menu Works original early renderer");
                    });
            Object initializer = Proxy.newProxyInstance(initializerInterface.getClassLoader(),
                    new Class<?>[]{initializerInterface}, (proxy, method, arguments) -> {
                        if (method.getName().equals("get") && method.getParameterCount() == 0) return drawing;
                        return proxyObjectMethod(proxy, method, arguments, "Menu Works original early initializer");
                    });
            RenderElement element = (RenderElement) elementConstructor.newInstance(initializer);
            adapterBuffer = (SimpleBufferBuilder) elementBufferField.get(element);
            ((List<RenderElement>) elements).add(element);
            hookInstalled = true;
            LOG.info("The Menu Works installed original early render tail for FML {}", earlyDisplayVersion);
        } catch (Exception | LinkageError failure) {
            fail("Pinned FML bootstrap adapter failed; native loading retained", "", failure);
            publish("hook-failed");
        } finally {
            if (acquired) nativeRenderLock.release();
        }
    }

    private static Object proxyObjectMethod(Object proxy, Method method, Object[] arguments, String label) {
        return switch (method.getName()) {
            case "toString" -> label;
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> arguments != null && arguments.length == 1 && proxy == arguments[0];
            default -> throw new UnsupportedOperationException("Unexpected FML render adapter method");
        };
    }

    /** Runs after stock elements on the actual native render-context thread. */
    private void renderTail(RenderElement.DisplayContext context) {
        synchronized (frameMutex) {
            if (closed.get()) return;
            boolean early = !handoffStarted;
            if (early) nativeEarlyFrames++;
            else nativeHandoffFrames++;
            long frameStart = System.nanoTime();
            boolean custom = false;
            String failingReference = "";
            try {
                sampleNativeProgress();
                if (!failed && resources != null && resources.ready.isDone()) {
                    failingReference = resources.failureReference();
                    resources.ready.join();
                    failingReference = "";
                    if (renderer == null) {
                        renderer = new BootstrapRenderer(resources.layout(), resources.assets());
                        textureStartedNanos = System.nanoTime();
                    }
                    if (!renderer.ready() && System.nanoTime() - textureStartedNanos > 8_000_000_000L) {
                        throw new IllegalStateException("Bootstrap texture preparation deadline exceeded");
                    }
                    custom = renderer.draw(context.scaledWidth(), context.scaledHeight(), lastProgress,
                            determinate, actualStatus, fadeAlpha);
                    if (custom) {
                        status = "Original bootstrap scene; actual FML startup state";
                        if (early) {
                            customEarlyFrames++;
                            int frame = renderer.animationFrame();
                            if (frame >= 0 && frame < 120) earlyAnimationFrames.set(frame);
                            if (firstCustomEpochMillis == 0) firstCustomEpochMillis = System.currentTimeMillis();
                        } else customHandoffFrames++;
                    }
                }
            } catch (RuntimeException | LinkageError failure) {
                fail("Bootstrap scene unavailable; native loading retained", failingReference, failure);
                disposeDecoration();
            } finally {
                maxRenderNanos = Math.max(maxRenderNanos, System.nanoTime() - frameStart);
            }
            if (early && custom && (customEarlyFrames == 1 || customEarlyFrames == 3)) {
                publish(customEarlyFrames == 1 ? "first-custom-early-frame" : "custom-early-ready");
            }
            if (early && custom && !settledEvidenceSent && customEarlyFrames >= 10) {
                settledEvidenceSent = true;
                publish("settled-custom-early-frame");
            }
            // A failure screenshot waits for several real native frames, with no game delay.
            if (early && failed && !failureEvidenceSent && nativeEarlyFrames >= 3) {
                failureEvidenceSent = true;
                publish("native-fallback-ready");
            }
        }
    }

    private void sampleNativeProgress() {
        List<ProgressMeter> meters = StartupNotificationManager.getCurrentProgress();
        ProgressMeter selected = null;
        for (int index = meters.size() - 1; index >= 0; index--) {
            ProgressMeter candidate = meters.get(index);
            if (candidate.steps() > 0 && Float.isFinite(candidate.progress())) {
                selected = candidate;
                break;
            }
        }
        if (selected != null) {
            meterName = bounded(selected.name(), 160);
            meterCurrent = selected.current();
            meterSteps = selected.steps();
            lastProgress = Math.max(0, Math.min(1, meterCurrent / (float) meterSteps));
            determinate = true;
            String label = selected.label() == null ? "" : selected.label().getText();
            actualStatus = bounded(label == null || label.isBlank() ? meterName : label, 256);
            progressSource = "StartupNotificationManager.getCurrentProgress(): active meter, not overall launch";
        } else {
            determinate = false;
            lastProgress = 0;
            meterCurrent = meterSteps = 0;
            meterName = "";
            var messages = StartupNotificationManager.getMessages();
            actualStatus = messages.isEmpty() ? "Waiting for NeoForge startup status"
                    : bounded(messages.getFirst().message().getText(), 256);
            progressSource = "StartupNotificationManager: no determinate meter";
        }
    }

    private static String bounded(String value, int maximum) {
        if (value == null) return "";
        String clean = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        return clean.length() <= maximum ? clean : clean.substring(0, maximum - 3) + "...";
    }

    /** The public path is used by NeoForge's later overlay; the early loop uses the tail adapter. */
    @Override public void render(int alpha) {
        fadeAlpha = Math.max(0, Math.min(255, alpha));
        super.render(alpha);
    }

    @Override public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title,
                                               LongSupplier monitor) {
        handoffStarted = true;
        handoffStartedEpochMillis = System.currentTimeMillis();
        publish("handoff-started");
        long handle = super.setupMinecraftWindow(width, height, title, monitor);
        handedOff = true;
        handoffEpochMillis = System.currentTimeMillis();
        publish("handed-off");
        return handle;
    }

    /**
     * The inherited implementation calls Module.addReads on getClass().getModule() from FML's
     * own module, which is caller-sensitive when subclassed. This bridge performs the read edge
     * from our own module and asks the stock NeoForge overlay to use the existing native window.
     */
    @Override public void updateModuleReads(ModuleLayer layer) {
        try {
            Module neoForge = layer.findModule("neoforge").orElseThrow();
            BootstrapWindow.class.getModule().addReads(neoForge);
            Class<?> overlay = Class.forName(neoForge, "net.neoforged.neoforge.client.loading.NeoForgeLoadingOverlay");
            if (overlay == null) throw new ClassNotFoundException("Native NeoForge loading overlay");
            overlayFactory = overlay.getMethod("newInstance", Supplier.class, Supplier.class,
                    Consumer.class, DisplayWindow.class);
            if (!Modifier.isStatic(overlayFactory.getModifiers())) {
                throw new NoSuchMethodException("Native overlay factory must be static");
            }
        } catch (ReflectiveOperationException | RuntimeException failure) {
            fail("Native NeoForge overlay handoff is unavailable", "", failure);
            publish("handoff-unavailable");
            throw new IllegalStateException("The Menu Works could not obtain the stock NeoForge overlay", failure);
        }
    }

    @Override @SuppressWarnings("unchecked")
    public <T> Supplier<T> loadingOverlay(Supplier<?> minecraft, Supplier<?> reload,
                                         Consumer<Optional<Throwable>> finish, boolean fade) {
        try {
            if (overlayFactory == null) throw new IllegalStateException("Native overlay factory was not initialized");
            return (Supplier<T>) overlayFactory.invoke(null, minecraft, reload, finish, this);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            throw new IllegalStateException("The Menu Works native overlay handoff failed", failure);
        }
    }

    private void fail(String explanation, String logicalReference, Throwable failure) {
        if (failed) return;
        failed = true;
        status = explanation;
        failureReference = bounded(logicalReference, 256);
        Throwable cause = failure;
        for (int depth = 0; depth < 8 && cause.getCause() != null && cause.getCause() != cause; depth++) cause = cause.getCause();
        failureType = cause.getClass().getSimpleName();
        // Do not log arbitrary decoder exception text containing user asset paths.
        LOG.warn("{} ({}, reference={})", explanation, failure.getClass().getSimpleName(), failureReference);
        if (resources != null && renderer == null) resources.close();
    }

    private void disposeDecoration() {
        if (renderer != null) {
            try { renderer.close(); }
            catch (RuntimeException | LinkageError failure) { LOG.warn("Bootstrap GL cleanup failed: {}", failure.getClass().getSimpleName()); }
            renderer = null;
        }
        if (resources != null) resources.close();
    }

    private void publish(String event) {
        if (evidence == null) return;
        Map<String, Object> snapshot = new LinkedHashMap<>(diagnostics());
        snapshot.put("event", event);
        snapshot.put("epochMillis", System.currentTimeMillis());
        evidence.publish(Map.copyOf(snapshot));
    }

    /** Primitive/bounded values only, safe to inspect from the CI observer or normal client. */
    public Map<String, Object> diagnostics() {
        synchronized (frameMutex) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("providerName", name());
        result.put("providerClass", BootstrapWindow.class.getName());
        result.put("phase", closed.get() ? "closed" : handoffStarted ? "handoff" : "early");
        result.put("scenePhase", "BOOTSTRAP");
        result.put("expectedFmlEarlyDisplay", EXPECTED_FML);
        result.put("fmlEarlyDisplayVersion", earlyDisplayVersion);
        result.put("initialized", initialized);
        result.put("initializationCount", INITIALIZATIONS.get());
        result.put("providerInstanceId", Integer.toHexString(System.identityHashCode(this)));
        result.put("hookInstalled", hookInstalled);
        result.put("failed", failed);
        result.put("status", status);
        result.put("failureReference", failureReference);
        result.put("failureType", failureType);
        result.put("handoffStarted", handoffStarted);
        result.put("handedOff", handedOff);
        result.put("nativeEarlyFrames", nativeEarlyFrames);
        result.put("customEarlyFrames", customEarlyFrames);
        result.put("earlyAnimationFrames", earlyAnimationFrames.stream().boxed().toList());
        result.put("distinctEarlyAnimationFrames", earlyAnimationFrames.cardinality());
        result.put("nativeHandoffFrames", nativeHandoffFrames);
        result.put("customHandoffFrames", customHandoffFrames);
        result.put("lastProgress", lastProgress);
        result.put("progressDeterminate", determinate);
        result.put("progressSource", progressSource);
        result.put("lastStatus", actualStatus);
        result.put("renderedStatus", actualStatus);
        result.put("meterName", meterName);
        result.put("meterCurrent", meterCurrent);
        result.put("meterSteps", meterSteps);
        result.put("initializedEpochMillis", initializedEpochMillis);
        result.put("firstCustomEpochMillis", firstCustomEpochMillis);
        result.put("handoffStartedEpochMillis", handoffStartedEpochMillis);
        result.put("handoffEpochMillis", handoffEpochMillis);
        result.put("closedEpochMillis", closedEpochMillis);
        result.put("maxRenderNanos", maxRenderNanos);
        result.put("retainedBytes", resources == null ? 0 : resources.retainedBytes());
        result.put("queuedAssetRequests", resources == null ? 0 : resources.queuedRequests());
        result.put("resourceLoad", resources == null ? Map.of() : resources.diagnostics());
        BootstrapRenderer activeRenderer = renderer;
        result.put("nativePixelBytes", activeRenderer == null ? 0 : activeRenderer.nativePixelBytes());
        result.put("gpuBytes", activeRenderer == null ? 0 : activeRenderer.gpuBytes());
        result.put("animationFrame", activeRenderer == null ? -1 : activeRenderer.animationFrame());
        result.put("maxUploadAndDrawNanos", activeRenderer == null ? 0 : activeRenderer.maxStepNanos());
        AssetLoader.Limits limits = AssetLoader.Limits.defaults();
        result.put("assetBounds", Map.of("encodedBytesEach", limits.maxEncodedBytes(),
                "framesEach", limits.maxFrames(), "decodedBytesEach", limits.maxDecodedBytes(),
                "decodedBytesTotal", limits.maxRetainedBytes(), "decodeDeadlineMillis", limits.timeoutMillis(),
                "textureBytesTotal", 64L * 1024 * 1024, "framebufferPixels", 4 * 1024 * 1024));
        result.putAll(origin);
        result.putIfAbsent("codeSourceURL", "");
        result.putIfAbsent("originPath", "");
        result.putIfAbsent("originSha256", "");
        result.putIfAbsent("originBytes", 0L);
        result.put("evidenceEnabled", evidence != null && evidence.enabled());
        result.put("evidenceError", evidence == null ? "" : evidence.error());
        return Map.copyOf(result);
        }
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        synchronized (frameMutex) {
            if (installation != null) installation.cancel(false);
            disposeDecoration();
            if (adapterBuffer != null) {
                adapterBuffer.close();
                adapterBuffer = null;
            }
            closedEpochMillis = System.currentTimeMillis();
            publish("closed");
        }
        try { super.close(); }
        finally { if (io != null) io.shutdown(); }
    }
}
