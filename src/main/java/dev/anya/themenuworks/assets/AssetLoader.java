package dev.anya.themenuworks.assets;

import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.event.IIOReadProgressListener;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStreamImpl;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Local-only, bounded decoder. A single daemon worker performs IO and ImageIO work; callers never
 * wait for it on the render thread. Deadlines also complete queued futures, so a bad/slow decoder
 * cannot hold the title menu hostage. Interrupt/abort are cooperative; bounded bytes/dimensions,
 * frame count, queue length and daemon thread count remain enforced if ImageIO is slow to stop.
 *
 * Retained-frame memory is budgeted across all results until close(). Temporary decode storage is
 * additionally bounded by encoded-byte and canvas limits. The budget does not include GPU memory.
 */
public final class AssetLoader implements AutoCloseable {
    public record Limits(int maxEncodedBytes, int maxStaticDimension, int maxGifDimension,
                         int maxPixels, int maxFrames, long maxDecodedBytes,
                         long maxRetainedBytes, long timeoutMillis, int maxQueued) {
        public Limits {
            if (maxEncodedBytes < 1 || maxStaticDimension < 1 || maxGifDimension < 1
                    || maxPixels < 1 || maxFrames < 1 || maxDecodedBytes < 4
                    || maxRetainedBytes < 4 || timeoutMillis < 1 || maxQueued < 1) {
                throw new IllegalArgumentException("Asset limits must be positive");
            }
        }
        public static Limits defaults() {
            return new Limits(8 * 1024 * 1024, 4096, 2048, 8 * 1024 * 1024,
                    120, 32L * 1024 * 1024, 64L * 1024 * 1024, 1500, 8);
        }
    }

    private static final String BUILTIN_REF = "builtin:orbit.gif";
    private static final String BUILTIN_RESOURCE = "/assets/themenuworks/demo/orbit.gif";
    private final Path assetsRoot;
    private final Limits limits;
    private final BuiltinSource builtinSource;
    private final ThreadPoolExecutor worker;
    private final ScheduledThreadPoolExecutor timer;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicLong retainedBytes = new AtomicLong();
    private final ConcurrentHashMap<CompletableFuture<DecodedAsset>, FutureTask<Void>> requests = new ConcurrentHashMap<>();
    private final Set<DecodedAsset> liveAssets = ConcurrentHashMap.newKeySet();

    public AssetLoader(Path assetsRoot) { this(assetsRoot, Limits.defaults()); }

    public AssetLoader(Path assetsRoot, Limits limits) {
        this(assetsRoot, limits, () -> AssetLoader.class.getResourceAsStream(BUILTIN_RESOURCE));
    }

    @FunctionalInterface
    interface BuiltinSource { InputStream open() throws IOException; }

