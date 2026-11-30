package dev.anya.themenuworks.importer;

import dev.anya.themenuworks.layout.Anchor;
import dev.anya.themenuworks.layout.Element;
import dev.anya.themenuworks.layout.Kind;
import dev.anya.themenuworks.layout.Layout;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Explicit local import of the verified Unyielding 1.0.14/1.0.15 export.
 * No artwork or music is included in this mod. A different active layout must be reviewed,
 * not silently treated as this known preset. Call this I/O operation on a worker thread.
 */
public final class UnyieldingImport {
    public static final String SOURCE_LAYOUT_SHA256 =
            "2bf78e79bcdd4b1003761abba5cb8556f5c455cdca6d1239f18b27f1106bcf79";
    private static final long SOURCE_LAYOUT_BYTES = 62554;
    private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private static final String SOURCE_LAYOUT = "config/fancymenu/customization/menu.txt";
    private static final String SOURCE_ASSETS = "config/fancymenu/assets";
    private static final String IMPORT_PREFIX = "imported/unyielding/";

    private record Asset(String name, long bytes, String sha256) {}

    private static final List<Asset> ASSETS = List.of(
            new Asset("obsidian.png", 1267995,
                    "52eb74c0e41098be6fa3ec40120c3753ce2e2a4d4aed0de3516e98747535ce5a"),
            new Asset("uniyiel2.png", 42526,
                    "1987afc56d44a773b8ce1c53840fe355546b363fe36d26e6d8d23cf69821a707"),
            new Asset("button.png", 504399,
                    "691812637e7933dc37a196b48ac0f8009244033cb476fc5c972ab91e2f2f49df"),
            new Asset("button1.png", 508427,
                    "9f2d4c768163e871f46d43d52cb3e65df89791069597779e7f3efaa6c5b6ba56"),
            new Asset("discord.png", 86318,
                    "294404df170cdfe7fe5836a2c7edb05adb26b8cec7330db53573906f8c7f23f6")
    );

    private UnyieldingImport() {}

    /**
     * Verify all input bytes first, then atomically publish a complete local asset directory.
     * Existing imported files are reused only when every required file matches its pin.
     * No source file, FancyMenu option, or music setting is modified.
     *
     * @param gameDir current game directory
     * @param assetsRoot The Menu Works' local asset directory, within gameDir
     * @throws IOException missing/different source, unsafe path, conflicting destination, or
     *                     inability to atomically publish the import
     */
    public static Layout importFrom(Path gameDir, Path assetsRoot) throws IOException {
        if (gameDir == null || assetsRoot == null) throw new IOException("An import directory is missing.");
        Path game = gameDir.toRealPath();
        readVerified(game, game.resolve(SOURCE_LAYOUT), SOURCE_LAYOUT_BYTES, SOURCE_LAYOUT_SHA256);

        // Strict pins are a version/provenance guard, not a claim of redistribution rights.
        Map<String, byte[]> verifiedAssets = new LinkedHashMap<>();
        for (Asset asset : ASSETS) {
            verifiedAssets.put(asset.name(), readVerified(game,
                    game.resolve(SOURCE_ASSETS).resolve(asset.name()), asset.bytes(), asset.sha256()));
        }

        Path destinationRoot = destinationInsideGame(gameDir, game, assetsRoot);
        publish(game, destinationRoot, verifiedAssets);
        return createLayout();
    }

