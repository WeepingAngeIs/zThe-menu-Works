package dev.anya.themenuworks.layout;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LayoutIOTest {
    @TempDir Path directory;

    @Test
    void demoRoundTripsWithAllFieldsAndNoConfigIsWrittenOnFirstLoad() {
        Layout demo = Layout.demo();
        String encoded = LayoutIO.toJson(demo);
        Layout parsed = LayoutIO.parse(encoded);
        assertEquals(encoded, LayoutIO.toJson(parsed));
        assertEquals(Anchor.BOTTOM_RIGHT, parsed.element("demo_orbit").anchor);
        assertEquals("builtin:orbit.gif", parsed.element("demo_orbit").asset);
        LayoutIO io = new LayoutIO(directory.resolve("not-created"));
        LayoutIO.LoadResult result = io.load();
        assertTrue(result.valid());
        assertFalse(result.recovered());
        assertTrue(result.layout().name.contains("Demonstration"));
        assertFalse(Files.exists(io.currentPath()));
        assertFalse(Files.exists(io.currentPath().getParent()));
    }

    @Test
    void savePersistsMoveRotateResizeAndMaintainsAnExactLastGoodBackup() throws IOException {
        LayoutIO io = new LayoutIO(directory);
        Layout original = Layout.demo();
        io.save(original);
        byte[] firstBytes = Files.readAllBytes(io.currentPath());
        Layout edited = original.copy();
        Element overlay = edited.element("demo_orbit");
        overlay.x = -28;
        overlay.y = -36;
        overlay.width = 110;
        overlay.height = 110;
        overlay.rotation = 45;
        io.save(edited);
        assertArrayEquals(firstBytes, Files.readAllBytes(io.backupPath()));
        LayoutIO.LoadResult loaded = io.load();
        assertTrue(loaded.valid());
        assertFalse(loaded.recovered());
        assertEquals(LayoutIO.toJson(edited), LayoutIO.toJson(loaded.layout()));
        try (var files = Files.list(directory)) {
            assertFalse(files.anyMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void corruptCurrentRecoversFromBackupAndNeverMutatesOnLoad() throws IOException {
        LayoutIO io = new LayoutIO(directory);
        Layout first = Layout.demo();
        io.save(first);
        Layout second = first.copy();
        second.name = "Second";
        io.save(second);
        byte[] corrupt = "{broken original".getBytes(StandardCharsets.UTF_8);
        Files.write(io.currentPath(), corrupt);
        LayoutIO.LoadResult recovered = io.load();
        assertTrue(recovered.valid());
        assertTrue(recovered.recovered());
        assertEquals(first.name, recovered.layout().name);
        assertArrayEquals(corrupt, Files.readAllBytes(io.currentPath()));
        // An explicit editor save preserves the bad original under a unique recovery filename.
        io.save(recovered.layout());
        assertNotNull(io.preservedInvalidPath());
        assertArrayEquals(corrupt, Files.readAllBytes(io.preservedInvalidPath()));
        assertEquals(first.name, io.load().layout().name);
    }

    @Test
    void missingCurrentUsesBackupAndInvalidBothRequestsVanillaFallback() throws IOException {
        LayoutIO io = new LayoutIO(directory);
        io.save(Layout.demo());
        io.save(Layout.demo());
        Files.delete(io.currentPath());
        assertTrue(io.load().recovered());
        Files.writeString(io.backupPath(), "bad backup");
        assertFalse(io.load().valid());
        Files.writeString(io.currentPath(), "bad current");
        assertFalse(io.load().valid());
        assertEquals("bad current", Files.readString(io.currentPath()));
        assertEquals("bad backup", Files.readString(io.backupPath()));
    }

    @Test
    void oversizeAndInvalidUtf8FilesFailClosedWithoutLosingBytes() throws IOException {
        LayoutIO io = new LayoutIO(directory);
        byte[] oversize = new byte[LayoutIO.MAX_BYTES + 1];
        Files.write(io.currentPath(), oversize);
        assertFalse(io.load().valid());
        assertEquals(LayoutIO.MAX_BYTES + 1, Files.size(io.currentPath()));
        byte[] invalidUtf8 = {(byte) 0xC3, (byte) 0x28};
        Files.write(io.currentPath(), invalidUtf8);
        assertFalse(io.load().valid());
        assertArrayEquals(invalidUtf8, Files.readAllBytes(io.currentPath()));
    }

    @Test
    void invalidEditorStateCannotReplaceValidConfig() throws IOException {
        LayoutIO io = new LayoutIO(directory);
        io.save(Layout.demo());
        byte[] original = Files.readAllBytes(io.currentPath());
        Layout invalid = Layout.demo();
        invalid.element("button_quit").visible = false;
        assertThrows(IOException.class, () -> io.save(invalid));
        assertArrayEquals(original, Files.readAllBytes(io.currentPath()));
    }

    @Test
    void strictJsonRejectsLenientSyntaxDuplicatesCoercionAndUnknownFields() {
        String valid = LayoutIO.toJson(Layout.demo());
        String versionField = "\"version\": " + Layout.CURRENT_VERSION;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid + " {}"));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replace(versionField, versionField + ", " + versionField)));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replace(versionField, "version: 2")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replace(versionField, "\"version\": 2.5")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replace(versionField, "\"version\": \"2\"")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replace(versionField, versionField + ", \"unexpected\": true")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replaceFirst("\"visible\": true", "\"visible\": \"true\"")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replaceFirst("\"visible\": true", "\"visible\": null")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(valid.replaceFirst("\"width\": 640.0", "\"width\": \"640\"")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse("{" + " ".repeat(LayoutIO.MAX_BYTES) + "}"));
    }

    @Test
    void structuralValidationRejectsDangerousPositionsIdsActionsAndAssets() {
        Layout nonfinite = Layout.demo();
        nonfinite.element("demo_orbit").x = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(nonfinite));
        Layout duplicate = Layout.demo();
        duplicate.elements.add(duplicate.element("demo_orbit").copy());
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(duplicate));
        Layout futureVersion = Layout.demo();
        futureVersion.version = 99;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(futureVersion));
        Layout command = Layout.demo();
        command.element("button_options").action = "command:op player";
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(command));
        Layout unsafe = Layout.demo();
        unsafe.element("demo_orbit").asset = "../../outside.gif";
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(unsafe));
        assertFalse(LayoutIO.validAsset("https://example.com/art.gif"));
        assertFalse(LayoutIO.validAsset("C:\\outside.gif"));
        assertFalse(LayoutIO.validAsset("builtin:../outside.gif"));
        assertFalse(LayoutIO.validAsset("folder//image.gif"));
        assertTrue(LayoutIO.validAsset("imported/unyielding/button.png"));
        assertTrue(LayoutIO.validAsset("My animation.gif"));
    }

    @Test
    void urlActionsRequireHttpsAndTexturedIconButtonsPreserveTheActual29PixelLayout() {
        assertTrue(LayoutIO.validUrlAction("url:https://discord.com/invite/dAK4MXtgyR"));
        assertFalse(LayoutIO.validUrlAction("url:http://example.com"));
        assertFalse(LayoutIO.validUrlAction("url:https://name:password@example.com"));
        assertFalse(LayoutIO.validUrlAction("url:https://example.com:1234"));
        assertFalse(LayoutIO.validUrlAction("url:file:///etc/passwd"));
        Layout layout = Layout.demo();
        Element icon = new Element();
        icon.id = "discord";
        icon.kind = Kind.BUTTON;
        icon.asset = "imported/unyielding/discord.png";
        icon.hoverAsset = "imported/unyielding/discord-hover.png";
        icon.width = 29;
        icon.height = 29;
        icon.action = "url:https://discord.com/invite/dAK4MXtgyR";
        layout.elements.add(icon);
        assertDoesNotThrow(() -> LayoutIO.validate(layout));
        assertEquals(icon.hoverAsset, layout.copy().element("discord").hoverAsset);
    }

    @Test
    void symbolicLinkConfigCannotOverwriteAnExternalFile() throws IOException {
        Path outside = directory.resolve("outside.json");
        Files.writeString(outside, LayoutIO.toJson(Layout.demo()));
        Path folder = Files.createDirectory(directory.resolve("config"));
        LayoutIO io = new LayoutIO(folder);
        Files.createSymbolicLink(io.currentPath(), outside);
        byte[] original = Files.readAllBytes(outside);
        assertFalse(io.load().valid());
        assertThrows(IOException.class, () -> io.save(Layout.demo()));
        assertArrayEquals(original, Files.readAllBytes(outside));
    }
}
