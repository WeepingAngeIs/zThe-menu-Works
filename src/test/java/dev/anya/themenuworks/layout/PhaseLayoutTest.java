package dev.anya.themenuworks.layout;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PhaseLayoutTest {
    @TempDir Path directory;
    private static final double EPS = 1e-6;

    @Test
    void legacyTitleUpgradesInMemoryAndRetainsOriginalBytesUntilExplicitSave() throws IOException {
        JsonObject legacy = JsonParser.parseString(LayoutIO.toJson(Layout.demo())).getAsJsonObject();
        legacy.addProperty("version", 1);
        legacy.remove("phase");
        byte[] original = legacy.toString().getBytes(StandardCharsets.UTF_8);
        LayoutIO io = new LayoutIO(directory);
        Files.write(io.currentPath(), original);
        LayoutIO.LoadResult result = io.load();
        assertTrue(result.valid());
        assertEquals(Phase.TITLE, result.layout().phase);
        assertEquals(2, result.layout().version);
        assertArrayEquals(original, Files.readAllBytes(io.currentPath()));
        assertFalse(Files.exists(io.backupPath()));
        io.save(result.layout());
        assertArrayEquals(original, Files.readAllBytes(io.backupPath()));
        assertTrue(Files.readString(io.currentPath()).contains("\"phase\": \"TITLE\""));
    }

    @Test
    void phaseFilesAndLastGoodBackupsAreIndependent() throws IOException {
        LayoutIO titleIO = new LayoutIO(directory);
        LayoutIO loadingIO = new LayoutIO(directory, Phase.RESOURCE_LOAD);
        assertEquals("layout.json", titleIO.currentPath().getFileName().toString());
        assertEquals("layout.last-good.json", titleIO.backupPath().getFileName().toString());
        assertEquals("loading-layout.json", loadingIO.currentPath().getFileName().toString());
        assertEquals("loading-layout.last-good.json", loadingIO.backupPath().getFileName().toString());
        assertEquals(Phase.TITLE, titleIO.phase());
        assertEquals(Phase.RESOURCE_LOAD, loadingIO.phase());

        Layout title = Layout.demo();
        title.name = "My saved title";
        titleIO.save(title);
        byte[] titleBytes = Files.readAllBytes(titleIO.currentPath());
        Layout loading = Layout.resourceLoadingDemo();
        loadingIO.save(loading);
        byte[] originalLoading = Files.readAllBytes(loadingIO.currentPath());
        loading.name = "Edited loading scene";
        loadingIO.save(loading);

        assertArrayEquals(titleBytes, Files.readAllBytes(titleIO.currentPath()));
        assertFalse(Files.exists(titleIO.backupPath()));
        assertArrayEquals(originalLoading, Files.readAllBytes(loadingIO.backupPath()));
        assertEquals("Edited loading scene", loadingIO.load().layout().name);
        assertEquals("My saved title", titleIO.load().layout().name);
    }

    @Test
    void wrongPhaseCannotBeSavedOrLoadedAsTheOtherScreen() throws IOException {
        LayoutIO titleIO = new LayoutIO(directory);
        LayoutIO loadingIO = new LayoutIO(directory, Phase.RESOURCE_LOAD);
        assertThrows(IOException.class, () -> titleIO.save(Layout.resourceLoadingDemo()));
        assertThrows(IOException.class, () -> loadingIO.save(Layout.demo()));
        assertFalse(Files.exists(titleIO.currentPath()));
        assertFalse(Files.exists(loadingIO.currentPath()));
        Files.writeString(titleIO.currentPath(), LayoutIO.toJson(Layout.resourceLoadingDemo()));
        Files.writeString(loadingIO.currentPath(), LayoutIO.toJson(Layout.demo()));
        assertFalse(titleIO.load().valid());
        assertFalse(loadingIO.load().valid());
        assertEquals(Phase.TITLE, titleIO.load().layout().phase);
        assertEquals(Phase.RESOURCE_LOAD, loadingIO.load().layout().phase);
    }

    @Test
    void loadingRecoveryDoesNotTouchTitleAndPreservesItsOwnCorruptFile() throws IOException {
        LayoutIO titleIO = new LayoutIO(directory);
        LayoutIO loadingIO = new LayoutIO(directory, Phase.RESOURCE_LOAD);
        titleIO.save(Layout.demo());
        byte[] titleBytes = Files.readAllBytes(titleIO.currentPath());
        loadingIO.save(Layout.resourceLoadingDemo());
        loadingIO.save(Layout.resourceLoadingDemo());
        Files.writeString(loadingIO.currentPath(), "bad loading config");
        LayoutIO.LoadResult recovery = loadingIO.load();
        assertTrue(recovery.valid());
        assertTrue(recovery.recovered());
        assertEquals(Phase.RESOURCE_LOAD, recovery.layout().phase);
        loadingIO.save(recovery.layout());
        assertTrue(loadingIO.preservedInvalidPath().getFileName().toString().startsWith("loading-layout.invalid-"));
        assertEquals("bad loading config", Files.readString(loadingIO.preservedInvalidPath()));
        assertArrayEquals(titleBytes, Files.readAllBytes(titleIO.currentPath()));
    }

    @Test
    void eachPhaseGetsItsOwnDemonstrationAndPhaseSurvivesUndoAndJson() {
        LayoutIO io = new LayoutIO(directory, Phase.RESOURCE_LOAD);
        LayoutIO.LoadResult result = io.load();
        assertTrue(result.valid());
        assertTrue(result.layout().name.toLowerCase().contains("demonstration"));
        assertEquals(Phase.RESOURCE_LOAD, result.layout().phase);
        assertTrue(result.layout().elements.stream().noneMatch(element -> element.kind == Kind.BUTTON));
        assertEquals(Phase.RESOURCE_LOAD, LayoutIO.parse(LayoutIO.toJson(result.layout())).phase);
        assertEquals(Phase.TITLE, Layout.demo(Phase.TITLE).phase);
        assertEquals(Phase.RESOURCE_LOAD, Layout.demo(Phase.RESOURCE_LOAD).phase);
        UndoHistory history = new UndoHistory(4);
        history.record(result.layout());
        Layout changed = result.layout().copy();
        changed.element("loading_orbit").x = -48;
        assertEquals(Phase.RESOURCE_LOAD, history.undo(changed).phase);
        assertFalse(Files.exists(io.currentPath()));
    }

    @Test
    void loadingRequiresVisibleRealIndicatorsAndForbidsButtonsOrStaticIndicatorContent() {
        assertDoesNotThrow(() -> LayoutIO.validate(Layout.resourceLoadingDemo()));
        Layout hiddenProgress = Layout.resourceLoadingDemo();
        hiddenProgress.element("loading_progress").visible = false;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(hiddenProgress));
        Layout hiddenStatus = Layout.resourceLoadingDemo();
        hiddenStatus.element("loading_status").visible = false;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(hiddenStatus));
        Layout noStatus = Layout.resourceLoadingDemo();
        noStatus.elements.removeIf(element -> element.kind == Kind.STATUS);
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(noStatus));
        Layout button = Layout.resourceLoadingDemo();
        button.elements.add(Layout.demo().element("button_quit").copy());
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(button));
        Layout fakeStatus = Layout.resourceLoadingDemo();
        fakeStatus.element("loading_status").text = "100% complete";
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(fakeStatus));
        Layout imageStatus = Layout.resourceLoadingDemo();
        imageStatus.element("loading_status").asset = "fake.png";
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(imageStatus));
        Layout backgroundStatus = Layout.resourceLoadingDemo();
        backgroundStatus.element("loading_status").background = true;
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(backgroundStatus));
        Layout titleIndicator = Layout.demo();
        titleIndicator.elements.add(Layout.resourceLoadingDemo().element("loading_progress").copy());
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.validate(titleIndicator));
    }

    @Test
    void v2RequiresExplicitKnownPhaseAndDoesNotPretendBootstrapIsSupported() {
        String current = LayoutIO.toJson(Layout.resourceLoadingDemo());
        JsonObject missing = JsonParser.parseString(current).getAsJsonObject();
        missing.remove("phase");
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(missing.toString()));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(current.replace("RESOURCE_LOAD", "BOOTSTRAP")));
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(current.replace("\"RESOURCE_LOAD\"", "null")));
        JsonObject legacyWithPhase = JsonParser.parseString(current).getAsJsonObject();
        legacyWithPhase.addProperty("version", 1);
        assertThrows(IllegalArgumentException.class, () -> LayoutIO.parse(legacyWithPhase.toString()));
    }

    @Test
    void loadingIndicatorsStayReadableAndDecorationsCannotCoverThemAcrossViewports() {
        Layout layout = Layout.resourceLoadingDemo();
        Element decoration = new Element();
        decoration.id = "obstructing_decoration";
        decoration.kind = Kind.IMAGE;
        decoration.asset = "builtin:orbit.gif";
        decoration.width = 72;
        decoration.height = 72;
        decoration.y = layout.element("loading_progress").y;
        layout.elements.add(decoration);
        double[][] viewports = {{640, 360}, {320, 240}, {960, 540}, {1024, 768}, {1280, 360}, {360, 640}};
        for (double[] viewport : viewports) {
            Map<String, Resolved> positions = LayoutGeometry.resolve(layout, viewport[0], viewport[1]);
            Resolved progress = positions.get("loading_progress");
            Resolved status = positions.get("loading_status");
            assertTrue(progress.visible());
            assertTrue(status.visible());
            assertFalse(LayoutGeometry.controlsOverlap(layout, viewport[0], viewport[1]));
            assertEquals(LayoutGeometry.resolve(layout.element("loading_progress"), viewport[0], viewport[1]), progress);
            assertEquals(LayoutGeometry.resolve(layout.element("loading_status"), viewport[0], viewport[1]), status);
            Resolved image = positions.get("obstructing_decoration");
            assertTrue(!image.visible() || (!image.bounds().intersects(progress.bounds()) && !image.bounds().intersects(status.bounds())));
            Resolved orbit = positions.get("loading_orbit");
            double scale = LayoutGeometry.scale(viewport[0], viewport[1]);
            assertEquals(16, (viewport[0] - orbit.bounds().right()) / scale, EPS);
            assertEquals(16, (viewport[1] - orbit.bounds().bottom()) / scale, EPS);
            assertTrue(new Rect(0, 0, viewport[0], viewport[1]).contains(orbit.bounds()));
        }
    }

    @Test
    void overlappingRequiredIndicatorsAreDetectedAndResizeKeepsTheirMinimumSizes() {
        Layout layout = Layout.resourceLoadingDemo();
        layout.element("loading_status").y = layout.element("loading_progress").y;
        assertTrue(LayoutGeometry.controlsOverlap(layout, 640, 360));
        assertTrue(LayoutGeometry.buttonsOverlap(layout, 640, 360));
        Element progress = layout.element("loading_progress");
        LayoutGeometry.resizeTo(progress, 1, 1, 640, 360);
        assertEquals(48, progress.width, EPS);
        assertEquals(8, progress.height, EPS);
        Element status = layout.element("loading_status");
        LayoutGeometry.resizeTo(status, 1, 1, 640, 360);
        assertEquals(48, status.width, EPS);
        assertEquals(12, status.height, EPS);
    }
}