    // Package-private injection lets hosted tests prove real deadline/cancellation behavior.
    AssetLoader(Path assetsRoot, Limits limits, BuiltinSource builtinSource) {
        this.assetsRoot = assetsRoot.toAbsolutePath().normalize();
        this.limits = limits;
        this.builtinSource = builtinSource;
        this.worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(limits.maxQueued()), runnable -> {
                    Thread thread = new Thread(runnable, "The Menu Works asset decoder");
                    thread.setDaemon(true);
                    return thread;
                }, new ThreadPoolExecutor.AbortPolicy());
        this.timer = new ScheduledThreadPoolExecutor(1, runnable -> {
            Thread thread = new Thread(runnable, "The Menu Works asset deadline");
            thread.setDaemon(true);
            return thread;
        });
        timer.setRemoveOnCancelPolicy(true);
        timer.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
    }

    public long retainedBytes() { return retainedBytes.get(); }
    public int queuedRequests() { return worker.getQueue().size(); }

    public CompletableFuture<DecodedAsset> load(String reference) {
        CompletableFuture<DecodedAsset> result = new CompletableFuture<>();
        if (closed.get()) {
            result.completeExceptionally(new IOException("Asset loader has been closed"));
            return result;
        }
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(limits.timeoutMillis());
        FutureTask<Void> task = new FutureTask<>(() -> {
            try {
                DecodedAsset decoded = decode(reference, deadline);
                if (closed.get() || !result.complete(decoded)) decoded.close();
            } catch (Throwable failure) {
                // Even an ImageIO provider error must leave a usable vanilla title screen.
                result.completeExceptionally(failure);
            }
            return null;
        });
        requests.put(result, task);
        try {
            ScheduledFuture<?> timeout = timer.schedule(() -> {
                if (result.completeExceptionally(new TimeoutException("Asset decode exceeded "
                        + limits.timeoutMillis() + " ms"))) {
                    task.cancel(true);
                    worker.remove(task);
                }
            }, limits.timeoutMillis(), TimeUnit.MILLISECONDS);
            result.whenComplete((value, failure) -> {
                timeout.cancel(false);
                requests.remove(result);
                if (result.isCancelled()) {
                    task.cancel(true);
                    worker.remove(task);
                }
            });
            worker.execute(task);
        } catch (RejectedExecutionException failure) {
            requests.remove(result);
            result.completeExceptionally(new IOException("Asset queue is full or closed", failure));
        }
        return result;
    }

    private DecodedAsset decode(String reference, long deadline) throws IOException, TimeoutException {
        checkDeadline(deadline);
        byte[] encoded;
        if (BUILTIN_REF.equals(reference)) {
            try (InputStream input = builtinSource.open()) {
                if (input == null) throw new IOException("Built-in demonstration asset is missing");
                encoded = readBounded(input, deadline);
            }
        } else {
            Path path = resolveLocal(reference);
            if (Files.size(path) > limits.maxEncodedBytes()) throw new IOException("Asset exceeds encoded-byte limit");
            try (InputStream input = Files.newInputStream(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
                encoded = readBounded(input, deadline);
            }
        }
        checkDeadline(deadline);
        if (encoded.length < 6) throw new IOException("Asset is empty or corrupt");
        try (ByteArrayImageInput input = new ByteArrayImageInput(encoded)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unsupported or corrupt image; use PNG, JPEG or GIF");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("png", "jpeg", "jpg", "gif").contains(format)) {
                    throw new IOException("Unsupported image format; use PNG, JPEG or GIF");
                }
                reader.setInput(input, false, false);
                reader.addIIOReadProgressListener(new DeadlineListener(reader, deadline));
                return format.equals("gif") ? decodeGif(reader, deadline) : decodeStatic(reader, deadline);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Canonical containment rejects traversal, URIs, absolute paths and symlink escapes. */
    private Path resolveLocal(String reference) throws IOException {
        if (reference == null || reference.isBlank() || reference.length() > 512
                || reference.indexOf(':') >= 0 || reference.indexOf('\\') >= 0
                || reference.indexOf('\0') >= 0) {
            throw new IOException("Asset must be a relative path inside the assets folder");
        }
        try {
            Path relative = Path.of(reference);
            if (relative.isAbsolute()) throw new IOException("Absolute asset paths are not allowed");
            for (Path segment : relative) {
                if (segment.toString().equals("..")) throw new IOException("Asset path traversal is not allowed");
            }
            Path root = assetsRoot.toRealPath();
            Path candidate = root.resolve(relative).normalize().toRealPath();
            if (!candidate.startsWith(root) || candidate.equals(root)
                    || !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Asset must be a regular file inside the assets folder");
            }
            return candidate;
        } catch (InvalidPathException failure) {
            throw new IOException("Invalid asset path", failure);
        }
    }

    private byte[] readBounded(InputStream input, long deadline) throws IOException, TimeoutException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(64 * 1024, limits.maxEncodedBytes()));
        byte[] buffer = new byte[16 * 1024];
        int total = 0;
        while (true) {
            checkDeadline(deadline);
            int count = input.read(buffer, 0, Math.min(buffer.length, limits.maxEncodedBytes() - total + 1));
            if (count < 0) return output.toByteArray();
            if (count == 0) continue;
            total += count;
            if (total > limits.maxEncodedBytes()) throw new IOException("Asset exceeds encoded-byte limit");
            output.write(buffer, 0, count);
        }
    }

    private DecodedAsset decodeStatic(ImageReader reader, long deadline) throws IOException, TimeoutException {
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        long frameBytes = validateDimensions(width, height, limits.maxStaticDimension());
        reserve(frameBytes);
        boolean transferred = false;
        try {
            checkDeadline(deadline);
            BufferedImage image = reader.read(0);
            checkDeadline(deadline);
            if (image == null || image.getWidth() != width || image.getHeight() != height) {
                throw new IOException("Image decode returned an invalid canvas");
            }
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            image.flush();
            DecodedAsset result = owned(width, height, List.of(new DecodedAsset.Frame(pixels, 1000)), 0, frameBytes);
            transferred = true;
            return result;
        } finally {
            if (!transferred) retainedBytes.addAndGet(-frameBytes);
        }
    }

    private DecodedAsset decodeGif(ImageReader reader, long deadline) throws IOException, TimeoutException {
        Node stream = tree(reader.getStreamMetadata(), "javax_imageio_gif_stream_1.0");
        Node logical = child(stream, "LogicalScreenDescriptor");
        int width = attributeInt(logical, "logicalScreenWidth", reader.getWidth(0));
        int height = attributeInt(logical, "logicalScreenHeight", reader.getHeight(0));
        long frameBytes = validateDimensions(width, height, limits.maxGifDimension());
        int backgroundIndex = attributeInt(child(stream, "GlobalColorTable"), "backgroundColorIndex", 0);
        int backgroundArgb = gifBackground(stream, backgroundIndex);
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        List<DecodedAsset.Frame> frames = new ArrayList<>();
        GifFrame previous = null;
        int[] restorePrevious = null;
        long reserved = 0;
        boolean transferred = false;
        int totalPasses = 1;
        try {
            for (int index = 0; index <= limits.maxFrames(); index++) {
                checkDeadline(deadline);
                int frameWidth;
                int frameHeight;
                try {
                    frameWidth = reader.getWidth(index);
                    frameHeight = reader.getHeight(index);
                } catch (IndexOutOfBoundsException done) {
                    break;
                }
                if (index == limits.maxFrames()) throw new IOException("GIF exceeds frame-count limit");
                validateDimensions(frameWidth, frameHeight, limits.maxGifDimension());
                if (frameBytes > limits.maxDecodedBytes() - reserved) {
                    throw new IOException("GIF exceeds decoded-memory limit");
                }
                Node metadata = tree(reader.getImageMetadata(index), "javax_imageio_gif_image_1.0");
                GifFrame info = gifFrame(metadata, frameWidth, frameHeight, backgroundArgb, backgroundIndex);
                if (info.left < 0 || info.top < 0 || info.width != frameWidth || info.height != frameHeight
                        || (long) info.left + info.width > width || (long) info.top + info.height > height) {
                    throw new IOException("GIF frame lies outside its logical canvas");
                }
                if (index == 0) {
                    clear(canvas, 0, 0, width, height, info.transparent ? 0 : backgroundArgb);
                    totalPasses = gifPasses(metadata);
                }
                if (previous != null) {
                    if (previous.disposal.equals("restoreToBackgroundColor")) {
                        clear(canvas, previous.left, previous.top, previous.width, previous.height, previous.clearArgb);
                    } else if (previous.disposal.equals("restoreToPrevious") && restorePrevious != null) {
                        canvas.setRGB(0, 0, width, height, restorePrevious, 0, width);
                    }
                }
                restorePrevious = info.disposal.equals("restoreToPrevious")
                        ? canvas.getRGB(0, 0, width, height, null, 0, width) : null;
                checkDeadline(deadline);
                BufferedImage frame = reader.read(index);
                checkDeadline(deadline);
                if (frame == null) throw new IOException("GIF frame decode failed");
                Graphics2D graphics = canvas.createGraphics();
                try {
                    graphics.setComposite(AlphaComposite.SrcOver);
                    graphics.drawImage(frame, info.left, info.top, null);
                } finally {
                    graphics.dispose();
                    frame.flush();
                }
                reserve(frameBytes);
                reserved += frameBytes;
                int[] pixels = canvas.getRGB(0, 0, width, height, null, 0, width);
                frames.add(new DecodedAsset.Frame(pixels, info.delayMillis));
                previous = info;
            }
            checkDeadline(deadline);
            if (frames.isEmpty()) throw new IOException("GIF contains no frames");
            DecodedAsset result = owned(width, height, frames, totalPasses, reserved);
            transferred = true;
            return result;
        } finally {
            canvas.flush();
            if (!transferred) retainedBytes.addAndGet(-reserved);
        }
    }

    private long validateDimensions(int width, int height, int maxDimension) throws IOException {
        if (width < 1 || height < 1 || width > maxDimension || height > maxDimension
                || (long) width * height > limits.maxPixels()) {
            throw new IOException("Image dimensions exceed the safe decode limit");
        }
        long bytes = (long) width * height * 4;
        if (bytes > limits.maxDecodedBytes()) throw new IOException("Image exceeds decoded-memory limit");
        return bytes;
    }

    private void reserve(long bytes) throws IOException {
        while (true) {
            long current = retainedBytes.get();
            if (bytes > limits.maxRetainedBytes() - current) {
                throw new IOException("Asset set exceeds retained-memory limit; close old assets first");
            }
            if (retainedBytes.compareAndSet(current, current + bytes)) return;
        }
    }

    private DecodedAsset owned(int width, int height, List<DecodedAsset.Frame> frames, int passes, long bytes) {
        DecodedAsset[] reference = new DecodedAsset[1];
        DecodedAsset decoded = new DecodedAsset(width, height, frames, passes, () -> {
            retainedBytes.addAndGet(-bytes);
            liveAssets.remove(reference[0]);
        });
        reference[0] = decoded;
        liveAssets.add(decoded);
        return decoded;
    }

    private void checkDeadline(long deadline) throws TimeoutException, IOException {
        if (closed.get() || Thread.currentThread().isInterrupted()) throw new IOException("Asset decode cancelled");
        if (System.nanoTime() - deadline >= 0) throw new TimeoutException("Asset decode deadline reached");
    }

    private static void clear(BufferedImage canvas, int left, int top, int width, int height, int argb) {
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.setColor(new java.awt.Color(argb, true));
            graphics.fillRect(left, top, width, height);
        } finally {
            graphics.dispose();
        }
    }

    private record GifFrame(int left, int top, int width, int height, String disposal,
                            int delayMillis, boolean transparent, int clearArgb) { }

    private static GifFrame gifFrame(Node metadata, int width, int height, int backgroundArgb, int backgroundIndex) {
        Node descriptor = child(metadata, "ImageDescriptor");
        Node control = child(metadata, "GraphicControlExtension");
        boolean transparent = attribute(control, "transparentColorFlag", "FALSE").equalsIgnoreCase("TRUE");
        int transparentIndex = attributeInt(control, "transparentColorIndex", -1);
        int clear = transparent && transparentIndex == backgroundIndex ? 0 : backgroundArgb;
        int delay = Math.max(20, Math.min(60_000, attributeInt(control, "delayTime", 10) * 10));
        return new GifFrame(attributeInt(descriptor, "imageLeftPosition", 0),
                attributeInt(descriptor, "imageTopPosition", 0),
                attributeInt(descriptor, "imageWidth", width), attributeInt(descriptor, "imageHeight", height),
                attribute(control, "disposalMethod", "none"), delay, transparent, clear);
    }

    private static int gifBackground(Node stream, int backgroundIndex) {
        Node colors = child(stream, "GlobalColorTable");
        if (colors == null) return 0;
        for (Node entry = colors.getFirstChild(); entry != null; entry = entry.getNextSibling()) {
            if (attributeInt(entry, "index", -1) == backgroundIndex) {
                return 0xff000000 | attributeInt(entry, "red", 0) << 16
                        | attributeInt(entry, "green", 0) << 8 | attributeInt(entry, "blue", 0);
            }
        }
        return 0;
    }

    private static int gifPasses(Node metadata) {
        Node extensions = child(metadata, "ApplicationExtensions");
        if (extensions == null) return 1;
        for (Node extension = extensions.getFirstChild(); extension != null; extension = extension.getNextSibling()) {
            if (!(extension instanceof javax.imageio.metadata.IIOMetadataNode entry)) continue;
            String app = attribute(entry, "applicationID", "");
            if (!(app.equals("NETSCAPE") || app.equals("ANIMEXTS"))) continue;
            Object data = entry.getUserObject();
            if (data instanceof byte[] bytes && bytes.length >= 3 && bytes[0] == 1) {
                int repeats = (bytes[1] & 255) | (bytes[2] & 255) << 8;
                return repeats == 0 ? 0 : repeats + 1;
            }
        }
        return 1;
    }

    private static Node tree(IIOMetadata metadata, String name) throws IOException {
        if (metadata == null) return null;
        try { return metadata.getAsTree(name); }
        catch (RuntimeException failure) { throw new IOException("Corrupt GIF metadata", failure); }
    }

    private static Node child(Node parent, String name) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeName().equals(name)) return node;
        }
        return null;
    }

    private static String attribute(Node node, String key, String fallback) {
        if (node == null) return fallback;
        NamedNodeMap attributes = node.getAttributes();
        Node value = attributes == null ? null : attributes.getNamedItem(key);
        return value == null ? fallback : value.getNodeValue();
    }

    private static int attributeInt(Node node, String key, int fallback) {
        try { return Integer.parseInt(attribute(node, key, Integer.toString(fallback))); }
        catch (NumberFormatException failure) { return fallback; }
    }

    private final class DeadlineListener implements IIOReadProgressListener {
        private final ImageReader reader;
        private final long deadline;
        DeadlineListener(ImageReader reader, long deadline) { this.reader = reader; this.deadline = deadline; }
        private void check() {
            if (closed.get() || Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0) reader.abort();
        }
        @Override public void sequenceStarted(ImageReader source, int minIndex) { check(); }
        @Override public void sequenceComplete(ImageReader source) { check(); }
        @Override public void imageStarted(ImageReader source, int imageIndex) { check(); }
        @Override public void imageProgress(ImageReader source, float percentageDone) { check(); }
        @Override public void imageComplete(ImageReader source) { check(); }
        @Override public void thumbnailStarted(ImageReader source, int imageIndex, int thumbnailIndex) { check(); }
        @Override public void thumbnailProgress(ImageReader source, float percentageDone) { check(); }
        @Override public void thumbnailComplete(ImageReader source) { check(); }
        @Override public void readAborted(ImageReader source) { }
    }

    /** Direct byte access avoids an additional full encoded-file cache in ImageIO. */
    private static final class ByteArrayImageInput extends ImageInputStreamImpl {
        private final byte[] bytes;
        ByteArrayImageInput(byte[] bytes) { this.bytes = bytes; }
        @Override public int read() throws IOException {
            checkClosed();
            bitOffset = 0;
            return streamPos >= bytes.length ? -1 : bytes[(int) streamPos++] & 255;
        }
        @Override public int read(byte[] target, int offset, int length) throws IOException {
            checkClosed();
            java.util.Objects.checkFromIndexSize(offset, length, target.length);
            bitOffset = 0;
            if (length == 0) return 0;
            if (streamPos >= bytes.length) return -1;
            int count = (int) Math.min(length, bytes.length - streamPos);
            System.arraycopy(bytes, (int) streamPos, target, offset, count);
            streamPos += count;
            return count;
        }
        @Override public long length() { return bytes.length; }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        requests.forEach((result, task) -> {
            result.completeExceptionally(new IOException("Asset loader has been closed"));
            task.cancel(true);
        });
        requests.clear();
        worker.shutdownNow();
        timer.shutdownNow();
        liveAssets.forEach(DecodedAsset::close);
    }
}
