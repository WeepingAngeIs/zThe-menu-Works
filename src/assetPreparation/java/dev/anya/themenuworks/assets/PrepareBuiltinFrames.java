package dev.anya.themenuworks.assets;

import com.google.gson.GsonBuilder;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Hosted build conversion of the unchanged original GIF, never a production service. */
public final class PrepareBuiltinFrames {
    private static final String EXPECTED = "e8c469b4e30336b3240b3e46431486f80d509c8ac532a823b893a17c218c6eed";

    public static void main(String[] args) throws Exception {
        require("true".equals(System.getenv("GITHUB_ACTIONS")) && args.length == 3, "Hosted preparation only");
        require(Runtime.version().feature() == 21, "Java 21 required");
        Path source = Path.of(args[0]), output = Path.of(args[1]), reportPath = Path.of(args[2]);
        byte[] original = Files.readAllBytes(source);
        byte[] originalHash = MessageDigest.getInstance("SHA-256").digest(original);
        require(original.length == 18910 && HexFormat.of().formatHex(originalHash).equals(EXPECTED), "Original shipped GIF differs");
        AssetLoader.Limits standard = AssetLoader.Limits.defaults();
        // Build-time conversion has its own finite budget; product deadlines are unchanged.
        AssetLoader.Limits buildOnly = new AssetLoader.Limits(standard.maxEncodedBytes(), standard.maxStaticDimension(),
                standard.maxGifDimension(), standard.maxPixels(), standard.maxFrames(), standard.maxDecodedBytes(),
                standard.maxRetainedBytes(), 10_000, standard.maxQueued());
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("scope", "Hosted asset-only preparation and exact pixel round trip; no game launch or screenshot");
        report.put("commit", System.getenv("GITHUB_SHA")); report.put("runId", System.getenv("GITHUB_RUN_ID"));
        report.put("sourceSha256", EXPECTED); report.put("sourceBytes", original.length);
        report.put("buildOnlyDecodeDeadlineMillis", buildOnly.timeoutMillis());
        report.put("productRequestDeadlineMillis", standard.timeoutMillis());
        try (AssetLoader loader = new AssetLoader(source.getParent(), buildOnly);
             DecodedAsset gif = loader.load("builtin:orbit.gif").get(12, TimeUnit.SECONDS)) {
            require(gif.width() == 128 && gif.height() == 128 && gif.frameCount() == 12
                    && gif.totalPasses() == 0 && gif.residentBytes() == 786432, "Unexpected original GIF metadata");
            report.put("imageIoTiming", loader.diagnostics());
            report.put("imageIoWorkerCpuNanos", workerCpuNanos());
            ByteArrayOutputStream payloadBytes = new ByteArrayOutputStream();
            try (DataOutputStream payload = new DataOutputStream(payloadBytes)) {
                payload.writeInt(gif.width()); payload.writeInt(gif.height());
                payload.writeInt(gif.frameCount()); payload.writeInt(gif.totalPasses());
                for (int index = 0; index < gif.frameCount(); index++) {
                    require(gif.frame(index).delayMillis() == 160, "Original frame delay differs");
                    payload.writeInt(gif.frame(index).delayMillis());
                    for (int pixel : gif.frame(index).pixels()) payload.writeInt(pixel);
                }
            }
            byte[] payload = payloadBytes.toByteArray();
            Files.createDirectories(output.getParent());
            try (DataOutputStream prepared = new DataOutputStream(Files.newOutputStream(output))) {
                prepared.writeInt(0x4d574f31); prepared.write(originalHash);
                prepared.write(MessageDigest.getInstance("SHA-256").digest(payload));
                prepared.write(payload);
            }
            try (AssetLoader reader = new AssetLoader(source.getParent(), standard, () -> Files.newInputStream(output), true);
                 DecodedAsset restored = reader.load("builtin:orbit.gif").get(3, TimeUnit.SECONDS)) {
                require(restored.width() == gif.width() && restored.height() == gif.height()
                        && restored.frameCount() == gif.frameCount() && restored.totalPasses() == gif.totalPasses(), "Prepared metadata differs");
                for (int index = 0; index < gif.frameCount(); index++) {
                    require(restored.frame(index).delayMillis() == gif.frame(index).delayMillis()
                            && Arrays.equals(restored.frame(index).pixels(), gif.frame(index).pixels()), "Prepared frame differs: " + index);
                }
                report.put("preparedTiming", reader.diagnostics());
                report.put("everyArgbPixelAndDelayEqual", true);
            }
            report.put("width", gif.width()); report.put("height", gif.height());
            report.put("frames", gif.frameCount()); report.put("totalPasses", gif.totalPasses());
            report.put("decodedBytes", gif.residentBytes());
        }
        byte[] prepared = Files.readAllBytes(output);
        report.put("preparedBytes", prepared.length);
        report.put("preparedSha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(prepared)));
        report.put("status", "PASS");
        Files.writeString(reportPath, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
        System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(report));
    }

    private static long workerCpuNanos() {
        var bean = ManagementFactory.getThreadMXBean();
        if (!bean.isThreadCpuTimeSupported() || !bean.isThreadCpuTimeEnabled()) return -1;
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().equals("The Menu Works asset decoder"))
                .mapToLong(thread -> bean.getThreadCpuTime(thread.threadId())).max().orElse(-1);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
