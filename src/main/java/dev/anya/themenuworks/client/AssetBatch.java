package dev.anya.themenuworks.client;

import dev.anya.themenuworks.assets.AssetLoader;
import dev.anya.themenuworks.assets.DecodedAsset;
import dev.anya.themenuworks.layout.Layout;
import java.util.*;
import java.util.concurrent.*;

/** One finite load transaction. Failed/stale results cannot retain decoded frames. */
final class AssetBatch implements AutoCloseable {
    final Map<String, DecodedAsset> decoded = new LinkedHashMap<>();
    final CompletableFuture<Void> ready;
    private boolean closed;
    private CompletableFuture<DecodedAsset> active;

    AssetBatch(AssetLoader loader, Layout layout) {
        Set<String> refs = new LinkedHashSet<>();
        layout.elements.stream().filter(e -> e.visible).forEach(e -> {
            if (!e.asset.isBlank()) refs.add(e.asset);
            if (!e.hoverAsset.isBlank()) refs.add(e.hoverAsset);
        });
        CompletableFuture<Void> sequence = CompletableFuture.completedFuture(null);
        for (String ref : refs) sequence = sequence.thenCompose(ignored -> acquire(loader, ref));
        ready = sequence.orTimeout(8, TimeUnit.SECONDS);
        ready.whenComplete((v, error) -> { if (error != null) close(); });
    }

    private synchronized CompletableFuture<Void> acquire(AssetLoader loader, String ref) {
        if (closed) return CompletableFuture.failedFuture(new CancellationException());
        active = loader.load(ref);
        return active.thenAccept(asset -> {
            synchronized (this) {
                if (closed) asset.close();
                else decoded.put(ref, asset);
            }
        });
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        if (active != null && !active.isDone()) active.cancel(true);
        decoded.values().forEach(DecodedAsset::close);
        decoded.clear();
    }
}
