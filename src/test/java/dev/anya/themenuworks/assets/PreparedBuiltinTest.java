package dev.anya.themenuworks.assets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class PreparedBuiltinTest {
    @TempDir Path temporary;

    @Test void bootstrapPreparedPixelsMatchTheUnchangedGifExactly() throws Exception {
        try (AssetLoader normal = new AssetLoader(temporary);
             AssetLoader bootstrap = AssetLoader.forBootstrap(temporary);
             DecodedAsset gif = normal.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS);
             DecodedAsset ready = bootstrap.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS)) {
            assertEquals(128, ready.width()); assertEquals(128, ready.height());
            assertEquals(12, ready.frameCount()); assertEquals(gif.totalPasses(), ready.totalPasses());
            assertEquals(786432, ready.residentBytes());
            for (int frame = 0; frame < ready.frameCount(); frame++) {
                assertEquals(gif.frame(frame).delayMillis(), ready.frame(frame).delayMillis());
                assertArrayEquals(gif.frame(frame).pixels(), ready.frame(frame).pixels());
            }
            assertEquals("prepared-shipped-orbit", bootstrap.diagnostics().get("decoder"));
            assertEquals(1500L, bootstrap.diagnostics().get("deadlineMillis"));
            ready.close(); assertEquals(0, bootstrap.retainedBytes());
        }
    }

    @Test void missingTruncatedAndCorruptPreparedDataFailWithoutKeepingPixels() throws Exception {
        byte[] valid = prepared();
        byte[] damagedPixel = valid.clone(); damagedPixel[damagedPixel.length - 1] ^= 1;
        byte[] wrongSource = valid.clone(); wrongSource[4] ^= 1;
        for (byte[] bad : new byte[][]{new byte[0], Arrays.copyOf(valid, valid.length - 1), damagedPixel, wrongSource}) {
            try (AssetLoader loader = injected(bad, AssetLoader.Limits.defaults())) {
                assertThrows(ExecutionException.class, () -> loader.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS));
                assertEquals(0, loader.retainedBytes());
            }
        }
        try (AssetLoader loader = new AssetLoader(temporary, AssetLoader.Limits.defaults(), () -> null, true)) {
            assertThrows(ExecutionException.class, () -> loader.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS));
            assertEquals(0, loader.retainedBytes());
        }
    }

    @Test void preparedPixelsRespectExistingByteFrameAndMemoryCaps() throws Exception {
        byte[] valid = prepared();
        var d = AssetLoader.Limits.defaults();
        AssetLoader.Limits[] limits = {
                new AssetLoader.Limits(1024, 4096, 2048, d.maxPixels(), 120, d.maxDecodedBytes(), d.maxRetainedBytes(), 1500, 8),
                new AssetLoader.Limits(d.maxEncodedBytes(), 4096, 2048, d.maxPixels(), 2, d.maxDecodedBytes(), d.maxRetainedBytes(), 1500, 8),
                new AssetLoader.Limits(d.maxEncodedBytes(), 4096, 2048, d.maxPixels(), 120, 65536, d.maxRetainedBytes(), 1500, 8),
                new AssetLoader.Limits(d.maxEncodedBytes(), 4096, 2048, d.maxPixels(), 120, d.maxDecodedBytes(), 65536, 1500, 8)
        };
        for (var bound : limits) {
            try (AssetLoader loader = injected(valid, bound)) {
                assertThrows(ExecutionException.class, () -> loader.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS));
                assertEquals(0, loader.retainedBytes());
            }
        }
        byte[] wrongDelay = valid.clone();
        ByteBuffer.wrap(wrongDelay).putInt(84, 0);
        System.arraycopy(MessageDigest.getInstance("SHA-256").digest(Arrays.copyOfRange(wrongDelay, 68, wrongDelay.length)), 0, wrongDelay, 36, 32);
        try (AssetLoader loader = injected(wrongDelay, d)) {
            assertThrows(ExecutionException.class, () -> loader.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS));
            assertEquals(0, loader.retainedBytes(), "Reservations must be released on a late validation failure");
        }
    }

    @Test void bootstrapUserFilesStillUseTheBoundedGifDecoder() throws Exception {
        try (InputStream original = AssetLoader.class.getResourceAsStream("/assets/themenuworks/demo/orbit.gif")) {
            assertNotNull(original); Files.copy(original, temporary.resolve("local.gif"));
        }
        try (AssetLoader bootstrap = AssetLoader.forBootstrap(temporary);
             DecodedAsset local = bootstrap.load("local.gif").get(3, TimeUnit.SECONDS)) {
            assertEquals(12, local.frameCount());
            assertEquals("imageio", bootstrap.diagnostics().get("decoder"));
            assertEquals(1500L, bootstrap.diagnostics().get("deadlineMillis"));
        }
    }

    @Test void aQueuedPreparedRequestStillExpiresWithoutWaitingForTheWorker() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1), streamClosed = new CountDownLatch(1);
        var d = AssetLoader.Limits.defaults();
        var shortBudget = new AssetLoader.Limits(d.maxEncodedBytes(), 4096, 2048, d.maxPixels(), 120,
                d.maxDecodedBytes(), d.maxRetainedBytes(), 100, 1);
        try (AssetLoader loader = new AssetLoader(temporary, shortBudget, () -> new InputStream() {
            @Override public int read() throws IOException {
                entered.countDown();
                long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (System.nanoTime() < limit) {
                    try { if (release.await(50, TimeUnit.MILLISECONDS)) return -1; }
                    catch (InterruptedException ignored) { /* Controlled non-cooperative fixture, released in finally. */ }
                }
                throw new IOException("Finite fixture guard expired");
            }
            @Override public void close() { streamClosed.countDown(); }
        }, true)) {
            var blocked = loader.load("builtin:orbit.gif");
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            var queued = loader.load("builtin:orbit.gif");
            ExecutionException failure = assertThrows(ExecutionException.class, () -> queued.get(3, TimeUnit.SECONDS));
            assertInstanceOf(TimeoutException.class, failure.getCause());
            // Future.get may wake before its completion listeners finish publishing diagnostics.
            long publishedBy = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            while (loader.diagnostics().get("failureStage").equals("") && System.nanoTime() < publishedBy) Thread.sleep(1);
            assertEquals(false, loader.diagnostics().get("workerStarted"));
            assertEquals("queued", loader.diagnostics().get("failureStage"));
            assertTrue(blocked.isCompletedExceptionally());
            assertEquals(0, loader.retainedBytes());
        } finally { release.countDown(); }
        assertTrue(streamClosed.await(2, TimeUnit.SECONDS));
    }

    private byte[] prepared() throws IOException {
        try (InputStream input = AssetLoader.class.getResourceAsStream("/assets/themenuworks/demo/orbit.frames")) {
            assertNotNull(input); return input.readAllBytes();
        }
    }
    private AssetLoader injected(byte[] bytes, AssetLoader.Limits limits) {
        return new AssetLoader(temporary, limits, () -> new ByteArrayInputStream(bytes), true);
    }
}
