package dev.anya.themenuworks.bootstrap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.InputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** CI-only bounded metadata writer. It cannot write into an ordinary user's instance. */
final class BootstrapEvidence {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Executor executor;
    private final Path directory;
    private final AtomicReference<Map<String, Object>> latest = new AtomicReference<>();
    private final AtomicBoolean scheduled = new AtomicBoolean();
    private volatile String error = "";

    BootstrapEvidence(Executor executor) {
        this.executor = executor;
        Path destination = null;
        if ("true".equalsIgnoreCase(System.getenv("GITHUB_ACTIONS"))) {
            try {
                String workspaceValue = System.getenv("GITHUB_WORKSPACE");
                String configured = System.getProperty("themenuworks.evidence.dir", "");
                if (workspaceValue != null && !configured.isBlank()) {
                    Path workspace = Path.of(workspaceValue).toRealPath();
                    Path production = workspace.resolve("run-production");
                    Path candidate = Path.of(configured).toAbsolutePath().normalize();
                    if (candidate.startsWith(production)) {
                        Path relative = production.relativize(candidate);
                        if (relative.getNameCount() == 2
                                && relative.getName(0).toString().matches("[A-Za-z0-9_-]{1,80}")
                                && relative.getName(1).toString().equals("evidence")) {
                            rejectSymlinks(workspace, candidate);
                            destination = candidate;
                        }
                    }
                    if (destination == null) error = "CI evidence path is outside the allowed scenario directory";
                }
            } catch (Exception failure) {
                error = "CI evidence path could not be validated: " + failure.getClass().getSimpleName();
            }
        }
        this.directory = destination;
    }

    String error() { return error; }
    boolean enabled() { return directory != null; }

    void publish(Map<String, Object> snapshot) {
        if (directory == null) return;
        latest.set(snapshot);
        schedule();
    }

    private void schedule() {
        if (!scheduled.compareAndSet(false, true)) return;
        try {
            executor.execute(this::drain);
        } catch (RejectedExecutionException failure) {
            scheduled.set(false);
            error = "CI evidence executor is unavailable";
        }
    }

    private void drain() {
        try {
            Map<String, Object> snapshot;
            while ((snapshot = latest.getAndSet(null)) != null) write(snapshot);
        } finally {
            scheduled.set(false);
            if (latest.get() != null) schedule();
        }
    }

    private void write(Map<String, Object> snapshot) {
        Path temporary = null;
        try {
            byte[] bytes = (JSON.toJson(snapshot) + "\n").getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 64 * 1024) throw new IllegalStateException("Evidence JSON exceeds its bound");
            Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
            rejectSymlinks(workspace, directory);
            Files.createDirectories(directory);
            rejectSymlinks(workspace, directory);
            Path target = directory.resolve("bootstrap.json");
            if (Files.isSymbolicLink(target)) throw new IllegalStateException("Symlink evidence target");
            temporary = directory.resolve("bootstrap-" + UUID.randomUUID() + ".tmp");
            try (FileChannel output = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                ByteBuffer data = ByteBuffer.wrap(bytes);
                while (data.hasRemaining()) output.write(data);
                output.force(true);
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception failure) {
            error = "CI bootstrap evidence write failed: " + failure.getClass().getSimpleName();
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (Exception ignored) { }
        }
    }

    private static void rejectSymlinks(Path root, Path candidate) throws Exception {
        Path current = root;
        for (Path part : root.relativize(candidate)) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) throw new IllegalStateException("Symlink evidence directory");
        }
    }

    /** Source hashing runs on the bounded IO executor, never on an early render frame. */
    static Map<String, Object> origin() {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            URL source = BootstrapWindow.class.getProtectionDomain().getCodeSource().getLocation();
            result.put("codeSourceURL", source == null ? "" : source.toExternalForm());
        } catch (RuntimeException unavailable) {
            result.put("codeSourceURL", "");
        }
        Path archive = MenuWorksLocator.originPath();
        result.put("originPath", archive == null ? "" : archive.toString());
        result.put("originSha256", "");
        result.put("originBytes", 0L);
        if (archive == null) return Map.copyOf(result);
        try {
            if (Files.isSymbolicLink(archive) || !Files.isRegularFile(archive, LinkOption.NOFOLLOW_LINKS)) return Map.copyOf(result);
            long limit = 64L * 1024 * 1024;
            long size = Files.size(archive);
            if (size > limit) return Map.copyOf(result);
            long deadline = System.nanoTime() + 2_000_000_000L;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream input = Files.newInputStream(archive, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
                byte[] buffer = new byte[32 * 1024];
                for (int count; (count = input.read(buffer)) >= 0;) {
                    total += count;
                    if (total > limit || System.nanoTime() > deadline) return Map.copyOf(result);
                    if (count > 0) digest.update(buffer, 0, count);
                }
            }
            result.put("originSha256", HexFormat.of().formatHex(digest.digest()));
            result.put("originBytes", total);
        } catch (Exception ignored) {
            // Missing provenance makes the external CI gate fail; it never breaks a real launch.
        }
        return Map.copyOf(result);
    }
}
