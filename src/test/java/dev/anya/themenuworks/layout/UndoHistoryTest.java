package dev.anya.themenuworks.layout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UndoHistoryTest {
    @Test
    void gesturesAreIndependentSnapshotsAndUndoRedoRestoresAllTransforms() {
        UndoHistory history = new UndoHistory(20);
        Layout layout = Layout.demo();
        history.reset(layout);
        history.record(layout);
        layout.element("demo_orbit").x = -70;
        layout.element("demo_orbit").rotation = 45;
        layout.element("demo_orbit").width = 120;
        layout = history.undo(layout);
        assertEquals(-16, layout.element("demo_orbit").x);
        assertEquals(0, layout.element("demo_orbit").rotation);
        assertEquals(72, layout.element("demo_orbit").width);
        assertTrue(history.canRedo());
        layout = history.redo(layout);
        assertEquals(-70, layout.element("demo_orbit").x);
        assertEquals(45, layout.element("demo_orbit").rotation);
        assertEquals(120, layout.element("demo_orbit").width);
        assertFalse(history.canRedo());
    }

    @Test
    void boundedHistoryDiscardsOldestStatesAndNewGestureClearsRedo() {
        UndoHistory history = new UndoHistory(2);
        Layout layout = Layout.demo();
        for (int index = 1; index <= 4; index++) {
            history.record(layout);
            layout.name = "Edit " + index;
        }
        layout = history.undo(layout);
        assertEquals("Edit 3", layout.name);
        layout = history.undo(layout);
        assertEquals("Edit 2", layout.name);
        assertFalse(history.canUndo());
        history.record(layout);
        layout.name = "Different branch";
        assertFalse(history.canRedo());
        layout = history.undo(layout);
        assertEquals("Edit 2", layout.name);
        history.reset(layout);
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
    }
}
