package dev.anya.themenuworks.importer;

import dev.anya.themenuworks.layout.Anchor;
import dev.anya.themenuworks.layout.Element;
import dev.anya.themenuworks.layout.Kind;
import dev.anya.themenuworks.layout.Layout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class UnyieldingImportTest {
    @TempDir Path temporary;

    @Test
    void differentLayoutOfTheSameSizeDoesNotWriteAnImport() throws Exception {
        Path game = Files.createDirectory(temporary.resolve("game"));
        Path menu = game.resolve("config/fancymenu/customization/menu.txt");
        Files.createDirectories(menu.getParent());
        byte[] differentLayout = new byte[62554];
        Files.write(menu, differentLayout);
        Path destination = game.resolve("config/themenuworks/assets");

        IOException failure = assertThrows(IOException.class,
                () -> UnyieldingImport.importFrom(game, destination));
        assertTrue(failure.getMessage().contains("hash differs"));
        assertFalse(Files.exists(destination));
        assertArrayEquals(differentLayout, Files.readAllBytes(menu));
    }

    @Test
    void missingLayoutDoesNotCreateAssetDirectories() throws Exception {
        Path game = Files.createDirectory(temporary.resolve("game"));
        Path destination = game.resolve("config/themenuworks/assets");
        assertThrows(IOException.class, () -> UnyieldingImport.importFrom(game, destination));
        assertFalse(Files.exists(game.resolve("config")));
    }

    @Test
    void sourceSymlinkCannotEscapeGameEvenWhenBytesAndHashMatch() throws Exception {
        Path game = Files.createDirectory(temporary.resolve("game"));
        byte[] bytes = "a local file outside the instance".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Path external = Files.write(temporary.resolve("outside.png"), bytes);
        Path link = game.resolve("linked.png");
        Files.createSymbolicLink(link, external);

        IOException failure = assertThrows(IOException.class,
                () -> UnyieldingImport.readVerified(game, link, bytes.length, sha(bytes)));
        assertTrue(failure.getMessage().contains("escapes"));
        assertArrayEquals(bytes, Files.readAllBytes(external));
    }

    @Test
    void sourceDirectorySymlinkCannotEscapeGame() throws Exception {
        Path game = Files.createDirectory(temporary.resolve("game"));
        Path external = Files.createDirectory(temporary.resolve("external"));
        byte[] bytes = {4, 2, 9};
        Files.write(external.resolve("asset.png"), bytes);
        Files.createSymbolicLink(game.resolve("assets"), external);
        assertThrows(IOException.class, () -> UnyieldingImport.readVerified(game,
                game.resolve("assets/asset.png"), bytes.length, sha(bytes)));
    }

    @Test
    void readVerificationRequiresBothExactSizeAndHash() throws Exception {
        Path game = Files.createDirectory(temporary.resolve("game"));
        byte[] bytes = {2, 4, 6, 8};
        Path asset = Files.write(game.resolve("fixture.png"), bytes);
        assertArrayEquals(bytes, UnyieldingImport.readVerified(game, asset, bytes.length, sha(bytes)));
        assertThrows(IOException.class,
                () -> UnyieldingImport.readVerified(game, asset, bytes.length - 1, sha(bytes)));
        assertThrows(IOException.class,
                () -> UnyieldingImport.readVerified(game, asset, bytes.length, "0".repeat(64)));
        assertThrows(IOException.class,
                () -> UnyieldingImport.readVerified(game, asset, 4L * 1024 * 1024 + 1, sha(bytes)));
    }

    @Test
    void conversionPreservesObservedActionsBoxesAndSourceColors() {
        Layout layout = UnyieldingImport.createLayout();
        assertTrue(layout.name.startsWith("Unyielding 1.0.14 / 1.0.15"));
        assertEquals(8, layout.elements.size());
        Set<String> actions = layout.elements.stream().filter(e -> e.kind == Kind.BUTTON)
                .map(e -> e.action).collect(Collectors.toSet());
        assertEquals(Set.of("singleplayer", "multiplayer", "mods", "options", "quit",
                "url:https://discord.com/invite/dAK4MXtgyR"), actions);

        List<String> standard = List.of("singleplayer", "multiplayer", "mods", "options", "quit");
        int[] sourceY = {141, 177, 212, 248, 284};
        for (int index = 0; index < standard.size(); index++) {
            Element button = layout.element("button_" + standard.get(index));
            assertNotNull(button);
            assertEquals(Anchor.TOP_LEFT, button.anchor);
            assertEquals(7, button.x);
            assertEquals(sourceY[index], button.y);
            assertEquals(200, button.width);
            assertEquals(27, button.height);
            assertEquals("imported/unyielding/button.png", button.asset);
            assertEquals("imported/unyielding/button1.png", button.hoverAsset);
            assertEquals(0xFFC65A85, button.color);
            assertFalse(button.keepAspect);
        }
        Element logo = layout.element("unyielding_logo");
        assertEquals(-3, logo.x);
        assertEquals(26, logo.y);
        assertEquals(205, logo.width);
        assertEquals(76, logo.height);
        assertFalse(logo.keepAspect);

        Element background = layout.element("unyielding_background");
        assertEquals(Anchor.CENTER, background.anchor);
        assertTrue(background.background);
        assertTrue(background.keepAspect);
        assertEquals(640, background.width);
        assertEquals(360, background.height);
    }

    @Test
    void discordUsesSourceRightInsetRatherThanRecordedWindowX() {
        Element discord = UnyieldingImport.createLayout().element("unyielding_discord");
        assertEquals(Anchor.TOP_RIGHT, discord.anchor);
        assertEquals(-6, discord.x); // 677 - 642 - 29.
        assertEquals(21, discord.y);
        assertEquals(29, discord.width);
        assertEquals(29, discord.height);
        assertEquals("", discord.text);
        assertEquals("imported/unyielding/discord.png", discord.asset);
    }

    @Test
    void separateConversionsCannotShareMutableElements() {
        Layout first = UnyieldingImport.createLayout();
        first.element("button_singleplayer").x = 150;
        first.elements.clear();
        Layout second = UnyieldingImport.createLayout();
        assertEquals(8, second.elements.size());
        assertEquals(7, second.element("button_singleplayer").x);
    }

    private static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
