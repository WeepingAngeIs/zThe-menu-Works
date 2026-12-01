package dev.anya.themenuworks.layout;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapLayoutTest {
    @TempDir Path directory;
    private static final double EPS = 1e-6;

    @Test
    void bootstrapSaveAndBackupLeaveOtherPhasesAndProviderSelectionUntouched() throws IOException {
        Map<Path, byte[]> untouched = new LinkedHashMap<>();
        for (Phase phase : List.of(Phase.TITLE, Phase.RESOURCE_LOAD)) {
            LayoutIO io = new LayoutIO(directory, phase);
            Layout document = Layout.demo(phase);
            io.save(document);
            document.name = "Edited " + phase;
            io.save(document);
            untouched.put(io.currentPath(), Files.readAllBytes(io.currentPath()));
            untouched.put(io.backupPath(), Files.readAllBytes(io.backupPath()));
        }
        Path selection = directory.resolve("fml.toml");
        Files.writeString(selection, "earlyWindowProvider = \"fmlearlywindow\"\n");
        untouched.put(selection, Files.readAllBytes(selection));

        LayoutIO bootstrapIO = new LayoutIO(directory, Phase.BOOTSTRAP);
        assertEquals("bootstrap-layout.json", bootstrapIO.currentPath().getFileName().toString());
        assertEquals("bootstrap-layout.last-good.json", bootstrapIO.backupPath().getFileName().toString());
        Layout bootstrap = Layout.bootstrapDemo();
        bootstrapIO.save(bootstrap);
        byte[] previous = Files.readAllBytes(bootstrapIO.currentPath());
        bootstrap.name = "My early screen";
        bootstrap.element("bootstrap_orbit").x = -28;
        bootstrapIO.save(bootstrap);

        assertArrayEquals(previous, Files.readAllBytes(bootstrapIO.backupPath()));
        assertEquals("My early screen", bootstrapIO.load().layout().name);
        assertEquals(Phase.BOOTSTRAP, bootstrapIO.load().layout().phase);
        for (var entry : untouched.entrySet()) {
            assertArrayEquals(entry.getValue(), Files.readAllBytes(entry.getKey()), entry.getKey().toString());
        }
    }

    @Test
    void corruptBootstrapRecoveryUsesOnlyItsBackupAndPreservesItsOriginal() throws IOException {
        LayoutIO titleIO = new LayoutIO(directory);
        LayoutIO loadingIO = new LayoutIO(directory, Phase.RESOURCE_LOAD);
        LayoutIO bootstrapIO = new LayoutIO(directory, Phase.BOOTSTRAP);
        titleIO.save(Layout.demo());
        loadingIO.save(Layout.resourceLoadingDemo());
        byte[] titleBefore = Files.readAllBytes(titleIO.currentPath());
        byte[] loadingBefore = Files.readAllBytes(loadingIO.currentPath());
        bootstrapIO.save(Layout.bootstrapDemo());
        bootstrapIO.save(Layout.bootstrapDemo());
        Files.writeString(bootstrapIO.currentPath(), "invalid early layout");

        LayoutIO.LoadResult recovery = bootstrapIO.load();
        assertTrue(recovery.valid());
        assertTrue(recovery.recovered());
        assertEquals(Phase.BOOTSTRAP, recovery.layout().phase);
        assertEquals("invalid early layout", Files.readString(bootstrapIO.currentPath()));
        bootstrapIO.save(recovery.layout());

        assertTrue(bootstrapIO.preservedInvalidPath().getFileName().toString().startsWith("bootstrap-layout.invalid-"));
        assertEquals("invalid early layout", Files.readString(bootstrapIO.preservedInvalidPath()));
        assertArrayEquals(titleBefore, Files.readAllBytes(titleIO.currentPath()));
        assertArrayEquals(loadingBefore, Files.readAllBytes(loadingIO.currentPath()));
        assertFalse(Files.exists(titleIO.backupPath()));
        assertFalse(Files.exists(loadingIO.backupPath()));
    }

    @Test
    void everyPhaseRejectsEveryOtherPhaseWithoutOverwritingOrMislabelingIt() throws IOException {
        for (Phase destination : Phase.values()) {
            for (Phase source : Phase.values()) {
                if (destination == source) continue;
                Path folder = directory.resolve(destination + "-" + source);
                Files.createDirectory(folder);
                LayoutIO io = new LayoutIO(folder, destination);
                Layout wrong = Layout.demo(source);
                assertThrows(IOException.class, () -> io.save(wrong));
                assertFalse(Files.exists(io.currentPath()));
                String bytes = LayoutIO.toJson(wrong);
                Files.writeString(io.currentPath(), bytes);
                LayoutIO.LoadResult result = io.load();
                assertFalse(result.valid());
                assertEquals(destination, result.layout().phase);
                assertEquals(bytes, Files.readString(io.currentPath()));
            }
        }
    }

    @Test
    void bootstrapRequiresVisibleRuntimeIndicatorsAndDisallowsActionsOrStaticProgress() {
        assertDoesNotThrow(() -> LayoutIO.validate(Layout.bootstrapDemo()));
        List<Consumer<Layout>> invalidations = List.of(
                layout -> layout.element("bootstrap_progress").visible = false,
                layout -> layout.elements.removeIf(element -> element.kind == Kind.STATUS),
                layout -> layout.element("bootstrap_status").visible = false,
                layout -> layout.element("bootstrap_status").text = "Complete",
                layout -> layout.element("bootstrap_progress").asset = "fake-progress.png",
                layout -> layout.element("bootstrap_status").background = true,
                layout -> layout.element("bootstrap_title").action = "quit",
                layout -> layout.elements.add(Layout.demo().element("button_quit").copy())
        );
        for (Consumer<Layout> invalidate : invalidations) {
            Layout layout = Layout.bootstrapDemo();
            invalidate.accept(layout);
            assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(layout));
        }
    }

    @Test
    void bootstrapDemonstrationRoundTripsThroughJsonCopyAndUndoWithoutCreatingAConfig() {
        LayoutIO io = new LayoutIO(directory, Phase.BOOTSTRAP);
        LayoutIO.LoadResult result = io.load();
        assertTrue(result.valid());
        assertEquals(Phase.BOOTSTRAP, result.layout().phase);
        assertTrue(result.layout().name.toLowerCase().contains("demonstration"));
        assertEquals("MENU WORKS EARLY", result.layout().element("bootstrap_title").text);
        assertEquals("Early bootstrap demonstration", result.layout().element("bootstrap_demo_label").text);
        assertEquals("builtin:orbit.gif", result.layout().element("bootstrap_orbit").asset);
        Layout copy = LayoutIO.parse(LayoutIO.toJson(result.layout())).copy();
        assertEquals(LayoutIO.toJson(result.layout()), LayoutIO.toJson(copy));
        UndoHistory history = new UndoHistory(4);
        history.record(copy);
        copy.element("bootstrap_orbit").rotation = 27;
        Layout restored = history.undo(copy);
        assertEquals(Phase.BOOTSTRAP, restored.phase);
        assertEquals(0, restored.element("bootstrap_orbit").rotation, EPS);
        assertFalse(Files.exists(io.currentPath()));
        assertFalse(Files.exists(io.backupPath()));
    }

    @Test
    void bootstrapIndicatorsStayProtectedWhileRotatedCornerArtFitsAndReturnsThroughResize() {
        Layout layout = Layout.bootstrapDemo();
        Element orbit = layout.element("bootstrap_orbit");
        orbit.width = 180;
        orbit.height = 120;
        orbit.rotation = 27;
        Element obstruction = new Element();
        obstruction.id = "indicator_obstruction";
        obstruction.kind = Kind.RECT;
        obstruction.width = 36;
        obstruction.height = 36;
        obstruction.y = layout.element("bootstrap_progress").y;
        layout.elements.add(obstruction);
        String before = LayoutIO.toJson(layout);
        Resolved original = LayoutGeometry.resolve(layout, 854, 480).get(orbit.id);
        double[][] viewports = {{854, 480}, {1920, 1080}, {1280, 1024}, {2560, 1080}, {720, 1280}};
        for (double[] viewport : viewports) {
            for (int guiScale = 1; guiScale <= 4; guiScale++) {
                double width = viewport[0] / guiScale, height = viewport[1] / guiScale;
                Map<String, Resolved> resolved = LayoutGeometry.resolve(layout, width, height);
                Resolved progress = resolved.get("bootstrap_progress");
                Resolved status = resolved.get("bootstrap_status");
                Resolved fitted = resolved.get(orbit.id);
                assertTrue(progress.visible() && status.visible() && fitted.visible());
                assertFalse(LayoutGeometry.controlsOverlap(layout, width, height));
                assertFalse(resolved.get(obstruction.id).visible());
                assertFalse(fitted.bounds().intersects(progress.bounds()));
                assertFalse(fitted.bounds().intersects(status.bounds()));
                assertEquals(1.5, fitted.width() / fitted.height(), EPS);
                double scale = LayoutGeometry.scale(width, height);
                assertEquals(16, (width - fitted.bounds().right()) / scale, EPS);
                assertEquals(16, (height - fitted.bounds().bottom()) / scale, EPS);
                assertTrue(new Rect(0, 0, width, height).contains(fitted.bounds()));
            }
        }
        assertEquals(original, LayoutGeometry.resolve(layout, 854, 480).get(orbit.id));
        assertEquals(before, LayoutIO.toJson(layout));
    }
}