    /** Package-private for independently testing containment/size/hash failures. */
    static byte[] readVerified(Path allowedRoot, Path requested, long expectedBytes,
                               String expectedSha256) throws IOException {
        Path root = allowedRoot.toRealPath();
        Path file = requested.toRealPath();
        if (!file.startsWith(root) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Import asset escapes the game directory or is not a regular file: "
                    + requested.getFileName());
        }
        long size = Files.size(file);
        if (expectedBytes < 0 || expectedBytes > MAX_FILE_BYTES || size != expectedBytes) {
            throw new IOException("Source differs from the verified Unyielding export: " + requested.getFileName()
                    + ". Send the current FancyMenu folder for a new conversion.");
        }
        Set<OpenOption> options = Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
        byte[] bytes;
        try (SeekableByteChannel channel = Files.newByteChannel(file, options);
             InputStream input = Channels.newInputStream(channel)) {
            bytes = input.readNBytes((int) expectedBytes + 1);
        }
        if (bytes.length != expectedBytes || !sha256(bytes).equals(expectedSha256)) {
            throw new IOException("Source hash differs from the verified Unyielding export: "
                    + requested.getFileName() + ". Existing files were not imported.");
        }
        return bytes;
    }

    private static Path destinationInsideGame(Path configuredGame, Path realGame, Path assetsRoot)
            throws IOException {
        Path configured = configuredGame.toAbsolutePath().normalize();
        Path destination = assetsRoot.toAbsolutePath().normalize();
        if (destination.startsWith(configured)) {
            return realGame.resolve(configured.relativize(destination));
        }
        if (destination.startsWith(realGame)) return destination;
        throw new IOException("The import destination must stay inside the current game directory.");
    }

    private static void publish(Path game, Path assetsRoot, Map<String, byte[]> verifiedAssets)
            throws IOException {
        Path parent = ensureDirectory(game, assetsRoot.resolve("imported"));
        Path target = parent.resolve("unyielding");
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            verifyExistingImport(game, target);
            return;
        }

        // Staging an entire directory gives all-or-nothing publication. Renaming a directory
        // cannot replace a nonempty conflicting directory, unlike ATOMIC_MOVE of one file.
        Path stage = Files.createTempDirectory(parent, ".unyielding-import-");
        try {
            for (Map.Entry<String, byte[]> entry : verifiedAssets.entrySet()) {
                Path file = stage.resolve(entry.getKey());
                try (FileChannel output = FileChannel.open(file,
                        StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW)) {
                    java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(entry.getValue());
                    while (buffer.hasRemaining()) output.write(buffer);
                    output.force(true);
                }
            }
            // Recheck immediately before publication. No different existing bytes are replaced.
            ensureDirectory(game, parent);
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                verifyExistingImport(game, target);
                return;
            }
            try {
                Files.move(stage, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException("This filesystem cannot atomically import the local asset folder.", unsupported);
            } catch (IOException raceOrFailure) {
                if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    verifyExistingImport(game, target);
                } else {
                    throw raceOrFailure;
                }
            }
        } finally {
            // Only remove paths this operation created in its private staging directory.
            if (Files.isDirectory(stage, LinkOption.NOFOLLOW_LINKS)) {
                for (String name : verifiedAssets.keySet()) Files.deleteIfExists(stage.resolve(name));
                Files.deleteIfExists(stage);
            }
        }
    }

    private static Path ensureDirectory(Path game, Path requested) throws IOException {
        Path destination = requested.toAbsolutePath().normalize();
        if (!destination.startsWith(game)) throw new IOException("Unsafe import destination.");
        Path current = game;
        for (Path part : game.relativize(destination)) {
            current = current.resolve(part);
            if (Files.isSymbolicLink(current)) throw new IOException("Import destination contains a symbolic link.");
            try {
                Files.createDirectory(current);
            } catch (FileAlreadyExistsException exists) {
                if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Import destination is not a directory: " + current.getFileName(), exists);
                }
            }
            if (!current.toRealPath().startsWith(game)) throw new IOException("Import destination escaped the game directory.");
        }
        return current;
    }

    private static void verifyExistingImport(Path game, Path target) throws IOException {
        if (Files.isSymbolicLink(target) || !Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The existing Unyielding import is not a safe directory.");
        }
        for (Asset asset : ASSETS) {
            Path file = target.resolve(asset.name());
            if (Files.isSymbolicLink(file)) throw new IOException("An existing import asset is a symbolic link.");
            try {
                readVerified(game, file, asset.bytes(), asset.sha256());
            } catch (IOException conflict) {
                throw new IOException("The existing Unyielding import is different or incomplete; no files were overwritten.", conflict);
            }
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Java is missing SHA-256", impossible);
        }
    }

    /** Pure deterministic conversion, separate from the only public import entry point. */
    static Layout createLayout() {
        Layout layout = new Layout();
        layout.name = "Unyielding 1.0.14 / 1.0.15 (verified local import)";
        layout.elements = new ArrayList<>();

        Element background = image("unyielding_background", "obsidian.png", Anchor.CENTER, 0, 0, 640, 360);
        background.background = true;
        background.locked = true;
        layout.elements.add(background);

        Element logo = image("unyielding_logo", "uniyiel2.png", Anchor.TOP_LEFT, -3, 26, 205, 76);
        logo.keepAspect = false; // Preserve the exported element's deliberate box, not its PNG's ratio.
        layout.elements.add(logo);

        String[] actions = {"singleplayer", "multiplayer", "mods", "options", "quit"};
        String[] labels = {"Singleplayer", "Multiplayer", "Mods", "Options", "Quit Game"};
        int[] top = {141, 177, 212, 248, 284};
        for (int index = 0; index < actions.length; index++) {
            Element button = image("button_" + actions[index], "button.png", Anchor.TOP_LEFT,
                    7, top[index], 200, 27);
            button.kind = Kind.BUTTON;
            button.hoverAsset = IMPORT_PREFIX + "button1.png";
            button.keepAspect = false;
            button.text = labels[index];
            button.action = actions[index];
            button.color = 0xFFC65A85;
            layout.elements.add(button);
        }

        // Source x642 + width29 on its recorded 677-wide GUI => a six-unit right inset.
        Element discord = image("unyielding_discord", "discord.png", Anchor.TOP_RIGHT, -6, 21, 29, 29);
        discord.kind = Kind.BUTTON;
        discord.text = ""; // The icon's accessible label is supplied by the URL-action widget.
        discord.action = "url:https://discord.com/invite/dAK4MXtgyR";
        layout.elements.add(discord);
        return layout;
    }

    private static Element image(String id, String asset, Anchor anchor,
                                 double x, double y, double width, double height) {
        Element result = new Element();
        result.id = id;
        result.kind = Kind.IMAGE;
        result.anchor = anchor;
        result.x = x;
        result.y = y;
        result.width = width;
        result.height = height;
        result.asset = IMPORT_PREFIX + asset;
        return result;
    }
}
