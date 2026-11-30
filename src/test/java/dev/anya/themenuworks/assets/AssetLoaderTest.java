package dev.anya.themenuworks.assets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class AssetLoaderTest {
    @TempDir Path temporary;

    @Test
    void pngPixelsAndOwnershipAreExact() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        Files.createDirectories(assets.resolve("local"));
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        int[] expected = {0, 0xffff007f, 0x8000ff00, 0xff102030};
        image.setRGB(0, 0, 2, 2, expected, 0, 2);
        ImageIO.write(image, "png", assets.resolve("local/example.png").toFile());
        try (AssetLoader loader = new AssetLoader(assets)) {
            DecodedAsset decoded = loader.load("local/example.png").get(5, TimeUnit.SECONDS);
            assertEquals(2, decoded.width());
            assertEquals(2, decoded.height());
            assertEquals(1, decoded.frameCount());
            assertArrayEquals(expected, decoded.frame(0).pixels());
            assertEquals(16, loader.retainedBytes());
            decoded.close();
            decoded.close();
            assertEquals(0, loader.retainedBytes());
            assertThrows(IllegalStateException.class, () -> decoded.frame(0));
        }
    }

    @Test
    void shippedWideButtonDimensionsFitWithoutUnboundedPixels() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        writePng(assets.resolve("wide-button.png"), 2172, 235);
        try (AssetLoader loader = new AssetLoader(assets);
             DecodedAsset decoded = loader.load("wide-button.png").get(5, TimeUnit.SECONDS)) {
            assertEquals(2172, decoded.width());
            assertEquals(235, decoded.height());
            assertEquals(2172L * 235 * 4, decoded.residentBytes());
        }
    }

    @Test
    void missingCorruptUnsupportedAndEscapingReferencesFailClosed() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        Files.writeString(assets.resolve("corrupt.gif"), "not a GIF");
        writePng(temporary.resolve("outside.png"), 1, 1);
        Files.createSymbolicLink(assets.resolve("escape.png"), temporary.resolve("outside.png"));
        try (AssetLoader loader = new AssetLoader(assets)) {
            for (String reference : List.of("missing.png", "corrupt.gif", "../outside.png",
                    temporary.resolve("outside.png").toString(), "https://example.invalid/a.png",
                    "builtin:untrusted.gif", "escape.png", "..\\outside.png", "")) {
                assertThrows(ExecutionException.class, () -> loader.load(reference).get(5, TimeUnit.SECONDS), reference);
                assertEquals(0, loader.retainedBytes());
            }
            assertThrows(ExecutionException.class, () -> loader.load(null).get(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void byteDimensionsCanvasAndFrameCountCapsRejectBeforeRetainingPixels() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        writePng(assets.resolve("too-wide.png"), 9, 1);
        Files.write(assets.resolve("too-many-bytes.png"), new byte[1025]);
        Files.write(assets.resolve("too-many-frames.gif"), gif(4, 3, 0,
                new GFrame(0, 0, 4, 3, 1, 5, 1),
                new GFrame(0, 0, 4, 3, 2, 5, 1),
                new GFrame(0, 0, 4, 3, 3, 5, 1)));
        Files.write(assets.resolve("too-large-canvas.gif"), gif(9, 3, 0,
                new GFrame(0, 0, 1, 1, 1, 5, 1)));
        AssetLoader.Limits limits = new AssetLoader.Limits(1024, 8, 8, 64, 2, 256, 512, 1500, 2);
        try (AssetLoader loader = new AssetLoader(assets, limits)) {
            for (String reference : List.of("too-wide.png", "too-many-bytes.png", "too-many-frames.gif", "too-large-canvas.gif")) {
                assertThrows(ExecutionException.class, () -> loader.load(reference).get(5, TimeUnit.SECONDS), reference);
                assertEquals(0, loader.retainedBytes(), "Failed decodes must release partial-frame reservations");
            }
        }
    }

    @Test
    void aggregateBudgetIsReleasedOnlyWhenOwnersClose() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        writePng(assets.resolve("small.png"), 4, 4);
        AssetLoader.Limits limits = new AssetLoader.Limits(1024, 8, 8, 64, 2, 256, 128, 1500, 2);
        try (AssetLoader loader = new AssetLoader(assets, limits)) {
            DecodedAsset first = loader.load("small.png").get(5, TimeUnit.SECONDS);
            DecodedAsset second = loader.load("small.png").get(5, TimeUnit.SECONDS);
            assertEquals(128, loader.retainedBytes());
            assertThrows(ExecutionException.class, () -> loader.load("small.png").get(5, TimeUnit.SECONDS));
            assertEquals(128, loader.retainedBytes());
            first.close();
            try (DecodedAsset replacement = loader.load("small.png").get(5, TimeUnit.SECONDS)) {
                assertEquals(128, loader.retainedBytes());
                assertFalse(replacement.isClosed());
            }
            second.close();
            assertEquals(0, loader.retainedBytes());
        }
    }

    @Test
    void gifCompositesOffsetsTransparencyPreviousAndBackgroundDisposal() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        byte[] originalFixture = gif(4, 3, 0,
                new GFrame(0, 0, 4, 3, 1, 5, 1),
                new GFrame(1, 0, 2, 2, 2, 7, 3),
                new GFrame(0, 2, 1, 1, 3, 9, 2),
                new GFrame(3, 2, 1, 1, 2, 11, 1));
        Files.write(assets.resolve("original-disposal-fixture.gif"), originalFixture);
        try (AssetLoader loader = new AssetLoader(assets);
             DecodedAsset decoded = loader.load("original-disposal-fixture.gif").get(5, TimeUnit.SECONDS)) {
            assertEquals(4, decoded.width());
            assertEquals(3, decoded.height());
            assertEquals(4, decoded.frameCount());
            assertEquals(192, decoded.residentBytes());
            assertEquals(0xffff0000, decoded.frame(0).pixels()[1]);
            assertEquals(0xff00ff00, decoded.frame(1).pixels()[1]);
            assertEquals(0xffff0000, decoded.frame(2).pixels()[1], "restore-to-previous must restore red");
            assertEquals(0xff0000ff, decoded.frame(2).pixels()[8]);
            assertEquals(0, decoded.frame(3).pixels()[8], "restore-to-background must clear transparent background");
            assertEquals(0xff00ff00, decoded.frame(3).pixels()[11]);
            assertEquals(320, decoded.durationMillis());
            assertEquals(0, decoded.totalPasses());
            assertEquals(0, decoded.frameIndex(-5));
            assertEquals(0, decoded.frameIndex(49));
            assertEquals(1, decoded.frameIndex(50));
            assertEquals(1, decoded.frameIndex(119));
            assertEquals(2, decoded.frameIndex(120));
            assertEquals(3, decoded.frameIndex(210));
            assertEquals(0, decoded.frameIndex(320));
        }
    }

    @Test
    void finiteGifLoopsStopOnFinalFrameAndVeryShortDelaysAreBounded() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        Files.write(assets.resolve("finite.gif"), gif(1, 1, 1,
                new GFrame(0, 0, 1, 1, 1, 0, 1), new GFrame(0, 0, 1, 1, 2, 1, 1)));
        try (AssetLoader loader = new AssetLoader(assets);
             DecodedAsset decoded = loader.load("finite.gif").get(5, TimeUnit.SECONDS)) {
            assertEquals(20, decoded.frame(0).delayMillis());
            assertEquals(20, decoded.frame(1).delayMillis());
            assertEquals(2, decoded.totalPasses());
            assertEquals(0, decoded.frameIndex(40));
            assertEquals(1, decoded.frameIndex(80));
            assertEquals(1, decoded.frameIndex(Long.MAX_VALUE));
        }
    }

    @Test
    void slowIoCompletesFutureByDeadlineAndCancelsBoundedWork() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch finishRead = new CountDownLatch(1);
        CountDownLatch streamClosed = new CountDownLatch(1);
        AssetLoader.Limits limits = new AssetLoader.Limits(1024, 8, 8, 64, 2, 256, 512, 100, 1);
        try (AssetLoader loader = new AssetLoader(temporary, limits, () -> new InputStream() {
            @Override public int read() throws IOException {
                entered.countDown();
                try {
                    if (!finishRead.await(5, TimeUnit.SECONDS)) throw new IOException("Fixture wait expired");
                    return -1;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Fixture read cancelled", interrupted);
                }
            }
            @Override public void close() { streamClosed.countDown(); }
        })) {
            CompletableFuture<DecodedAsset> slow = loader.load("builtin:orbit.gif");
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            CompletableFuture<DecodedAsset> queued = loader.load("builtin:orbit.gif");
            assertTrue(loader.queuedRequests() <= 1);
            ExecutionException failure = assertThrows(ExecutionException.class, () -> slow.get(3, TimeUnit.SECONDS));
            assertInstanceOf(TimeoutException.class, failure.getCause());
            assertThrows(ExecutionException.class, () -> queued.get(3, TimeUnit.SECONDS));
            assertEquals(0, loader.retainedBytes());
        } finally {
            finishRead.countDown();
        }
        // close() is non-blocking; use a bounded latch on actual closure rather than a fixed sleep.
        assertTrue(streamClosed.await(2, TimeUnit.SECONDS));
    }

    @Test
    void repeatedFailuresDoNotRetainPixelsOrGrowQueueAndCloseRejectsLoads() throws Exception {
        Path assets = Files.createDirectory(temporary.resolve("assets"));
        AssetLoader loader = new AssetLoader(assets);
        List<CompletableFuture<DecodedAsset>> failures = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            failures.add(loader.load("missing-" + i + ".png"));
            assertTrue(loader.queuedRequests() <= 8);
        }
        for (CompletableFuture<DecodedAsset> failure : failures) {
            assertThrows(ExecutionException.class, () -> failure.get(5, TimeUnit.SECONDS));
        }
        assertEquals(0, loader.retainedBytes());
        loader.close();
        loader.close();
        assertThrows(ExecutionException.class, () -> loader.load("missing.png").get(1, TimeUnit.SECONDS));
    }

    private static void writePng(Path destination, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        if (!ImageIO.write(image, "png", destination.toFile())) throw new IOException("PNG writer unavailable");
    }

    /** Original tiny test image generator, not an imported or third-party GIF fixture. */
    private record GFrame(int left, int top, int width, int height, int color, int delay, int disposal) { }

    private static byte[] gif(int width, int height, int repeats, GFrame... frames) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write("GIF89a".getBytes(StandardCharsets.US_ASCII));
        word(output, width);
        word(output, height);
        output.write(0x81); // Global four-color table.
        output.write(0); // Background index 0 is transparent in each frame.
        output.write(0);
        output.write(new byte[]{0, 0, 0, (byte) 255, 0, 0, 0, (byte) 255, 0, 0, 0, (byte) 255});
        output.write(new byte[]{0x21, (byte) 0xff, 11});
        output.write("NETSCAPE2.0".getBytes(StandardCharsets.US_ASCII));
        output.write(3);
        output.write(1);
        word(output, repeats);
        output.write(0);
        for (GFrame frame : frames) {
            output.write(new byte[]{0x21, (byte) 0xf9, 4, (byte) (frame.disposal * 4 + 1)});
            word(output, frame.delay);
            output.write(0); // Transparent color index.
            output.write(0);
            output.write(0x2c);
            word(output, frame.left);
            word(output, frame.top);
            word(output, frame.width);
            word(output, frame.height);
            output.write(0);
            output.write(2); // Minimum LZW code size.
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            int bits = 0;
            int count = 0;
            // A clear code before every literal keeps all codes three bits wide.
            for (int pixel = 0; pixel < frame.width * frame.height; pixel++) {
                for (int code : new int[]{4, frame.color}) {
                    bits |= code << count;
                    count += 3;
                    while (count >= 8) {
                        packed.write(bits & 255);
                        bits >>>= 8;
                        count -= 8;
                    }
                }
            }
            bits |= 5 << count; // End code.
            count += 3;
            while (count > 0) {
                packed.write(bits & 255);
                bits >>>= 8;
                count -= 8;
            }
            byte[] bytes = packed.toByteArray();
            for (int offset = 0; offset < bytes.length; offset += 255) {
                int length = Math.min(255, bytes.length - offset);
                output.write(length);
                output.write(bytes, offset, length);
            }
            output.write(0);
        }
        output.write(0x3b);
        return output.toByteArray();
    }

    private static void word(ByteArrayOutputStream output, int value) {
        output.write(value & 255);
        output.write(value >>> 8 & 255);
    }
}
