package dev.anya.themenuworks.bootstrap;

import dev.anya.themenuworks.assets.AssetLoader;
import dev.anya.themenuworks.assets.DecodedAsset;
import dev.anya.themenuworks.layout.Layout;
import dev.anya.themenuworks.layout.LayoutIO;
import dev.anya.themenuworks.layout.Phase;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** An early-service-safe, bounded load transaction; no Minecraft or OpenGL access. */
final class BootstrapResources implements AutoCloseable {
    private final AssetLoader loader;
    private final Map<String, DecodedAsset> decoded = new LinkedHashMap<>();
    private CompletableFuture<DecodedAsset> active;
    private boolean closed;
    private volatile Layout layout;
    private volatile String message = "Reading bootstrap layout";
    private volatile String failureReference = "bootstrap-layout.json";
    private final long startedNanos = System.nanoTime();
    private volatile long layoutStartedNanos, layoutFinishedNanos, finishedNanos;
    final CompletableFuture<Void> ready;

    BootstrapResources(Path directory, Executor executor) {
        loader = AssetLoader.forBootstrap(directory.resolve("assets"));
        CompletableFuture<LayoutIO.LoadResult> configuration = CompletableFuture.supplyAsync(
                () -> {
                    layoutStartedNanos = System.nanoTime();
                    try { return new LayoutIO(directory, Phase.BOOTSTRAP).load(); }
                    finally { layoutFinishedNanos = System.nanoTime(); }
                }, executor).orTimeout(2, TimeUnit.SECONDS);
        ready = configuration.thenCompose(result -> {
            message = result.message();
            if (!result.valid()) {
                throw new CompletionException(new IllegalArgumentException("Invalid bootstrap layout"));
            }
            Layout loaded = result.layout();
            if (loaded.phase != Phase.BOOTSTRAP) {
                throw new CompletionException(new IllegalArgumentException("Bootstrap layout phase mismatch"));
            }
            layout = loaded;
            Set<String> references = new LinkedHashSet<>();
            loaded.elements.stream().filter(element -> element.visible).forEach(element -> {
                if (!element.asset.isBlank()) references.add(element.asset);
                if (!element.hoverAsset.isBlank()) references.add(element.hoverAsset);
            });
            CompletableFuture<Void> sequence = CompletableFuture.completedFuture(null);
            for (String reference : references) {
                sequence = sequence.thenCompose(ignored -> acquire(reference));
            }
            return sequence;
        }).orTimeout(8, TimeUnit.SECONDS);
        ready.whenComplete((ignored, failure) -> {
            finishedNanos = System.nanoTime();
            if (failure != null) close();
        });
    }

    private synchronized CompletableFuture<Void> acquire(String reference) {
        if (closed) return CompletableFuture.failedFuture(new CancellationException());
        failureReference = reference;
        active = loader.load(reference);
        return active.thenAccept(asset -> {
            synchronized (this) {
                if (closed) asset.close();
                else decoded.put(reference, asset);
            }
        });
    }

    Layout layout() { return layout; }
    String message() { return message; }
    String failureReference() { return failureReference; }
    long retainedBytes() { return loader.retainedBytes(); }
    int queuedRequests() { return loader.queuedRequests(); }
    Map<String, Object> diagnostics() {
        return Map.of("layoutQueueNanos", layoutStartedNanos == 0 ? -1 : layoutStartedNanos - startedNanos,
                "layoutWorkNanos", layoutFinishedNanos == 0 ? -1 : layoutFinishedNanos - layoutStartedNanos,
                "transactionNanos", finishedNanos == 0 ? -1 : finishedNanos - startedNanos,
                "layoutDeadlineMillis", 2000, "transactionDeadlineMillis", 8000,
                "asset", loader.diagnostics());
    }

    synchronized Map<String, DecodedAsset> assets() {
        if (closed || !ready.isDone() || ready.isCompletedExceptionally() || ready.isCancelled()) {
            throw new IllegalStateException("Bootstrap assets are not ready");
        }
        return Map.copyOf(decoded);
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        if (active != null && !active.isDone()) active.cancel(true);
        decoded.values().forEach(DecodedAsset::close);
        decoded.clear();
        loader.close();
    }
}
